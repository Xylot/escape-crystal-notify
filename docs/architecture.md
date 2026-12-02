# Plugin architecture

The plugin is split by feature. Each feature package holds its own state ("monitors") and the overlays that draw it. `EscapeCrystalNotifyPlugin` starts and stops everything and routes RuneLite events to the monitors in a fixed order.

## Packages

All under `com.escapecrystalnotify`.

| Package | What it holds |
|---|---|
| (root) | `EscapeCrystalNotifyPlugin`, `EscapeCrystalNotifyConfig`, and `ImageCache`, every image the overlays and info box draw, unscaled or scaled |
| `account` | `HardcoreType`, plus monitors for the account type, Western elite diary and Zulrah death (`AccountMonitor`) and how long the player has been logged in (`SessionMonitor`, on a clock, counted from the plugin's start when it started part way through a login) |
| `crystal.monitors` | The Escape Crystal's state: inventory, inactivity and the published `CrystalState` |
| `crystal.overlays` | What the crystal overlays share: their status text (`CrystalStatusText`) and where they may show (`CrystalVisibility`) |
| `crystal.overlays.inventory` | The crystal's highlight and text in the inventory and equipment |
| `crystal.overlays.widget` | The active and inactive on-screen widgets |
| `crystal.overlays.infobox` | The info box and the controller that adds and swaps it |
| `crystal.overlays.player` | The player outline and the crystal circle drawn on the ground |
| `crystal.overlays.model` | The 3D crystal drawn above the player |
| `crystal.teleport` | The NPC shown when the crystal teleports the player, and the trigger that decides when to show it |
| `location` | `RegionTargets`: the regions selected in the settings for this account type, rebuilt with `refresh` |
| `location.regions` | The region table (`RegionDefinition`, written with `RegionBuilder` and `EntranceDefinition`'s `object`, `npc` and `objectOrNpc` factories), its region type, death rules and chunk and plane rules, and the entrance rules' own types (`EntranceDirection`, `EntranceTargetType`). `RegionIndex` builds every lookup from the table: which entrance an object is and who owns it, the entrance ID and rule sets, the floor, teleport and other region sets, and the regions the settings select for an account type. Each boss and raid's entry also answers what the side panel shows for it: its icon, its default maximum crystal setting, and whether the player can set one; `RegionIndex.ENCOUNTERS` lists them by name |
| `location.monitors` | `LocationMonitor`: where the player is and which region rules apply, published each tick as a `LocationState` |
| `location.overlays` | The "teleport does not work here" panel |
| `entrance` | The spawned objects and NPCs the table's entrance definitions match (`EntranceTarget`), and located entrances |
| `entrance.monitors` | `EntranceMonitor`: records entrance objects and NPCs as they spawn and removes each as it despawns, rechecks NPCs still in view after a load, and picks the valid ones each tick |
| `entrance.overlays` | Entrance highlights |
| `entrance.thresholds` | Warning thresholds: the maximum crystal setting per encounter |
| `entrance.warnings` | `EntranceWarnings`: what each valid entrance warns about. The crystal warning: it does not work there, it is inactive, or its setting is above the encounter's maximum. The six-hour warning: a safeguarded boss's, in its lobby, which ignores the crystal and the entrance settings and takes the crystal warning's place in the menu. The entrance overlay (which draws both, the six-hour one on top) and the "Enter" menu warning both draw from it |
| `entrance.thresholds.ui` | The warning threshold side panel, its toolbar button (`SidePanelController`) and the "Set crystal maximum" chatbox prompt |
| `safeguard` | Logout safeguards and six-hour warnings for the bosses marked with `.safeguard(...)` in the region table (Leviathan and Doom), which gives each one's name, lobby chunks and, for Doom, the floor rule, and marks its entrance for the logout bug. `SafeguardDefinition` is that entry's safeguard: it knows its table entry and fills in the notices from its name, `RegionIndex.SAFEGUARDS` lists them all, and `SafeguardSettings` reads its settings from `ConfigManager`. Both are written as templates filled in by `SafeguardDefinition.fill` (`{name}SixHourMode` is `doomSixHourMode`, `WARNING: {NAME} BUG` is `WARNING: DOOM BUG`); a setting never saved reads as its default from `SafeguardDefaults`. The config interface still declares every key, since RuneLite builds the settings screen from it, but its safeguard sections are generated: `./gradlew generateSafeguardConfig` writes one per safeguarded boss from `src/test/resources/com/escapecrystalnotify/safeguard-config-section.txt`, keeping the committed order and appending new bosses, and the sections after them take their positions from `AFTER_SAFEGUARD_SECTIONS`. The output is committed, so the Plugin Hub compiles it as ordinary source; `SafeguardConfigTest` fails when it is out of date or the section positions have a gap. The monitor, panel, entrance highlight and menu code are shared |
| `notification` | When to send the missing, inactive, time-remaining and left-click notifications |
| `menu` | All menu changes: entrance warnings, blocked logout, "Set crystal maximum" and the fix confirmation |
| `debug` | `DebugMode`, which holds everything that only works in a developer build: the debug switch, the testing overrides (account type, diary, Zulrah revive and login time) and the debug entrance IDs. Then `DebugReport`, which reads every monitor into sections that both the overlay (`DebugOverlay`) and the debug panel draw, plus `DebugChangeLog`, which records what changed between ticks |
| `debug.panel` | The developer-mode side panel and its toolbar button (`DebugPanelController`): every overlay section and the panel-only ones, searchable and collapsible, with a change log and a copy-to-clipboard report |
| `util` | Tick and second conversion, chunk IDs (`Chunks`), ID parsing, scene bounds, centred panel text (`PanelText`), and `RealMap`, which converts entrance locations inside instances back to the real map |

Dependencies point one way. `account`, `util` and `DebugMode` sit at the bottom; monitors ask `DebugMode` for an override rather than checking for developer mode themselves. `location` reads `account`, and `entrance` reads `location`; nothing in `location` reads `entrance`. `entrance.thresholds` reads `entrance`, and `entrance.warnings` reads the thresholds and the crystal. `safeguard`, `notification` and `menu` read the monitors below them. Overlays read monitors and never the plugin, except for passing it to RuneLite's `Overlay(Plugin)` constructor.

## Order within a game tick

The plugin's `onGameTick` updates monitors in this order. Later steps read state that earlier steps set in the same tick:

1. `AccountMonitor`: account type. If it changed, `RegionTargets` is rebuilt.
2. `LocationMonitor`: position and region rules. With no local player, the rest of the tick is skipped.
3. `EntranceMonitor`: re-checks entrance NPCs after a region load, then picks the valid entrances.
4. `CrystalMonitor`: publishes the new `CrystalState`.
5. The 3D crystal's state.
6. `NotificationMonitor`: drops a time-remaining warning not yet sent if there was input, then decides what to notify.
7. The info box.
8. The debug panel takes its snapshot, so notifications about to be sent still show as pending.
9. Notifications are sent.

`SessionMonitor` needs no step: it notes when a login finishes and measures from then on a clock.

Spawn, despawn, item container, menu, settings, profile and game state events go through the plugin too, so their order is visible in one place. Any change to the plugin's own settings, and any profile switch, rebuilds everything worked out from them; only a maximum crystal setting refreshes just the side panel. No monitor subscribes to RuneLite's event bus itself. For example, a spawned NPC goes to `EntranceMonitor` first and then to `SafeguardMonitor`, and every settings change reaches `CrystalMonitor` before the plugin ignores other plugins' groups, because the crystal watches Menu Entry Swapper's left-click setting.

Every monitor and every class that more than one part injects is a `@Singleton`. They take their parts through `@Inject` fields. Overlays take theirs through the constructor, since RuneLite's `Overlay(Plugin)` needs the plugin there. `CrystalMonitor` and `WarningThresholds` do too: each turns `ConfigManager` into a plain function, and their second constructor lets tests pass their own settings instead. `WiringTest` builds the plugin through Guice and fails if any part gets its own copy.

## Tests

`PluginTestSupport` wires a plain `new EscapeCrystalNotifyPlugin()` with real monitors. Tests can then call the plugin's event handlers and read or set any monitor field by name.

The differential suite in `src/differential` plays the same scenarios through `master` (or saved golden traces) and this working tree and compares everything each version knows and does. Its `KnownBugTest` also checks what the working tree should do in known edge cases, including bugs not fixed yet. See [differential-tests.md](differential-tests.md).

`./gradlew pitest` runs mutation testing on the plugin's logic: it makes small changes to the code, one at a time, and reports each change the unit tests don't notice. The report is in `build/reports/pitest/index.html`.
