# Scenario tests: plan

Parts 1 to 3 are the original draft: the simulation structure, every player/config/place permutation with its expected result, and made-up areas covering every combination of area rules. **Part 4 is what is built** (`./gradlew scenarioTest`, in `src/test/java/com/escapecrystalnotify/scenario`), and replaces Part 2's single matrix and `Oracle` with a full cross-product per decision step. `./gradlew scenarioCatalog` writes `build/reports/scenarios/index.html`, a page listing every scenario checked, with what each expects.

---

## Part 1: Simulation structure

### What to reuse from `src/differential`

The differential harness already has a faithful fake client. Its lower layers have nothing to do with comparing two builds:

| Reuse as is | Why |
|---|---|
| `FakeGame` | Player, scene, instances, varbits, quests, world types, inventory/equipment, health bar, spawned entities, menus |
| `FakeClock` (now `testing.TestClock`) | 600 ms ticks, bound as `java.time.Clock`, which the combat grace period reads |
| `Session` | Builds the plugin through Guice with recording stand-ins. `Notifier` calls are recorded, which is what these tests assert on |
| `Driver` | Low-level steps that send events in the real client's order (`arrive`, `walk`, `reloadAround`, `instance`, `login`, `hop`, `varbit`, `questState`, `inventory`, `healthBar`, `setting`...) |
| `Settings`, `Stubs` (now `testing.Stubs`) | Config proxy and stand-ins |
| `Catalog.regionCentre` / `chunkCentre` | Real coordinates for a region or chunk |
| `Scenarios.crystal(Crystal)` and `Scenario.applyAccount` | Already set up each crystal state and account type the way the game reports them |

Leave out `PluginVersion`, `Differ`, `Trace`/golden files, `ExpectedDifferences`, `KnownChanges` and `Report`. Scenario tests run one build and assert outcomes; they don't compare.

**Proposed move:** extract the reusable layer into its own source set, `src/sim`, that `differential` and the new `scenario` set both depend on. The scenario tests compile against the plugin directly, so they don't need class-loader isolation. They read only what the plugin *does* (notifications sent, menu, overlays), never monitor fields, so a restructure doesn't break them, as with `KnownBugTest`. Add a `scenarioTest` task to `check`; unlike the differential suite it needs no baseline. *(Superseded: the Plugin Hub accepts no source set but `src/main` and `src/test`, so all three suites now share `src/test`, told apart by package. See [architecture.md](architecture.md).)*

### New layers (`src/scenario/java/com/escapecrystalnotify/scenario`)

```
Players     test player profiles      account × crystal × quests × diary × combat
Configs     test config profiles      DEFAULTS plus named deltas
Places      named places              the real coordinate plus what the place *is* (kind, not result)
Game        high-level driver         travel, idle, fight, complete a quest, log in, change a setting
Outcome     what happened             notifications by tick, menu warnings, panels
Oracle      expected results          a small pure function of (Player, Config, Place); see Part 2
```

**`Player`**: an immutable value with a builder, plus named constants for the profiles the tests use most.

```java
Player.HC_NO_CRYSTAL_ALL_QUESTS   = Player.of(HARDCORE).crystal(MISSING).quests(ALL);
Player.HC_ACTIVE_NO_QUESTS        = Player.of(HARDCORE).crystal(ACTIVE).quests(NONE);
Player.HCGIM_NO_CRYSTAL           = Player.of(GROUP_HARDCORE).crystal(MISSING);
Player.HCM_NO_CRYSTAL             = Player.of(HARDCORE_MAIN).crystal(MISSING);
Player.MAIN_NO_CRYSTAL            = Player.of(REGULAR).crystal(MISSING);
...
// dimensions
Account  REGULAR, IRONMAN, GROUP_IRONMAN, HARDCORE, GROUP_HARDCORE, HARDCORE_MAIN
Crystal  MISSING, STORED, STORED_WITHOUT_CRYSTAL, INACTIVE, ACTIVE, ACTIVE_NO_LEFT_CLICK, EQUIPPED
Quests   NONE, ALL (every quest in AreaIndex.AREA_QUESTS), or a given set
Diary    NO_ELITE, ELITE_REVIVE_UNUSED, ELITE_REVIVE_USED     (Zulrah's safe rule)
Combat   IN_COMBAT (health bar showing), OUT_OF_COMBAT
```

`Player.applyTo(FakeGame)` reuses `applyAccount` and `crystal(...)`, sets the quest states and diary varbits, and sets the health scale.

**`Config`**: `Config.DEFAULTS` and deltas that read as the setting's meaning, not its key:

```java
Config.DEFAULTS
  .allowNonHardcore()               // requireHardcoreAccountType=false
  .without(BOSS | RAID | DUNGEON | MINIGAME)
  .withoutTeleportDisabled()
  .everywhere()                     // displayEverywhere
  .groupHardcoreRegionsNeutral()    // excludeSafeForRegularHardcoreRegions=false
  .zulrahAlwaysDangerous()          // excludeZulrahWithEliteDiary=false
  .exclude(Place) / .include(Place) // by region
  .noCombatRequired()
  .withoutNotify(MISSING | INACTIVE | LEFT_CLICK)
```

**`Place`**: a name, a real `WorldPoint`, whether it must be entered as an instance, and a hand-written description of what it is (area type, death rule, teleport-disabled, quest, safe rule, instance-only, entrance-only). Write the descriptions by hand rather than reading `SupportedAreas`. Otherwise the oracle repeats the code under test and can't disagree with it. A test checks each `Place`'s description against `SupportedAreas`, so a table change that makes one stale fails loudly.

**`Game`**: high-level events built on `Driver`, each sending what the client would:

```java
game.teleportTo(place)                      // arrive(): LOADING, clear scene, LOGGED_IN
game.walk(from, to).over(ticks)             // a tile path, one walk() + tick() per step; reloadAround() when
                                            // the path leaves the loaded scene, so crossing a region boundary
                                            // sends what the client sends
game.enterInstance(place) / leaveInstance()
game.idle(ticks) / game.input()
game.fight() / game.stopFighting()          // health bar
game.dropCrystal() / pickUpCrystal() / setCrystal(Crystal)
game.completeQuest(q)                       // quest state plus the quest-complete scroll that triggers the reread
game.useZulrahRevive()
game.login() / hop() / logout() / connectionLost(ticks)
game.set(Config delta)                      // a settings change mid-session
```

**`Outcome`**: everything `Session` recorded, keyed by tick: `notifications()`, `notificationsBetween(t0, t1)`, the menu at a hover, and the panels shown. Assertions read as the examples do:

```java
expect(outcome).notified(MISSING, INACTIVE).inOrder().within(2).ticksOf(arrival);
expect(outcome).notNotified().after(arrival);
```

### Shape of the tests

1. **`NotificationMatrixTest`** (parameterized). For each (Player, Config), one session plays a **journey**: neutral → place 1 → idle → neutral → place 2 → ... At every place it compares what was sent with `Oracle.expect(player, config, place)`. A session per (player, config) rather than per triple cuts the start-ups by about 17×. Leaving through neutral each time also checks that flags reset. Failures read like `HC / MISSING / no quests / defaults @ Fight Caves: expected [], got [missing]`.
2. **`TransitionScenariosTest`**: hand-written sequences for what changes mid-region (section C below).
3. **Consolidation:** permutation-style unit tests in `src/test`, such as `HardcoreTypeTest.regionPoliciesMatchAcrossAllFilterCombinations` and `notificationDecisionsMatchAcrossCrystalAndLocationStates`, and parts of `RegionPolicyTest`, `AccountAndLocationRulesTest`, `NotificationTest` and `DisplayAndRegionFixesTest`, become rows in the matrix and are deleted once covered. Tests of a single class's logic stay as unit tests. The differential `enter boss region` scenarios keep their job of comparing against master.

---

## Part 2: Permutations and expected results

### How the result is decided (from the code)

A player is notified on entering a place when all four hold:

1. **Account enabled:** `requireHardcoreAccountType` is off, or the account is hardcore (`HARDCORE`, `GROUP_HARDCORE`, `HARDCORE_MAIN`).
2. **Warning region:** the region verdict below is **W**.
3. **Combat:** `requireCombatForNotifications` is off, or the player was in combat within `combatGracePeriodSeconds`. Otherwise the flags are held, not dropped, and sent once combat starts, while still in the region.
4. **Crystal and toggles:** see the crystal table.

The region verdict, in order of precedence:

```
excluded region            → safe
included region            → W
table DANGEROUS            → W
table SAFE                 → safe
otherwise                  → W if displayEverywhere, else none
```

The table result is the strongest of each covering area's result (DANGEROUS > SAFE > ENTRANCE > NONE). An area's own result:

```
quest done                                         → NONE
outside it / rule unmet (chunk, floor, varbit)     → NONE
safe rule holds (Zulrah diary)                     → SAFE   (whatever the settings)
group-hardcore-only and account is not HCGIM/HCM   → SAFE if excludeSafeForRegularHardcore, else NONE
type not selected (and not TD with TD setting on)  → NONE
entrance part with onlyEntranceWarns               → ENTRANCE
onlyInInstance and not instanced                   → ENTRANCE (has entrance) / NONE
otherwise                                          → DANGEROUS
```

### Equivalence classes

Accounts fall into three classes for region verdicts. All six stay in the matrix, because each is detected differently (varbit 0/1/4, varbit 3, varbit 5, world type):

| Class | Accounts | Enabled by default | GH-only areas |
|---|---|---|---|
| **N** (not hardcore) | REGULAR, IRONMAN, GROUP_IRONMAN | no (only with `allowNonHardcore`) | treated like HC |
| **HC** | HARDCORE | yes | safe (or neutral) |
| **GH** | GROUP_HARDCORE, HARDCORE_MAIN | yes | dangerous |

Crystal state → notifications in a **W** region (all toggles on, combat satisfied). These match the current golden traces:

| Crystal | Sent on entering | Notes |
|---|---|---|
| MISSING | "missing", then "inactive" the next tick | `else if`: one of missing/inactive/time-remaining per tick, so two ticks |
| STORED | "inactive" | the game holds the player's items, as some minigames do, and a varbit says the crystal is among them |
| STORED_WITHOUT_CRYSTAL | "missing", then "inactive" | items held, crystal not among them (changed from master in e3569f6) |
| INACTIVE | "inactive" | |
| ACTIVE | nothing | |
| ACTIVE_NO_LEFT_CLICK | "not set to left click" | Menu Entry Swapper's `item_<crystal>` setting |
| EQUIPPED | nothing | |

With a toggle off: `notifyMissing` off makes MISSING send only "inactive". `notifyInactive` off makes STORED and INACTIVE send nothing, and MISSING and STORED_WITHOUT_CRYSTAL send only "missing". `notifyNonLeftClickTeleport` off makes ACTIVE_NO_LEFT_CLICK send nothing.

So the matrix reduces to **is this place W for this player and config**, mapped through the crystal table. Sections A and B give that verdict.

### A. Places, under default settings

Defaults: hardcore required, every area type on, teleport-disabled on, Zulrah diary exclusion on, GH-only areas safe for HC, Display Everywhere off.

| # | Place | What it is | N | HC | GH |
|---|---|---|---|---|---|
| P1 | Cerberus (4883) | boss, all hardcore | – | **W** | **W** |
| P2 | Theatre of Blood | raid, all hardcore | – | **W** | **W** |
| P3 | Catacombs of Kourend | dungeon, all hardcore | – | **W** | **W** |
| P4 | Pyramid Plunder | minigame, all hardcore | – | **W** | **W** |
| P5 | Tzhaar Fight Caves | boss, GH-only | – | safe | **W** |
| P6 | The Inferno | boss, GH-only | – | safe | **W** |
| P7 | Chambers of Xeric | raid, GH-only | – | safe | **W** |
| P8 | Pest Control | minigame, GH-only | – | safe | **W** |
| P9a | Nightmare Zone dream (9033, instance floor 1–3) | minigame, GH-only | – | safe | **W** |
| P9b | King Black Dragon lair (9033, the other floor) | boss, all hardcore, shares NMZ's region | – | **W** | **W** |
| P10 | Lunar Dreams | dungeon, teleport-disabled | – | **W** | **W** |
| P11 | Mysterious Figure | boss, teleport-disabled | – | **W** | **W** |
| P12 | Emissary Enforcer, quests NONE | dungeon, TD, removed by The Final Dawn | – | **W** | **W** |
| P12′ | Emissary Enforcer, quests ALL | quest done | – | none | none |
| P13a | Zulrah, NO_ELITE | boss, safe rule | – | **W** | **W** |
| P13b | Zulrah, ELITE_REVIVE_UNUSED | safe rule holds | – | safe | safe |
| P13c | Zulrah, ELITE_REVIVE_USED | safe rule fails | – | **W** | **W** |
| P14a | Brutus region, not instanced | onlyInInstance | – | entrance only | entrance only |
| P14b | Brutus, instanced, in a warning chunk | | – | **W** | **W** |
| P15 | Wintertodt door region (6461) | entrance-only part | – | entrance only | entrance only |
| P16 | Lumbridge | nothing | – | none | none |

"–" means account not enabled: no notification whatever the place. "entrance only" means no notification, though entrance highlights and menu warnings show.

Examples from the request, as rows:

- *HC not carrying crystal is notified in a dangerous region:* HC × MISSING × P1 × defaults → missing, inactive.
- *HCGIM not carrying crystal is notified in a dangerous region:* GROUP_HARDCORE × MISSING × P1 → missing, inactive.
- *HC not carrying crystal is not notified in an HCGIM-only dangerous region:* HC × MISSING × P5 → nothing.

### B. Config deltas: what changes from section A

Each delta is applied alone on top of the defaults. Rows not mentioned keep their section A verdict.

| # | Delta | Changed verdicts |
|---|---|---|
| C0 | defaults | as in A |
| C1 | `allowNonHardcore` | **N becomes enabled and gets the HC column**, so a regular account is *not* warned in the Fight Caves, Inferno, CoX, Pest Control or NMZ (see question 1) |
| C2 | bosses off | P1, P5, P6, P9b, P13a/c, P14b → none. **P11 stays W** (teleport-disabled). P13b stays safe |
| C3 | raids off | P2, P7 → none |
| C4 | dungeons off | P3 → none. **P10 and P12 stay W** (TD) |
| C5 | minigames off | P4, P8, P9a → none |
| C6 | teleport-disabled off (types on) | no change: P10–P12 are still selected by type |
| C7 | every type off, TD on | only P10, P11 and P12 (quests NONE) are W |
| C8 | every type off, TD off | nothing is W anywhere |
| C9 | `groupHardcoreRegionsNeutral` | HC at P5–P9a: safe → none. Still no notification unless combined with C10 |
| C10 | `everywhere` | every "none" for an enabled account becomes **W**: P16, P12′, P14a, P15, and anything a type delta removed. Safe stays safe: HC at P5–P9a and P13b are not warned |
| C9+C10 | both | **HC at P5–P9a becomes W** (none, not safe, so Display Everywhere applies) |
| C11 | `exclude(P)` | P → safe for everyone, beating GH-only, an included region and Display Everywhere |
| C12 | `include(P16)` | P16 → W for enabled accounts. Include also beats a table safe: `include(Zulrah)` with ELITE_REVIVE_UNUSED → W |
| C11+C12 | exclude and include the same region | safe (exclude wins) |
| C13 | `zulrahAlwaysDangerous` | P13b → W |
| C14 | `noCombatRequired` | OUT_OF_COMBAT players are notified at once. With the default, OUT_OF_COMBAT → nothing until `fight()`, then what was held is sent |
| C15 | `withoutNotify(...)` | filters the crystal table as described above |

The account gate comes first: N with defaults is never notified, even with C10 or C12.

### Size of the full cross-product

Account 6 × Crystal 6 × Quests 2 × Diary 3 × Combat 2 × Config ~18 (C0–C15 plus the combined rows) ≈ **7,800 sessions**, each visiting ~21 places, so ~160k place checks. Ways to bring it down, without losing a distinguishable case:

- Diary only changes Zulrah, and Quests only Emissary Enforcer: vary them only on journeys that visit those places, or fold them into one "progress" axis (NONE / ALL+ELITE_UNUSED / ALL+ELITE_USED). That cuts Quests × Diary from 6 to 3.
- Crystal is independent of the region verdict, so cross Crystal fully only with C0 and C15. Elsewhere use MISSING (it shows the most) and ACTIVE (it should show nothing).

That leaves about 6 × (6 + 2×17) × 3 × 2 ≈ **1,440 sessions**, a few seconds of tick simulation each at most. Run it in parallel the way `Runner` already does.

### C. Transitions (`TransitionScenariosTest`)

These sequences are about time, not about a single place. Each uses GH × MISSING unless it says otherwise:

| Scenario | Expected |
|---|---|
| Stay in P1 for 100 ticks | Notified once, on entry only |
| P1 → neutral → P1 | Notified again on re-entry |
| P1 → P2 directly (W to W, no neutral between) | **Not** notified again: still "watching" |
| HC: P1 → P5 (W to safe) → P1 | Notified again on the return to P1 |
| HC: P5 → P6 (safe to safe) | Never notified |
| Walk P16 → P1 over N ticks, crossing a region boundary with a scene reload | Notified on the first tick inside P1, not before |
| Arrive in P1 with MISSING, pick up an active crystal before "inactive" is sent | Today "inactive" is still sent the next tick, because a raised flag is only cleared on leaving. See question 4 |
| Log in inside P1 | Notified |
| Hop worlds inside P1 | Not notified again (same account); combat grace restarts |
| Connection lost inside P1 | Not notified again |
| Account read late after login (varbit 0 → 5 inside P5) | Notified once the account becomes GH |
| HC → GH while inside P5 (developer override) | Notified |
| Complete The Final Dawn while in P12 | Leaves the warning region; nothing more is sent |
| Use the Zulrah revive while at Zulrah (ELITE_REVIVE_UNUSED → USED) | Becomes W; notified |
| Turn bosses off while in P1 | Leaves W; turn back on → notified again |
| Exclude P1's region mid-session | As above |
| OUT_OF_COMBAT in P1, fight after 10 ticks | Held, then sent on the tick combat starts |
| Leave P1 before combat starts | Nothing sent; flags dropped |
| Plugin switched off and on in P1 | Notified again (start-up counts as entering) |
| ACTIVE crystal idles to the time-remaining threshold in P1 | "will teleport you in N" once; input then idle again → sent again |

### Open questions for the oracle

The oracle has to choose a side on these. Today's code does the following:

1. **Non-hardcore with `requireHardcoreAccountType` off** is treated like a standard HC: GH-only areas are safe for it. A regular account loses nothing anywhere, so this is defensible, but it is a choice.
2. **MISSING sends two notifications** on consecutive ticks (missing, then inactive). Intended, or should a missing crystal imply inactive?
3. **Display Everywhere warns in entrance-only places** (P14a outside Brutus's instance, P15 at the Wintertodt door) and in areas removed by a completed quest.
4. **A raised flag survives fixing the problem** before it is sent: picking the crystal up in the combat-wait window still sends "missing" once combat starts.

---

## Part 3: Synthetic area permutations

Part 2 tests real places, which cover only the rule combinations `SupportedAreas` happens to use. Part 3 tests a **generated area table** with one made-up area for every combination of area rules, so a rule combination nobody has written yet is already tested when someone does.

### The seam this needs

The plugin reads the area table through statics today:

| Static | Read by |
|---|---|
| `AreaIndex.match`, `ENCOUNTERS`, `SAFEGUARDS`, `AREA_QUESTS` | `SelectedRegions`, `CrystalLimitPanel`, `SafeguardDefinition`, the plugin's start-up |
| `EntranceIndex.findEntrance`, `owner`, `encounterOf`, the ID sets and alias maps | `EntranceMonitor`, `EntranceWarnings`, `MenuController`, `DebugReport` |
| `SupportedAreas.definitions()` | `EntranceIndex`, `EntranceMonitor`, `DebugReport` |

**Done:** one injectable `@Singleton AreaTable`, built from a `List<AreaDefinition>`, holding as instance fields what `AreaIndex` and `EntranceIndex` hold as statics. Production binds `AreaTable.of(SupportedAreas.definitions())`. The scenario harness binds `AreaTable.of(SyntheticAreas.all())` through `Session`'s Guice module, which already overrides bindings. About ten call sites change from a static call to an injected field. Nothing about the plugin's behaviour changes, and the differential suite confirms that.

The real table isn't loaded in these sessions, so synthetic regions can't collide with real ones. Synthetic regions, chunks, varbits and object/NPC IDs come from a reserved block, and two real `Quest` values stand in for "the area's quest".

**Left out: safeguards.** Each safeguarded boss's settings are config methods generated per boss, so a synthetic table can't add one. Safeguard permutations stay with the existing Leviathan/Doom scenarios.

### Tier 1: rule permutations (one area per combination)

A generator builds one area for every combination of these rules, each in its own region, with its entrance (if any) in a second region:

| Axis | Values | Count |
|---|---|---|
| Type | BOSS, RAID, DUNGEON, MINIGAME | 4 |
| Death rule | all hardcore, GH-only | 2 |
| Teleport-disabled | no, yes | 2 |
| Quest | none, `untilQuestCompleted(Q)` | 2 |
| Safe rule | none, `safe()`, `safeWhileVarbits(V=1)`, `onlyWithSetting(S)`, varbits and setting together (Zulrah's shape) | 5 |
| Instance-only | no, yes | 2 |
| Entrance | none; entrance in the area's own regions; entrance region; entrance region with `onlyEntranceWarns()` | 4 |

That is **1,280 areas**. Name each after its combination, e.g. `RAID·GH·TD·quest·safe=varbit·instance·entrance=onlyWarns`, so a failure names the rules involved.

**States that interact with these rules**, each varied against every area:

| State | Values | Interacts with |
|---|---|---|
| Account class | N (with `allowNonHardcore`), HC, GH (both GROUP_HARDCORE and HARDCORE_MAIN) | death rule; the account gate |
| Quest Q | not done, done | quest |
| Area's own type setting | on, off | type |
| Teleport Disabled setting | on, off | teleport-disabled |
| `excludeSafeForRegularHardcoreRegions` | on, off | GH-only |
| Safe-rule state | holds (V=1 and S on), fails (V=0, S off), plus the two mixed cases for the combined rule | safe rule |
| Instanced | no, yes | instance-only |
| Where the player stands | own part, entrance part, outside both | entrance |
| Display Everywhere | off, on | NONE and ENTRANCE results |

Crystal, combat and the notify toggles don't interact with area rules. Hold them at MISSING, in combat, all on; Part 2 already crosses them.

**Expected result.** The oracle is written from the attribute tuple, never from the `AreaDefinition`, in this order:

```
outside both parts, or quest Q done                          → NONE
safe rule holds                                              → SAFE
GH-only and account not GH                                   → SAFE if excludeSafe on, else NONE
type off and not (teleport-disabled and TD setting on)       → NONE
entrance part and onlyEntranceWarns                          → ENTRANCE
instance-only and not instanced                              → ENTRANCE if it has an entrance, else NONE
otherwise                                                    → DANGEROUS
```

From that result, what each output should be:

| Output | Expected when |
|---|---|
| Notified ("missing", then "inactive") | account enabled, and (DANGEROUS, or Display Everywhere on and result is NONE or ENTRANCE) |
| Entrance highlighted and menu warning, with the entrance spawned and the player beside it | account enabled, and the same chain with **the type setting treated as on** gives DANGEROUS or ENTRANCE |
| Teleport-disabled panel | teleport-disabled, quest not done, inside either part, TD setting on. **Not** gated by account type, death rule, safe rule or type setting (see question 5) |
| Listed in the side panel | type is BOSS or RAID |
| Crystal limit settable | BOSS or RAID, has an entrance, not teleport-disabled |

Size: 1,280 areas × 3 accounts × 2 × 2 × 2 × 2 × ~2.5 × 2 × 3 × 2 ≈ **1.1M checks**. Run them in two layers:

- **1a, exhaustive, in-process:** call `AreaTable.match` and `LocationMonitor.stateAt` directly with each selection and place. No game ticks, microseconds per check, a few seconds in all. Covers the region verdict, the entrance verdict and the TD flag for every combination.
- **1b, end to end, through `Game`:** a session per (account class, settings combination, quest state, safe-rule state), about 3 × 16 × 2 × 2 = 192 sessions. Each walks through every area's own part, entrance part and instanced own part (about 3,800 stops), spawns each entrance, and hovers it. It checks notifications, menu warnings, highlights and the TD panel. Tag it so it can run outside the quick `check`.

### Tier 2: membership permutations (where inside an area counts)

`partAt` lets a place count only when **every** rule holds. Build one plain dangerous boss with all five location rules, so each of the 2⁵ = 32 met/unmet combinations is a separate place:

| Rule | Met | Unmet |
|---|---|---|
| `warnsInChunks(c1)` | in c1 | another chunk of the region |
| `excludeChunks(c2)` | not c2 | in c2 |
| `onPlane(1, r)` | floor 1 in r | floor 0 in r |
| `onInstancePlanes(2)` | scene floor 2 | scene floor 0 |
| `whenVarbit(W, 3)` | W = 3 | W = 0 |

Expected: DANGEROUS only for the all-met place. Add:

- the same five on the **entrance part**: `warnsInChunks`, `onPlane`, `onInstancePlanes` and `whenVarbit` on the entrance (32 more places)
- `onPlane` with no regions, which covers all the area's own regions, and with a region list, which leaves the other regions floor-free
- an instance mapped back to the real map in each of the four rotations, so chunk rules are checked after the plugin translates coordinates
- the varbit changing while the player stands still. The result changes on the next tick, and a notification follows when it becomes DANGEROUS

### Tier 3: overlap permutations (several areas covering one region)

The combined result is the strongest: DANGEROUS > SAFE > ENTRANCE > NONE. For each ordered pair of results (4 × 4 = 16, and both table orders, 32 regions), put two areas on one region, each built to give its result for the test account:

| Result wanted | Built as |
|---|---|
| DANGEROUS | plain boss |
| SAFE | `safe()` |
| ENTRANCE | instance-only with an entrance, not instanced |
| NONE | its quest completed |

Expected: the stronger of the two, whatever the table order. Then add:

- **Split by floor:** DANGEROUS on floor 0 and SAFE on instance floors 1–3, as King Black Dragon and Nightmare Zone are. Each floor gets its own result
- **Three areas:** SAFE + ENTRANCE + NONE gives SAFE; adding DANGEROUS gives DANGEROUS
- **TD flag across overlaps:** a teleport-disabled area that is SAFE or NONE for the account (but not quest-removed) still shows the panel, even when another area is DANGEROUS
- **Entrance verdict across overlaps:** a type-off DANGEROUS area plus a SAFE area. The region doesn't warn, and the entrance verdict is still DANGEROUS, so entrances warn

### Tier 4: the player's own region settings over each result

For a region whose table result is each of NONE, ENTRANCE, SAFE and DANGEROUS, combined with exclude (no, yes) × include (no, yes) × Display Everywhere (off, on), that's 4 × 2 × 2 × 2 = 32 cases:

```
excluded                         → safe, and entrances don't warn either
included (not excluded)          → W
DANGEROUS                        → W
SAFE                             → safe
NONE / ENTRANCE                  → W with Display Everywhere, else none
```

### Generator sketch

```java
record AreaSpec(AreaType type, AreaDeathType death, boolean teleportDisabled, boolean quest,
                SafeKind safe, boolean onlyInInstance, EntranceShape entrance) { ... }

static List<AreaDefinition> all()        // every AreaSpec, each given the next free synthetic region(s)
static AreaDefinition build(AreaSpec s, Regions r)
    // AreaBuilder.<type>(s.name()).regions(r.own()) + each rule the spec turns on,
    // then .build(s.name(), entrance(s, r), null)
static Expected oracle(AreaSpec s, PlayerState p, ConfigState c, Stand where)
```

`SyntheticAreasTest` checks the generator itself: the right number of areas, all names unique, no two specs sharing a region except in Tier 3, and that each built `AreaDefinition` reports the rules its spec asked for (`getDeathType`, `isTeleportDisabled`, `isOnlyInInstance`, `getUntilQuest`, `getSafeRule`, `getEntrance`).

### More questions the oracle has to answer

5. **Teleport-disabled panel ignores the account.** It shows for a non-hardcore account with "hardcore only" on, and for HC in a GH-only teleport-disabled area that is safe for HC. The crystal really doesn't work there, so this may be right. *Decided (5 December 2026): a non-hardcore account with "hardcore only" on no longer sees it, like every other display. It still shows in an excluded region.*
6. **A safe rule beats the GH-only rule:** a safe GH-only area is SAFE even for GH. Correct by intent, but the oracle has to encode the order.
7. **Instance-only with no entrance** gives NONE outside an instance, so it warns nowhere until instanced, even at its own doors. The real table never combines these (`AreaTableTest` requires an entrance), so the synthetic table is the only place it gets tested.

---

## Part 4: As built: a full cross-product per step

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

**Audit against master** (`./gradlew scenarioBaselineAudit`, writes `build/reports/scenarios/baseline-audit.md`): `BaselineAuditTest` plays the real-place scenarios through master and this build with the same steps, and compares both with `Rules`. Master predates `Rules`, so it checks the expectations independently. In the audit of 4 December 2026 this build matched `Rules` in all 158,000 arrivals. Every difference from master was a change made on purpose:
- the inactivity estimate and stored crystal (e3569f6)
- the threshold read in the notification's own format, with MM:SS meaning seconds (72da1b9)
- Zulrah's diary decided live (72da1b9)
- teleport-disabled areas being dungeons
- quests removing their area
- King Black Dragon and Nightmare Zone

One more difference was never recorded as a change: the include list now beats the table's safe rules. On master an included Fight Caves, Zulrah or Wintertodt door stayed safe for a regular hardcore; here it warns, as architecture.md describes. This is kept on purpose: a region the player adds to the include list is one they asked to be warned in, so it warns whatever the table says, just as an excluded region never warns. The combat grace period is not audited, because master timed combat on the wall clock.

Each of the new tests above was also checked against one or two deliberate bugs, each caught.

Not covered here: ring of life (only the debug report reads it); cutscenes and camera zoom, which `ActivityMonitor`'s unit tests cover; place resolution (chunks, floors, scene floors, area varbits), which `PlaceConditionsTest` and `AreaBuilderTest` cover; the teleport NPC; the side panel; the display texts and formats (`CrystalStatusText`); colours, sizes and placement; the safeguard's "Confirm fix" menu, which the differential suite covers.
