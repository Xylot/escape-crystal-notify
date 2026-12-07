# Scenario tests

Run `./gradlew scenarioTest` to check the current plugin, or `./gradlew scenarioCatalog` to generate the browsable catalog in `build/reports/scenarios/index.html`.

A literal cross-product of every setting, player state and place is about 2.7 × 10¹¹ visits. The plugin decides in three steps, and each reads only some inputs, so each step is crossed fully on its own. Single inputs that reach only one rule are tested once. A random sample of whole scenarios guards the split, and so does a test that reads the split from the source.

| Step | What it decides | Reads | Test | Checks |
|---|---|---|---|---|
| 1 | Does this place warn? | The area's rules; account type (4); quests (4); diary (3); 4 area type settings; Teleport Disabled; GH-only areas safe; Zulrah setting | `AreaRulesTest` (768 made-up area kinds × each part × 6,144 situations, called directly); `RealAreasTest` (the real table, the same situations) | ≈15.7 M + 104 k |
| 1 | The player's own region settings over the table | Exclude/include lists, Display Everywhere | `PlayerSettingsTest` (4 lists × 4 table results × 2) | 32 |
| 1 + 2 | Is the account on? | "Hardcore accounts only", account type | `AccountsTest` (8 accounts × 2 × 3 places) | 48 |
| 3 | What is sent | Warns (yes/no); crystal with player, active, left click; 3 notify toggles; threshold (off, not reached, reached); combat required; in combat | `NotificationSendingTest` | 1,536 |

Tested once (`SingleInputsTest`): where the crystal is (7), the time-remaining format × delay × threshold (27), input restarting and dropping the countdown, combat grace period edges (9), each area quest (8), hopping, logging in again and restarting the plugin. Over time: `TransitionScenariosTest`.

Guards:
- `RandomSampleTest` plays 2,000 whole scenarios drawn from every axis at once. Half are redrawn until they notify something. The draws are seeded and can be changed with `-Dscenario.seed` and `-Dscenario.samples`.
- `DecisionBoundariesTest` reads the plugin's source. It fails if a step starts reading a setting or fact its cross-product does not vary. When that happens, add the input to the step's axes and to `Rules`.
- `RuleCoverageTest` lists every `EntranceDefinition` and `AreaBuilder` rule and every `CrystalState` fact, each with where it is tested, and which crystal facts each class reads. It fails when a rule or fact is added, or a class starts reading a crystal fact it did not, since the cross-products above only vary what they were written to. When that happens, give it a place in the tests (`Rules.EntranceKind`, `Place.Area` and `SyntheticAreas`, or the scenario `Crystal`; or a unit test), then add it to the list.

`Rules` holds the expected results for all three steps, written from the spec. `Place.Area` describes both real places (checked against the table by `PlacesTest`) and made-up ones (built by `SyntheticAreas` with the plugin's own `AreaBuilder`).

### Beyond notifications

Everything else the plugin shows is played through it, a frame at a time where it draws. `Game.displays()` draws each overlay and reads what it drew. Each test gives every display its own colour, so the colour drawn says which display drew and in which state.

| What | Reads | Test | Cases |
|---|---|---|---|
| Crystal displays: info box, widgets, inventory and non-hardcore highlight, outline, circle, 3D crystal, teleport-disabled panel | Steps 1 and 2 through `CrystalVisibility`; each display's own on and "everywhere" switches (set alike, as none reads another's); "only inactive widget"; the non-hardcore highlight; the crystal | `DisplaysTest` (8 kinds of place × 3 accounts × 5 crystals × 16 switch sets) | 1,920 |
| Entrance overlay, the warning above "Enter", "Set crystal limit" | Entrance kind (ordinary, prioritized, crystal does not work); boss or dungeon; GH-only; only the entrance warns; player past it; region excluded; area types; account; crystal under and over the limit; the three switches (set alike); PvP world | `EntrancesTest`, on a made-up area | 9,216 |
| Changes while playing: the crystal | Every crystal into every other, before and after what was raised is sent, in combat or fighting later, with and without time remaining | `ChangesWhilePlayingTest`, against `Rules.timeline` | 576 |
| Changes while playing: the place | Exclude, include, an area type, Display Everywhere, "hardcore only", the Zulrah setting, a quest finished, the Zulrah revive used, leaving and coming back | `ChangesWhilePlayingTest` | 132 |
| Safeguards | Each boss; logout and six-hour modes; account and "hardcore only"; the panel's three switches; warning due or not; crystal ready or not. Logout blocked in the lobby, fight and between floors; the panel's parts; the six-hour warning at the entrance | `SafeguardsTest` | 1,728 |
| Debug settings | Developer build or not, with each override: account type, Zulrah diary, login time, debug entrances, the debug overlay | `DebugOverridesTest` | 112 |

Situations no single rule names, each played once as a story:
- `EntranceSituationsTest`: several bosses' entrances in one region, entrances side by side with different limits, copies of one entrance (and the closest one only), one ID shared by two bosses, entrances behind the player, inside an instance, over the region border, through a scene reload, an NPC entrance that changes or whose fight starts, a menu with several "Enter"s, and a debug entrance with a table entrance's ID.
- `EntranceRegressionTest`: first-hover warnings after NPC entrance reloads and the right-click limit action on real entrance targets.
- `PlaceSituationsTest`: overlapping areas, an area on one floor only, and walking between excluded and included regions.
- `SessionSituationsTest`: the teleport NPC when the crystal is used and not when it is only moved, another account logging in where the player stands, another settings profile, and restarting the plugin mid-countdown.
- `SafeguardJourneysTest`: lobby, fight, lobby and on to a second boss, and the six-hour warning coming due in the lobby.

`Rules.timeline` works a tick at a time from the notification rules, and agrees with `Rules.sent` when nothing changes, which a test checks.

Behaviour these tests pin down, worth knowing:
- Missing, inactive and left-click are raised once, on entering. A change to the crystal while inside raises nothing new. One raised and still waiting (for combat) is dropped once the crystal is fixed: pick up a missing crystal out of combat, then fight, and nothing is sent. *(Changed 5 December 2026: it used to be sent anyway.)*
- Debug entrances are only warned about where entrances are (a warning or entrance region), not anywhere they appear, despite `DebugMode`'s description.

Six deliberate bugs, one at a time, were each caught by the targeted test and by the random sample:
- a safe rule ignored in GH-only areas
- a left-click warning without a crystal
- the ticks format read as seconds
- include beating exclude
- the grace period off by one
- step 3 reading a step 1 fact (also caught by the boundaries test)
