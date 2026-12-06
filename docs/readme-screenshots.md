# README screenshots

The in-game pictures in `resources/images/` and the settings pictures in `resources/images/settings/` were taken with a developer-mode screenshot sweep and two crop scripts. The tooling is not in the plugin: it was committed once so it stays in the history, then removed.

- **Added in:** `6318345` "Add a developer-mode sweep that takes the README and docs screenshots"
- **Removed in:** `13b3c54` "Remove the docs screenshot sweep"

Both are on the `crystal-monitor-restructure` branch. The tag `docs-screenshot-sweep` points at `6318345`, so it stays reachable after a squash merge or once the branch is deleted, as long as the tag is pushed.

## Bringing it back

Apply the sweep onto the current code:

```
git cherry-pick docs-screenshot-sweep
```

`git revert 13b3c54` does the same. Either may conflict where the plugin, `CrystalMonitor`, the overlays or the debug panel have changed since; the sweep's lines are all marked `DELETE BEFORE MERGE`. Remove it again with `git revert` of the new commit once the pictures are taken.

## What it contains

- **`debug/screenshots/DocShots`:** the list of shots, each a set of settings, a crystal state and what to crop to, on top of base settings that turn every other display off. Shots show 2 seconds left (`2s`, or `3` in ticks), the M:SS shot `1:30`.
- **`debug/screenshots/DocScreenshotSweep`:** applies each shot, waits 3 game ticks, saves the next frame and where its subject was drawn to `~/.runelite/screenshots/escape-crystal-notify-docs/<time>/` with a `manifest.json`, then puts every setting back.
- **Debug panel buttons:** **Doc shots** (inventory tab open, crystal carried) and **Equipment shots** (worn equipment tab open, crystal worn). Either button cancels a running sweep.
- **`scripts/docs-screenshots/crop.py`:** crops the newest run of each kind into `resources/images/`. `--strips` also writes a side-by-side image per group.
- **`scripts/docs-screenshots/crop_settings.py`:** crops hand-taken whole-window screenshots in `~/.runelite/screenshots/escape-crystal-notify-docs/settings/` down to the side panel, into `resources/images/settings/`. A `names.txt` there names each screenshot, `-` leaves one out, and screenshots given the same name are joined where they overlap (the crystal limits panel is four scrolled screenshots).

## Taking the pictures

1. Run RuneLite in developer mode with Testing Mode and the debug panel on, outside a safe region, on a plain dark floor.
2. Before running: turn off tile indicators and other plugins' info boxes, zoom the camera out, move the widget and info box away from the screen edges and the chat box, and turn off stretched mode and UI scaling for sharp pictures.
3. Click **Doc shots**, then wear the crystal, open the equipment tab and click **Equipment shots**.
4. `py scripts/docs-screenshots/crop.py` (needs Pillow).
5. For the settings: take screenshots of each section, update `names.txt`, then `py scripts/docs-screenshots/crop_settings.py`.

## Known gaps

- Not covered by the sweep: entrance overlays, the Leviathan and Doom safeguard panels and the teleport NPC. Their README pictures are older.
- The hitpoints and prayer fill shots come from your character's real stats, so at full stats they match the solid color shot.
- In the equipment tab, RuneLite clips each item's overlay to its slot, so the default "Inactive" text shows as "Inactiv".
