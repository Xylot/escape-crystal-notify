# Differential tests

The differential suite plays the same input through two builds of the plugin and compares what each one knows and does after every step. It exists to check that a restructure changes nothing it didn't mean to.

- **Baseline:** a git ref, `master` by default, built from source. It can also be a set of golden traces recorded from one earlier.
- **Candidate:** this working tree.

None of these tasks are part of `check`. CI runs `differentialGoldenTest` after the build, so every pull request is compared with the recorded traces, and the report is uploaded when it fails.

## Running it

| Command | What it does |
|---|---|
| `./gradlew differentialTest` | Builds `master` from git and compares it with the working tree |
| `./gradlew differentialTest -PbaselineRef=<ref>` | Compares with any other branch, tag or commit instead |
| `./gradlew recordDifferentialGolden` | Compares as above, and saves the baseline's traces to `src/test/golden` |
| `./gradlew differentialGoldenTest` | Compares with the saved traces. It needs no baseline build or git history, so it keeps working after the restructure is merged |

A full run takes about a minute: scenarios are played on parallel threads (up to 16), a few ahead of the one being compared, and the other test classes run in their own JVMs beside it.

Options for any of them:

- `-Ponly=<text>` runs only the scenarios whose name contains `<text>`, for example `-Ponly=leviathan`.
- `-PskipSweeps` leaves out the generated sweeps and fuzz runs.
- `-PstrictPixels` fails on drawing differences as well (see "Pixels" below).
- `-Pthreads=<n>` limits how many scenarios play at once; `-Pthreads=1` plays them one at a time.
- Setting the environment variable `DIFFERENTIAL_DEBUG=1` prints the stack trace of every exception the plugin throws.
- Setting `DIFFERENTIAL_IMAGES=<folder>` saves every overlay drawing as a PNG, named by version, step and overlay, for comparing by eye.

With `-Ponly`, `recordDifferentialGolden` only overwrites the traces of the scenarios it runs; a full recording replaces them all.

Results:

- `build/reports/differential/<task>.md`: every scenario, its differences, and what it exercised
- `build/reports/tests/<task>`: the usual JUnit report
- `build/reports/jacoco/differential`: coverage of the working tree's code by the scenarios

## How it works

| Part | Role |
|---|---|
| `PluginVersion` | Loads one build in its own class loader, so both builds can run in one JVM despite sharing class names. Each loader takes the plugin's classes and resources from its own build first, since the working tree is also on the test class path. The harness never links against the plugin and reaches it by name only, which `HarnessSelfTest` checks in the compiled classes. Run from an IDE without the Gradle task's settings, the candidate is the working tree on the class path |
| `FakeGame` | The game the plugin sees: the player, the scene, instances (with rotated template chunks), varbits, quests, world types, inventory and equipment, idle time, spawned objects and NPCs (optionally in another world view, like a boat), and the open menu. Positions are always given on the real map; inside an instance they are mapped to instance coordinates, so the plugin has to translate them back as it does in game. A fixed camera behind the player lets RuneLite's `Perspective` project tiles onto the canvas, so objects and NPCs have on-screen outlines and label points. Objects the plugin places itself, such as the 3D crystal and the teleport NPC, are recorded |
| `Session` | Builds the plugin through Guice with `BoundFieldModule`, as RuneLite's own plugin tests do. Every RuneLite service is a recording stand-in: notifications, overlays, info boxes, toolbar buttons, chatbox prompts, settings writes, key listeners, event-bus subscribers, the client thread and the outline renderer. Events reach the `@Subscribe` methods in priority order. Exceptions are recorded, not thrown |
| `Driver` | The steps a scenario can take. Each sends the events the real client would, in its order. For example, arriving somewhere sends `LOADING`, clears the scene and then sends `LOGGED_IN`, and a load can spawn objects and NPCs while it is still `LOADING` |
| `Snapshots` | Reads each version after each step: the internal state below, plus everything it did |
| `Differ`, `ExpectedDifferences`, `KnownChanges`, `Report` | Compare the traces, mark intended differences, and write the report |

### What is compared

**Internal state.** The restructure kept most field names and only moved them into monitors, so each key is found by name anywhere in the plugin's object graph. `Snapshots.PROBES` lists each key and the names it may have. The keys cover:

- account type
- location and region flags
- the selected region and entrance ID sets
- possible and valid entrances, each with its owning boss and highlight flags
- nearby bosses
- crystal state
- notification flags
- the Doom floor state

**Behaviour.**

- Notifications sent
- Settings written
- Overlays registered
- Info box text, tooltip, colour and image
- Toolbar buttons
- Chatbox prompts and their values
- The menu after each hover or right-click
- What every overlay draws: its size, its panel text, its own menu entries, the outlines it requests, and a hash of its pixels. This covers:
  - entrance highlights and the six-hour icon
  - the player outline and ground circle
  - the inventory overlay, which is drawn item by item
- The objects the plugin places in the scene: whether each is shown, its model and animation, and its tile
- What the crystal limit side panel shows: its labels, buttons, fields, spinner values and nearby-boss list

**Fixed tables.** Every setting's key, type, default, name, description and position. Every side-panel boss's icon, default crystal limit and saved crystal limit key.

### Inputs

`Scenarios` holds hand-written sequences for behaviour a sweep can't reach:

- **Arriving in a boss region:** every account type and crystal state, including equipped, stored, and left-click turned off
- **Inactivity countdowns:** in seconds and in ticks, with held keys, camera zoom, cutscenes and combat
- **Zulrah:** diary, exclusion and revive combinations
- **Teleport-disabled regions,** with quest states
- **Entrances:**
  - the Godwars door from each side, including its own tile
  - "Set crystal limit" (called "Set crystal maximum" in master): invalid input, a value below the minimum, and a value typed after switching profile
  - with deprioritising turned off, with the crystal inactive, and in PvP worlds
- **Special cases:** Hydra, the Inferno and Fight Caves, the Whisperer, Nightmare, Yama (including the throne after a reload in each Yama region), and the Mysterious Figure
- **Safeguards** for every boss given a `safeguard(...)` in the working tree's `SupportedAreas` (read by `Safeguards`), in every mode on a regular and a hardcore account, with six-hour warnings and, for a boss with floors, its floors. A newly safeguarded boss gets these scenarios at once; they report "no golden trace" until recorded with `-Ponly=safeguard`
- **Confirming a safeguard fix** both ways: from the plugin's right-click entry over the panel, and from the panel's own overlay menu
- **Brutus:** outside its instance and in each instance rotation
- **Grotesque Guardians** on every floor
- **Raid doorways:** closest-only, varbit constraints and another world view
- **The player outline, ground circle and 3D crystal** as the crystal turns on and off
- **Lifecycle:** logging in, hopping, logging out, turning the plugin off and on, notifications staying sent once, a tick with no local player, the teleport NPC, and an entrance that moves
- **Settings changed mid-session,** debug mode, and the account type changing mid-session

`EdgeCases` holds scenarios for edge cases found in review:

- an entrance NPC kept in view through a scene load that starts in the next region
- the Whisperer's NPC kept through a reload
- one of two doorways with the same ID despawning
- a ground item, and a second ladder, whose ID matches an entrance's
- "Switch" entries with and without a widget while logout is blocked
- the six-hour warning after a lost connection, when the plugin starts mid-session, and in a normal session

`Sweeps` and `Fuzzer` generate more from a sample space (`Catalog`): the regions, chunks and entrances in the area tables. A full `recordDifferentialGolden` builds it from the union of both versions' tables, so an entry only one version has is still visited by both, and saves it as `src/test/golden/catalog.txt`. Every later run, live or golden, samples from that saved file. That way a fuzz seed plays the same steps in both modes, and editing the area table doesn't change what is played until the traces are recorded again. A recording limited with `-Ponly` or `-PskipSweeps` keeps the saved file, so the traces it doesn't touch still match it. When the working tree's table has entries the saved sample space lacks, the report lists them under "Not sampled yet". All sweeps run with the player in combat, for each account type.

- **Region sweeps:** stand in every listed region and chunk, with no crystal. Floors cover 0, plus each required floor and the one after it. A set of unlisted regions checks that nothing fires where it shouldn't. Two variants change the settings: one flips the region exclusions, and one turns every region type off, which should warn nowhere.
- **Entrance sweeps:**
  - spawn every entrance where the tables say it is, as an object, a wall object or an NPC as its type allows
  - stand the player on it and one tile to each side, hovering its menu each time
  - run three ways: spawned after the region loads, spawned while it is still loading (as the client sends scene objects), and inside a rotated instance
  - set the crystal higher than any crystal limit, so the setting-too-high warnings show

`Fuzzer` plays 40 seeded random sequences of 80 steps around entrances from the tables. Each sequence mixes:

- walking, arriving, entering and leaving instances, and loading with spawns
- spawning, despawning and changing NPCs
- region reloads that re-send objects but not NPCs, as the client does
- hops and logins
- crystal and account changes, setting toggles and idle time
- menu hovers and right-clicks, and frames

All choices are made from the seed when the scenario is built, so both versions replay the same steps. Rerun a failing seed with `-Ponly="fuzz seed N "`, keeping the trailing space so seed 1 doesn't also run 10 to 19.

### Deciding what counts

- Each hand-written scenario runs twice per version first. Keys that differ between those runs are left out and listed under "Unstable keys", because the harness can't hold them still. Since scenarios play in parallel, this also catches state leaking between them.
- Differences listed in `src/test/resources/com/escapecrystalnotify/differential/expected-differences.txt` are reported but don't fail the run. Each line is:

  ```
  scenario glob [@ step glob] | key glob | reason [| candidate value glob]
  ```

  Give the commit that made the change in the reason. Pin the expected new value where it's known, so a later regression in the same place still fails. Rules that matched nothing are listed at the end of the report.
- Some intended changes carry through every later step of a random sequence, and a glob can't say "the same list without its duplicates". `KnownChanges` checks those in code, in one direction only:
  - master's duplicate entrances are recorded once
  - changed NPCs are dropped straight away
  - NPC entrances still in view are rechecked after every load, so the working tree may list one that master lost at a load (only entrances whose ID is an NPC entrance's count)
  - possible entrances are compared as one list, whichever region master filed them under, since the working tree keeps them in one list
  - renamed text ("Set crystal maximum" is now "Set crystal limit"): a menu or output is expected only when renaming master's text gives exactly the working tree's

  A difference in the nearby bosses, menu, side panel or entrance drawing on the same step is expected only when every entrance difference on that step was one of these.
- "Pixels" differences only fail with `-PstrictPixels`, because small drawing changes are common. They are still counted in the report.
- The "Activity" column shows how many steps were in a warning region, had a valid entrance, had a menu warning the plugin added, and sent notifications. A scenario whose counts are all zero isn't testing what its name says.

`KnownBugTest` plays the edge cases through the working tree alone and checks what it *should* do, reading only what the plugin shows and does, so the tests survive restructuring. A test marked `@KnownBug("...")` describes a bug that isn't fixed yet: it passes while its assertion still fails, and fails once the bug is fixed, until the marker is removed. Each also has a control test without the marker, showing the check can pass at all. Anything other than a failed assertion, such as a missing step or key, still fails, so a broken test can't pass as a known bug.

`CatalogTest` guards the sample space. The harness reads each area table by reflection, by name, so renaming or moving a field could quietly drop regions or entrances from what it sees. The test compares what it reads from the working tree, fact by fact, with `src/test/resources/com/escapecrystalnotify/differential/candidate-catalog.txt`. After a deliberate table change, save it again with `-PupdateCatalog` and review the diff.

`HarnessSelfTest` checks the harness itself:

- every probe resolves in both versions
- a version run twice matches itself
- a deliberate change (clearing the target regions) is caught
- the anchor positions are where the tables say they are
- golden files round-trip
- instance coordinates map back to the same real tile for every rotation
- the fake camera puts the player and nearby entities on the canvas
- every panel line is read with its text (RuneLite's `LineComponent` has no getters, so text was once recorded as empty `LineComponent()` placeholders)

## Adding to it

- **New behaviour:** add a scenario in `Scenarios`. A `step` is recorded, while `quietly` only sets up the next step.
- **A bug found but not fixed yet:** add a scenario to `EdgeCases` and a `@KnownBug` test to `KnownBugTest`, plus a control test that shows the check passes where things work.
- **A deliberate area table change:** save the catalog again with `-PupdateCatalog`.
- **A field renamed in the candidate:** add the new name to that key's list in `Snapshots.PROBES`. `HarnessSelfTest` fails until you do.
- **An intended change:** add a line to `expected-differences.txt` that names its commit, kept as narrow as you can (scenario, step, key and value).
- **Once the restructure is merged:**
  1. Record the golden traces from the merged branch with `recordDifferentialGolden -PbaselineRef=master`, and commit them.
  2. Empty `expected-differences.txt` and the `KnownChanges` list, since those changes become the baseline.

  CI then checks later changes against the new behaviour.

## Recording the real client

The suite compares two builds of the plugin through the same fake client. A fake that differs from the real client feeds both builds the same wrong input, so the comparison can't see it. Recordings of the real client are the evidence for what `Driver` and `FakeGame` should do.

The dev launcher, `EscapeCrystalNotifyPluginTest`, also loads the **Escape Crystal Recorder** plugin (`src/test/java/com/escapecrystalnotify/recorder`). It is never shipped. Run the launcher with the project folder as the working directory, and recordings are saved in `src/test/client-recordings/`. Set `-Drecorder.dir=<folder>` to save them elsewhere. When the client isn't started from the project, they go to `.runelite/escape-crystal-recordings`.

| How | What it does |
|---|---|
| The "Recording" setting, or `::rec start <name>` | Starts a recording. The setting also works on the login screen, so a login can be recorded |
| The "Recording" setting, or `::rec stop` | Stops it and saves the file |
| `::rec mark <text>` | Writes a marker, such as "clicking the ladder now" |
| `::rec save <name>`, or the save hotkey | Saves the rolling buffer: the last 60 seconds (set by "Rolling buffer"), kept in memory all the time. Use it after something you didn't expect |
| `::rec` | Says what is being recorded |

Record one action per file, named after the `Driver` step it checks: `arrive`, `arriveLoading`, `reloadAround`, `instance`, `hop`, `login`, `logout`, `connectionLost`, `changeNpc`, a right-click on an entrance, and opening the quest list.

Each line of a recording is one of these:

- `# ...`: the header and markers
- `@ state=... player=x,y,plane [real=...] region=... [instance] world=...`: the game state and where the player is, written when either changes. `real` is the position on the real map inside an instance
- `t=<tick> c=<game cycle> +<ms> <event> ...`: an event, in the order the client sent it. The milliseconds count from when the recorder started
- `~ ClientTickx30 BeforeRenderx31 ...`: events only counted, written just before the next line, so their order relative to everything else is kept

The events written in full are:

- game state changes, with the varbits the plugin reads, the inventory and equipment, and whether there is a local player
- game ticks, with idle ticks, health bar and animation
- the plugin's varbits (more can be added in the settings)
- inventory and equipment changes
- NPC spawns, despawns and changes, with the old definition's ID
- the local player's spawns, despawns and animations
- menus opened and options clicked, with identifiers and parameters
- interfaces loaded and closed, and world views loaded and unloaded
- scene objects within "Object radius" of the player or with a watched ID, with the scene tiles a game object covers

Everything else the plugin subscribes to is counted. That includes client ticks, frames, menu sorts, other scene objects and other varbits.

## Known limits

- **Wall-clock time:** the fake game has its own clock (`TestClock`, shared with the unit tests): 600 ms per tick, 20 ms per frame, and the whole gap while the connection is lost. It is bound as `java.time.Clock`, which the working tree reads for the login's length and the combat grace period. Master reads the system time for those, so keys derived from them either come out stable within a fast run or are caught by the twice-run check. The 3D crystal spins and bobs on the clock, so its rotation and height aren't compared.
- **Item images** count as already loaded, as cached ones are in the client, so the "still loading" path isn't exercised. On the first frame an entrance appears, the branch draws its icon one frame later than master. That shows up only as a pixel difference.
- **Coverage:** the scenarios run 88% of the working tree's lines and 61% of its branches. Most of what they miss:
  - the debug panel, which changed on purpose and isn't compared
  - the parts of the player mask, crystal fill and clearance, and teleport NPC that need real models

  Their own unit tests in `src/test` cover those.
- **Java 11:** CI builds with Java 11, and the suite has been run locally on Java 16.
- **Menu entries:** object entries carry their object's scene tile in `param0` and `param1`, as the client sets them, and entries built with `MenuSpec.widget(option, componentId)` link to a widget. Entries built with plain `MenuSpec.widget(option)` have no widget. NPC entries use the NPC ID as their identifier where the client uses the NPC's index; the plugin reads their NPC instead.
- **Accuracy of the fake:** a call the fake doesn't model returns zero, false, empty or a stub. That is the same in both versions, but it can hide behaviour that depends on a real value. Add the method to `FakeGame` when a scenario needs it.
