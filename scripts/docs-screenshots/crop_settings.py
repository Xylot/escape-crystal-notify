"""DELETE BEFORE MERGE (with crop.py), unless kept on purpose.

Crops RuneLite window screenshots down to the side panel: the plugin's settings, or its own side panel.

Take the screenshots by hand (RuneLite's screenshot key) with the panel open, put them in one folder, then:

    py scripts/docs-screenshots/crop_settings.py                       # the "settings" folder beside the sweep runs
    py scripts/docs-screenshots/crop_settings.py FOLDER --out resources/images/settings

The panel is found by its background colour, so the window size does not matter. Empty panel below the last
row is trimmed. Files keep their names unless names.txt in the folder lists "screenshot-file new-name" lines:

  * a new name of "-" leaves that screenshot out;
  * screenshots given the same name are joined top to bottom where they overlap, in the order listed, for a panel
    scrolled down between screenshots.
"""

import argparse
import sys
from pathlib import Path

try:
    from PIL import Image
except ImportError:
    sys.exit("Needs Pillow: pip install pillow")

SETTINGS_DIR = Path.home() / ".runelite" / "screenshots" / "escape-crystal-notify-docs" / "settings"
# RuneLite's side panel background (ColorScheme.DARK_GRAY_COLOR).
PANEL = (40, 40, 40)
# Share of a column that must be panel background for it to count as one of the panel's plain margins.
PLAIN_COLUMN_SHARE = 0.9
# Panel kept below the last row that has anything on it.
BOTTOM_MARGIN = 8


def panel_box(image):
    """The side panel's bounds. Its margins are plain background from top to bottom, while its rows are drawn
    on a darker grey, so the panel runs from the first to the last column that is nearly all background."""
    width, height = image.size
    pixels = image.load()
    plain = [x for x in range(width)
             if sum(pixels[x, y] == PANEL for y in range(0, height, 2)) / (height / 2) > PLAIN_COLUMN_SHARE]
    if not plain:
        return None
    left, right = plain[0], plain[-1] + 1
    rows = [y for y in range(height) if pixels[left, y] == PANEL]
    return left, rows[0], right, rows[-1] + 1


def trim_bottom(image):
    """Cuts the empty panel below the last row with anything else on it."""
    width, height = image.size
    pixels = image.load()
    last = height - 1
    while last > 0 and all(pixels[x, last] == PANEL for x in range(width)):
        last -= 1
    return image.crop((0, 0, width, min(height, last + 1 + BOTTOM_MARGIN)))


def read_names(folder):
    """Screenshot file to output name, in the order names.txt lists them."""
    names_file = folder / "names.txt"
    if not names_file.exists():
        return {}
    names = {}
    for line in names_file.read_text(encoding="utf-8").splitlines():
        parts = line.split()
        if len(parts) == 2 and not line.startswith("#"):
            names[parts[0]] = parts[1]
    return names


def join(top, bottom):
    """Stacks bottom under top, overlapping the rows they share, if any. Both are the same panel, scrolled."""
    if top.width != bottom.width:
        return None
    top_rows = [top.crop((0, y, top.width, y + 1)).tobytes() for y in range(top.height)]
    bottom_rows = [bottom.crop((0, y, bottom.width, y + 1)).tobytes() for y in range(bottom.height)]
    # The largest overlap: the end of top that matches the start of bottom.
    for overlap in range(min(len(top_rows), len(bottom_rows)), 0, -1):
        if top_rows[-overlap:] == bottom_rows[:overlap]:
            break
    else:
        overlap = 0
    joined = Image.new("RGB", (top.width, top.height + bottom.height - overlap))
    joined.paste(top, (0, 0))
    joined.paste(bottom.crop((0, overlap, bottom.width, bottom.height)), (0, top.height))
    return joined, overlap


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("folder", nargs="?", type=Path, default=SETTINGS_DIR)
    parser.add_argument("--out", type=Path, default=Path("resources/images/settings"))
    args = parser.parse_args()

    files = sorted(args.folder.glob("*.png"))
    if not files:
        sys.exit(f"No screenshots in {args.folder}")
    names = read_names(args.folder)
    # Listed screenshots in names.txt's order, then the rest by name.
    files.sort(key=lambda p: (list(names).index(p.name) if p.name in names else len(names), p.name))
    args.out.mkdir(parents=True, exist_ok=True)

    panels = {}
    for path in files:
        name = names.get(path.name, path.stem)
        if name == "-":
            continue
        with Image.open(path) as screenshot:
            image = screenshot.convert("RGB")
        box = panel_box(image)
        if box is None:
            print(f"  skipped {path.name}: no side panel found")
            continue
        panel = trim_bottom(image.crop(box))
        if name in panels:
            joined = join(panels[name], panel)
            if joined is None:
                print(f"  skipped {path.name}: not the same width as the rest of {name}")
                continue
            panel, overlap = joined
            print(f"  {path.name} joined onto {name}, {overlap} rows shared")
        else:
            print(f"  {path.name} -> {name}")
        panels[name] = panel

    for name, panel in panels.items():
        panel.save(args.out / f"{name}.png", optimize=True)
        print(f"{name}.png: {panel.width}x{panel.height}")
    print(f"Wrote {args.out}")


if __name__ == "__main__":
    main()
