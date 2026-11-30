# Differential tests

The differential suite plays the same input through two builds of the plugin and compares what each one knows and does after every step. It exists to check that a restructure changes nothing it didn't mean to.

- **Baseline:** a git ref, `master` by default, built from source. It can also be a set of golden traces recorded from one earlier.
- **Candidate:** this working tree.

None of these tasks are part of `check` or CI.

## Running it

| Command | What it does |
|---|---|
| `./gradlew differentialTest` | Builds `master` from git and compares it with the working tree |
| `./gradlew differentialTest -PbaselineRef=<ref>` | Compares with any other branch, tag or commit instead |
| `./gradlew recordDifferentialGolden` | Compares as above, and saves the baseline's traces to `src/differential/golden` |
| `./gradlew differentialGoldenTest` | Compares with the saved traces. It needs no baseline build or git history, so it keeps working after the restructure is merged |

Options for any of them:

- `-Ponly=<text>` runs only the scenarios whose name contains `<text>`, for example `-Ponly=leviathan`.
- `-PskipSweeps` leaves out the generated sweeps, which take most of the time.
- `-PstrictPixels` fails on drawing differences as well (see "Pixels" below).
- Setting the environment variable `DIFFERENTIAL_DEBUG=1` prints the stack trace of every exception the plugin throws.

Results:

- `build/reports/differential/<task>.md`: every scenario, its differences, and what it exercised
- `build/reports/tests/<task>`: the usual JUnit report
- `build/reports/jacoco/differential`: coverage of the working tree's code by the scenarios

## How it works

| Part | Role |
|---|---|
| `PluginVersion` | Loads one build in its own class loader, so both builds can run in one JVM despite sharing class names. The harness never compiles against the plugin and reaches it by name only |
| `FakeGame` | The game the plugin sees: the player, the scene, instances (with rotated template chunks), varbits, quests, world types, inventory and equipment, idle time, spawned objects and NPCs (optionally in another world view, like a boat), and the open menu. Positions are always given on the real map; inside an instance they are mapped to instance coordinates, so the plugin has to translate them back as it does in game |
| `Session` | Builds the plugin through Guice as RuneLite does. Every RuneLite service is a recording stand-in: notifications, overlays, info boxes, toolbar buttons, chatbox prompts, settings writes, key listeners, event-bus subscribers, the client thread and the outline renderer. Events reach the `@Subscribe` methods in priority order. Exceptions are recorded, not thrown |
| `Driver` | The steps a scenario can take. Each sends the events the real client would, in its order. For example, arriving somewhere sends `LOADING`, clears the scene and then sends `LOGGED_IN` |
| `Snapshots` | Reads each version after each step: the internal state below, plus everything it did |
| `Differ`, `ExpectedDifferences`, `Report` | Compare the traces, mark intended differences, and write the report |

### What is compared

**Internal state.** The restructure kept most field names and only moved them into monitors, so each key is found by name anywhere in the plugin's object graph. `Snapshots.PROBES` lists each key and the names it may have. The keys cover:

- account type and diary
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
- What every overlay draws: its size, its panel text, the outlines it requests, and a hash of its pixels

**Fixed tables.** Every setting's key, type, default, name, description and position. Every side-panel boss's icon, default warning threshold and saved threshold key.

### Inputs

`Scenarios` holds hand-written sequences for behaviour a sweep can't reach:

- **Arriving in a boss region:** every account type and crystal state, including equipped, stored, and left-click turned off
- **Inactivity countdowns:** in seconds and in ticks, with held keys, camera zoom, cutscenes and combat
- **Zulrah:** diary, exclusion and revive combinations
- **Teleport-disabled regions,** with quest states
- **Entrances:**
  - the Godwars door from each side, including its own tile
  - "Set crystal maximum": invalid input, a value below the minimum, and a value typed after switching profile
  - with deprioritising turned off, with the crystal inactive, and in PvP worlds
- **Special cases:** Hydra, the Inferno and Fight Caves, the Whisperer, Nightmare, Yama, and the Mysterious Figure
- **Leviathan and Doom safeguards** in every mode, with six-hour warnings and the Doom floor
- **Brutus:** outside its instance and in each instance rotation
- **Grotesque Guardians** on every floor
- **Raid doorways:** closest-only, varbit constraints and another world view
- **Lifecycle:** logging in, hopping, logging out, turning the plugin off and on, notifications staying sent once, a tick with no local player, the teleport NPC, and an entrance that moves
- **Settings changed mid-session,** debug mode, and the account type changing mid-session

`Sweeps` generates the rest from the union of both versions' region tables (`Catalog`). An entry only one version has is still visited by both. All sweeps run with an active crystal and the player in combat, for each account type.

- **Region sweeps:** stand in every listed region and chunk. Floors cover 0, plus each required floor and the one after it. A set of unlisted regions checks that nothing fires where it shouldn't.
- **Entrance sweeps:**
  - spawn every entrance where the tables say it is, as an object, a wall object or an NPC as its type allows
  - stand the player on it and one tile to each side, hovering its menu each time
  - run once normally and once in a rotated instance
  - set the crystal higher than any warning threshold, so threshold warnings show

### Deciding what counts

- Each hand-written scenario runs twice per version first. Keys that differ between those runs are left out and listed under "Unstable keys", because the harness can't hold them still.
- Differences listed in `src/differential/resources/expected-differences.txt` are reported but don't fail the run. Each line is:

  ```
  scenario glob [@ step glob] | key glob | reason [| candidate value glob]
  ```

  Give the commit that made the change in the reason. Rules that matched nothing are listed at the end of the report.
- "Pixels" differences only fail with `-PstrictPixels`, because small drawing changes are common. They are still counted in the report.
- The "Activity" column shows how many steps were in a warning region, had a valid entrance, had a menu warning the plugin added, and sent notifications. A scenario whose counts are all zero isn't testing what its name says.

`HarnessSelfTest` checks the harness itself:

- every probe resolves in both versions
- a version run twice matches itself
- a deliberate change (clearing the target regions) is caught
- the anchor positions are where the tables say they are
- golden files round-trip
- instance coordinates map back to the same real tile for every rotation

## Adding to it

- **New behaviour:** add a scenario in `Scenarios`. A `step` is recorded, while `quietly` only sets up the next step.
- **A field renamed in the candidate:** add the new name to that key's list in `Snapshots.PROBES`. `HarnessSelfTest` fails until you do.
- **An intended change:** add a line to `expected-differences.txt` that names its commit, kept as narrow as you can (scenario, step, key and value).
- **Once the restructure is merged:** run `recordDifferentialGolden -PbaselineRef=<last release>` and commit `src/differential/golden`, so later changes can be checked with `differentialGoldenTest`.

## Known limits

- **Wall-clock time:** the plugin reads `Instant.now()` for login and combat time, which the harness can't control. Keys derived from it either come out stable within a fast run or are caught by the twice-run check.
- **The inventory overlay** draws through RuneLite's widget-item internals, which the fake doesn't build, so its render records the same exception in both versions. Its state is still compared through the crystal keys.
- **Drawing code:** as of the first recording, the scenarios ran 75% of the working tree's lines and 49% of its branches. Most of what they miss is drawing code: the 3D crystal, ground circle, player mask, crystal fill and clearance, and the inventory overlay. That code needs real models and screen projection, which the fake doesn't provide. Their own unit tests in `src/test` cover them. The debug panel is also barely reached, which is fine because it changed on purpose.
- **Accuracy of the fake:** a call the fake doesn't model returns zero, false, empty or a stub. That is the same in both versions, but it can hide behaviour that depends on a real value. Add the method to `FakeGame` when a scenario needs it.
