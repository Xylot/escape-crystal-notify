# Plugin architecture

The plugin is split by feature. Each feature package holds its own state ("monitors") and the overlays that draw it. `EscapeCrystalNotifyPlugin` starts and stops everything and routes RuneLite events to the monitors in a fixed order.

## Packages

All under `com.escapecrystalnotify`.

| Package | What it holds |
|---|---|
| (root) | `EscapeCrystalNotifyPlugin` and `EscapeCrystalNotifyConfig` |
| `account` | `HardcoreType`, plus monitors for the account type and the quests that remove an area (`AccountMonitor`, which reads `AreaIndex.AREA_QUESTS` after a login or a quest-complete scroll, as RuneLite has no quest-completed event) and how long the player has been logged in (`SessionMonitor`, on a clock, counted from each login, or from the plugin's start when it started part way through one; logging out, hopping or switching the plugin off ends the count) |
| `crystal.monitors` | The Escape Crystal's state: inventory, inactivity and the published `CrystalState` |
| `crystal.overlays` | What the crystal overlays share: their status text (`CrystalStatusText`) and where they may show (`CrystalVisibility`) |
| `crystal.overlays.inventory` | The crystal's highlight and text in the inventory and equipment |
| `crystal.overlays.widget` | The active and inactive on-screen widgets |
| `crystal.overlays.infobox` | The info box and the controller that adds and swaps it |
| `crystal.overlays.player` | The player outline and the crystal circle drawn on the ground |
| `crystal.overlays.model` | The 3D crystal drawn above the player |
| `crystal.teleport` | The NPC shown when the crystal teleports the player, and the trigger that decides when to show it |
| `location` | `SupportedAreas`: every boss, raid, dungeon and minigame the plugin knows, written with `AreaBuilder`'s `boss`, `raid`, `dungeon` and `minigame` factories (`.teleportDisabled()` marks an area the crystal cannot teleport out of, which the Teleport Disabled setting selects whatever its type's setting) and `EntranceDefinition`'s `object`, `npc` and `objectOrNpc`. Every rule that takes a list, such as `regions` or `excludeChunks`, adds to what earlier calls gave, so it can be split over several calls. Only the data lives here; each entry builds a `AreaDefinition`. An entry's name is the key its maximum crystal setting is saved under, so renaming a boss or raid loses that setting |
| `location.areas` | An area is one entry of `SupportedAreas`; a region is always the game's 64×64 map square, by region ID. `AreaDefinition`, one area checked and worked out from its builder, with its area type (`BOSS`, `RAID`, `DUNGEON` or `MINIGAME`), death rule (`ALL_HARDCORE`, or `GROUP_HARDCORE_ONLY` from `groupHardcoreOnly()`), its own regions and its entrance's, and chunk and plane rules. Each boss and raid's definition also answers what the side panel shows for it: its icon, its default crystal limit, and whether the player can set one. `AreaIndex` builds the region lookups across every area: `ENCOUNTERS` (the bosses and raids by name), the floor, teleport and other region sets, and the regions an `AreaSelection` selects: the area types switched on, the Teleport Disabled setting, the account type and its completed quests. `AreaSafeRule`: when an area counts as safe although selected, written with `safeWhileVarbits` and `onlyWithSetting` (Zulrah, while the elite diary's free revive is unused). An area marked `untilQuestCompleted` is left out of every region lookup once its quest is done, so another area covering the same region decides it |
| `location.monitors` | `LocationMonitor`: where the player is and which region rules apply, published each tick as a `LocationState`. `SelectedRegions`: the regions the settings select for this account, rebuilt with `refresh` from the settings, the account type and its completed quests (with `includeRegionIds` and `excludeRegionIds` applied); `isSelected` also applies each area's safe rule live |
| `location.overlays` | The "teleport does not work here" panel, which decides itself when it shows (`isWarningShown`): in a teleport-disabled region with its setting on |
| `location.entrances` | `EntranceDefinition`, an area's entrance rules, and their own types (`EntranceDirection`, and `EntranceKind`: `OBJECT`, `NPC` or `OBJECT_OR_NPC`, like the factories). `EntranceIndex` builds the entrance lookups: which entrance an object or NPC is, which area owns it, and the entrance ID and rule sets. Then the spawned objects and NPCs those definitions match (`EntranceTarget`), and located entrances |
| `location.entrances.monitors` | `EntranceMonitor`: records entrance objects and NPCs as they spawn and removes each as it despawns, rechecks NPCs still in view after a load, and picks the valid ones each tick |
| `location.entrances.overlays` | Entrance highlights: `EntranceOverlay` draws one warning per entrance, styled by its `EntranceWarnings.Kind` |
| `location.entrances.warnings` | `EntranceWarnings`: what each valid entrance warns about. The crystal warning: it does not work there, it is inactive, or its setting is above the encounter's crystal limit. The six-hour warning: a safeguarded boss's, in its lobby, which ignores the crystal and the entrance settings. The entrance overlay and the "Enter" menu warning both draw from it and show one warning per entrance, a crystal warning before the six-hour one |
| `limits` | `CrystalLimits`: each boss and raid's crystal limit, the longest crystal teleport delay the player accepts there, read from the active profile and kept until the plugin clears it on a settings change or profile switch, as the entrance highlight and menu read it every frame. It defaults to the area's `crystalLimit(...)` in `SupportedAreas` and is saved under `maximumSeconds_` and the area's key, the name these settings have always had |
| `limits.ui` | The crystal limit side panel, its toolbar button (`CrystalLimitPanelController`) and the "Set crystal limit" chatbox prompt (`CrystalLimitInput`) |
| `safeguard` | Logout safeguards and six-hour warnings for the bosses given a `safeguard(...)` in `SupportedAreas` (Leviathan and Doom), which gives each one's name, lobby chunks and, for Doom, the floor rule, and marks its entrance for the logout bug. `SafeguardDefinition` is that entry's safeguard: it knows its table entry and fills in the notices from its name, `AreaIndex.SAFEGUARDS` lists them all, and `SafeguardSettings` reads each of its settings through the config interface method declared with its key, found once, so RuneLite keeps and clears the values as for any other setting. Both are written as templates filled in by `SafeguardDefinition.fill` (`{name}SixHourMode` is `doomSixHourMode`, `WARNING: {NAME} BUG` is `WARNING: DOOM BUG`); a setting never saved reads as its default from `SafeguardDefaults`. The config interface declares every key, since RuneLite builds the settings screen from it and `SafeguardSettings` reads through it, but its safeguard sections are generated: `./gradlew generateSafeguardConfig` writes one per safeguarded boss from `src/test/resources/com/escapecrystalnotify/safeguard-config-section.txt`, keeping the committed order and appending new bosses, and the sections after them take their positions from `AFTER_SAFEGUARD_SECTIONS`. The output is committed, so the Plugin Hub compiles it as ordinary source; `SafeguardConfigTest` fails when it is out of date or the section positions have a gap. The monitor, panel, entrance highlight and menu code are shared |
| `notification` | When to send the missing, inactive, time-remaining and left-click notifications |
| `menu` | All menu changes: entrance warnings, blocked logout, "Set crystal limit" and the fix confirmation |
| `debug` | `DebugMode`, which holds everything that only works in a developer build: the debug switch, the testing overrides (account type and login time; the Zulrah diary override is read by Zulrah's area safe rule) and the debug entrance IDs. Then `DebugReport`, which reads every monitor into sections that both the overlay (`DebugOverlay`) and the debug panel draw, plus `DebugChangeLog`, which records what changed between ticks |
| `debug.panel` | The developer-mode side panel and its toolbar button (`DebugPanelController`): every overlay section and the panel-only ones, searchable and collapsible, with a change log and a copy-to-clipboard report |
| `util` | `ImageCache`, every image the overlays and info box draw, unscaled or scaled; tick and second conversion, chunk IDs (`Chunks`), ID parsing, adding to the area table's lists (`Lists`), reading and checking varbits (`VarbitConstraints`), scene bounds, centred panel text (`PanelText`), settings kept between reads until cleared (`SettingsCache`), and `RealMap`, which converts entrance locations inside instances back to the real map |

Dependencies point one way. `account`, `util` and `DebugMode` sit at the bottom; monitors ask `DebugMode` for an override rather than checking for developer mode themselves. `location` reads `account`. Within it, `SupportedAreas` and the two indexes tie `location.areas` and `location.entrances` together: an area holds its entrance, and the entrance index asks which area owns an entrance. The entrance monitor, overlays and warnings read the location monitor and the indexes, and nothing in `location.areas` or `location.monitors` reads them. `limits` reads `location.areas`, and `location.entrances.warnings` reads the limits and the crystal. `safeguard`, `notification` and `menu` read the monitors below them. Overlays read monitors and never the plugin, except for passing it to RuneLite's `Overlay(Plugin)` constructor.

## Order within a game tick

The plugin's `onGameTick` updates monitors in this order. Later steps read state that earlier steps set in the same tick:

1. `AccountMonitor`: account type. If it changed, `SelectedRegions` is rebuilt.
2. `LocationMonitor`: position and region rules. With no local player, the rest of the tick is skipped.
3. `EntranceMonitor`: re-checks entrance NPCs after a region load, then picks the valid entrances.
4. `CrystalMonitor`: publishes the new `CrystalState`.
5. The 3D crystal's state.
6. `NotificationMonitor`: drops a time-remaining warning not yet sent if there was input, then decides what to notify.
7. The info box.
8. The debug panel takes its snapshot, so notifications about to be sent still show as pending.
9. Notifications are sent.

`SessionMonitor` needs no step: it notes when a login finishes and measures from then on a clock.

RuneLite keeps the plugin's parts while it is switched off, and they hear nothing meanwhile, so starting the plugin resets what could be stale: the session count, the location, the Doom floor state and the notification monitor's record of having entered a warning region.

Spawn, despawn, item container, menu, settings, profile and game state events go through the plugin too, so their order is visible in one place. Any change to the plugin's own settings, and any profile switch, rebuilds everything worked out from them; only a crystal limit refreshes just the side panel and the kept limits. No monitor subscribes to RuneLite's event bus itself. For example, a spawned NPC goes to `EntranceMonitor` first and then to `SafeguardMonitor`, and every settings change reaches `CrystalMonitor` before the plugin ignores other plugins' groups, because the crystal watches Menu Entry Swapper's left-click setting.

Every monitor and every class that more than one part injects is a `@Singleton`. They take their parts through `@Inject` fields. Overlays take theirs through the constructor, since RuneLite's `Overlay(Plugin)` needs the plugin there. `CrystalMonitor` and `CrystalLimits` do too: each turns `ConfigManager` into a plain function, and their second constructor lets tests pass their own settings instead. `WiringTest` builds the plugin through Guice and fails if any part gets its own copy.

## Tests

`PluginTestSupport` wires a plain `new EscapeCrystalNotifyPlugin()` with real monitors. Tests can then call the plugin's event handlers and read or set any monitor field by name.

The differential suite in `src/differential` plays the same scenarios through `master` (or saved golden traces) and this working tree and compares everything each version knows and does. Its `KnownBugTest` also checks what the working tree should do in known edge cases, including bugs not fixed yet. See [differential-tests.md](differential-tests.md).

The area table is written in the code, so the rules it must keep are checked by `AreaTableTest` rather than while the plugin runs: no region has two chunk or floor rules, floor rules, excluded chunks and safe rules stay inside their own area, names and entrance IDs are unique, every default crystal limit is at least the minimum, and each safeguarded boss has its own lobby and regions with its entrance in the lobby.

`./gradlew pitest` runs mutation testing on the plugin's logic: it makes small changes to the code, one at a time, and reports each change the unit tests don't notice. The report is in `build/reports/pitest/index.html`.
