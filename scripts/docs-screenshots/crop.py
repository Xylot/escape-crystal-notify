"""DELETE BEFORE MERGE (with the sweep in debug/screenshots), unless kept on purpose.

Crops a doc screenshot run into README/docs images.

The plugin's "Doc shots" and "Equipment shots" buttons (debug panel, developer mode) save full frames plus a manifest.json to
~/.runelite/screenshots/escape-crystal-notify-docs/<timestamp>/. This script:

  * crops every shot to where its subject was drawn, plus padding for its kind of subject;
  * gives every shot in a group the same crop box, so the pictures in a strip line up;
  * writes one image per shot into resources/images, which the README links to, and with --strips a
    side-by-side strip per group.

Usage (needs Pillow: pip install pillow):

    python scripts/docs-screenshots/crop.py                 # newest doc run and newest equipment run
    python scripts/docs-screenshots/crop.py RUN_DIR [RUN_DIR ...] --out resources/images

With no run folder it crops the newest run from each button, so an equipment run taken after a doc run does not
hide the doc run.
"""

import argparse
import json
import sys
from pathlib import Path

from collections import Counter

try:
    from PIL import Image, ImageChops
except ImportError:
    sys.exit("Needs Pillow: pip install pillow")

RUNS_DIR = Path.home() / ".runelite" / "screenshots" / "escape-crystal-notify-docs"

# Padding around the subject, per target: left, top, right, bottom, in screen pixels.
PADDING = {
    # The status text sits just below the item; the quantity just above it.
    "CRYSTAL_ITEM": (6, 4, 6, 8),
    "WIDGET": (12, 12, 12, 12),
    "INFO_BOX": (12, 12, 12, 12),
    # The sweep's bounds already include the 3D crystal and ground circle when the shot shows them.
    "PLAYER": (24, 24, 24, 24),
}
STRIP_GAP = 8

# Targets whose recorded bounds can be much larger than what is drawn (the ground circle's bounds are its whole
# texture square), so their crops are trimmed to where they differ from the background, plus this margin.
TRIM_TARGETS = {"PLAYER"}
TRIM_MARGIN = 20
# How far a pixel may be from the background colour and still count as background, after greyscale.
TRIM_TOLERANCE = 8


def run_kind(run):
    """"equipment" for an Equipment shots run, "doc" for a Doc shots run."""
    shots = json.loads((run / "manifest.json").read_text(encoding="utf-8"))
    return "equipment" if shots and all(s["name"].startswith("equipment-") for s in shots) else "doc"


def newest_runs():
    """The newest run of each kind, oldest first. Folder names are timestamps, so they sort by time."""
    runs = sorted(p for p in RUNS_DIR.iterdir() if (p / "manifest.json").exists()) if RUNS_DIR.exists() else []
    if not runs:
        sys.exit(f"No runs with a manifest.json in {RUNS_DIR}")
    newest = {run_kind(run): run for run in runs}
    return sorted(newest.values())


def padded_box(shot):
    bounds = shot.get("bounds")
    if not bounds:
        return None
    # Bounds are in canvas pixels; the frame may be stretched.
    sx = shot["image"]["width"] / shot["canvas"]["width"]
    sy = shot["image"]["height"] / shot["canvas"]["height"]
    left, top, right, bottom = PADDING[shot["target"]]
    return (
        round((bounds["x"] - left) * sx),
        round((bounds["y"] - top) * sy),
        round((bounds["x"] + bounds["width"] + right) * sx),
        round((bounds["y"] + bounds["height"] + bottom) * sy),
    )


def union(boxes):
    return (min(b[0] for b in boxes), min(b[1] for b in boxes), max(b[2] for b in boxes), max(b[3] for b in boxes))


def content_box(image):
    """Where the image differs from its most common border colour, or None if it is all background."""
    width, height = image.size
    border = [image.getpixel((x, y)) for x in range(width) for y in (0, height - 1)]
    border += [image.getpixel((x, y)) for y in range(height) for x in (0, width - 1)]
    background = Counter(border).most_common(1)[0][0]
    difference = ImageChops.difference(image, Image.new("RGB", image.size, background)).convert("L")
    return difference.point(lambda v: 255 if v > TRIM_TOLERANCE else 0).getbbox()


def trimmed(crops):
    """The crops cut to the union of their content, plus margin, so the group still lines up."""
    boxes = [b for b in (content_box(c) for c in crops) if b]
    if not boxes:
        return crops
    left, top, right, bottom = union(boxes)
    width, height = crops[0].size
    box = (max(0, left - TRIM_MARGIN), max(0, top - TRIM_MARGIN), min(width, right + TRIM_MARGIN), min(height, bottom + TRIM_MARGIN))
    return [c.crop(box) for c in crops]


def clamp(box, size):
    return (max(0, box[0]), max(0, box[1]), min(size[0], box[2]), min(size[1], box[3]))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("runs", nargs="*", type=Path, help="run folders (default: newest of each kind)")
    parser.add_argument("--out", type=Path, default=Path("resources/images"))
    parser.add_argument("--strips", action="store_true", help="also write a side-by-side image per group")
    args = parser.parse_args()

    args.out.mkdir(parents=True, exist_ok=True)
    for run in args.runs or newest_runs():
        crop_run(run, args)
    print(f"Wrote {args.out}")


def crop_run(run, args):
    shots = json.loads((run / "manifest.json").read_text(encoding="utf-8"))
    print(f"{len(shots)} shots from {run}")

    groups = {}
    for shot in shots:
        groups.setdefault(shot["group"], []).append(shot)

    for group, members in groups.items():
        boxes = [b for b in (padded_box(s) for s in members) if b]
        if not boxes:
            print(f"  skipped {group}: nothing to crop to (is the crystal in your inventory?)")
            continue
        box = union(boxes)
        crops, names = [], []
        for shot in members:
            path = run / shot["file"]
            if not path.exists():
                print(f"  missing {path.name}")
                continue
            with Image.open(path) as frame:
                crops.append(frame.convert("RGB").crop(clamp(box, frame.size)))
            names.append(shot["name"])
        if not crops:
            continue
        if members[0]["target"] in TRIM_TARGETS:
            crops = trimmed(crops)
        for name, crop in zip(names, crops):
            crop.save(args.out / f"{name}.png", optimize=True)
        print(f"  {group}: {len(crops)} images, {crops[0].width}x{crops[0].height}")

        if args.strips and len(crops) > 1:
            width = sum(c.width for c in crops) + STRIP_GAP * (len(crops) - 1)
            strip = Image.new("RGBA", (width, max(c.height for c in crops)), (0, 0, 0, 0))
            x = 0
            for crop in crops:
                strip.paste(crop, (x, 0))
                x += crop.width + STRIP_GAP
            strip.save(args.out / f"strip-{group}.png", optimize=True)


if __name__ == "__main__":
    main()
