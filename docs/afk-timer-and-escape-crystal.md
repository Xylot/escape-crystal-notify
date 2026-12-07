# AFK logout and the Escape Crystal

The working assumption is that AFK logout and Escape Crystal inactivity draw on the same underlying player activity, including keyboard and mouse input. The Windows client shows how the logout timer uses that input and what activity the client reports to the server. The crystal's exact reset rules are still unverified.

## The official client's AFK logout timer

In Windows client build `235-4`, the client stores one timestamp for the last activity it counted. It reads the configured AFK timeout in minutes and uses a Windows performance-counter clock converted to milliseconds. The getter returns `remainingMs`.

```text
timeoutMs = configuredTimeoutMinutes × 60,000
elapsedIdleMs = currentTimeMs − lastActivityMs
remainingMs = max(0, timeoutMs − elapsedIdleMs)
```

The client initializes the timestamp to zero. The getter returns the full timeout if the stored timestamp is negative.

### What resets the timer

| Event | Effect on the AFK timer |
| --- | --- |
| Session setup | Records a fresh timestamp. |
| Mouse button press | Updates the timestamp. This includes clicking back into the client. |
| Cursor coordinates change | Updates the timestamp. |
| Buffered mouse movement | Advances the timestamp if the movement sample is newer. |
| New key press | Updates the timestamp when the client processes the key-down queue. |
| Key stays held | Adds no new key-down entries through this path. |
| Windows focus gain | No direct reset in the focus handler. |
| Windows focus loss | No direct reset in the focus handler. It releases tracked held keys, which can stop camera updates from a held arrow key. |
| CS2 opcode `3329` | Explicitly resets the timestamp to the current time. |

Jagex confirms mouse movement counts as activity. [Jagex AFK timer notes](https://secure.runescape.com/m=news/poll-84-afk-timers--more?oldschool=1)

The older Java client reports focus gain and loss to the server. An equivalent packet was not verified in the Windows build. [Java focus reporting](https://github.com/open-osrs/runelite/blob/master/runescape-client/src/main/java/Client.java#L3453-L3464)

### Warning and expiry

- **Warning.** CS2 opcode `3328` (`idletimer_get`) puts the remaining milliseconds on the script's integer stack. Script `5327` checks the value every 50 client cycles while its timer listener is enabled. It sends a local notification once below 30 seconds and rearms when the value returns to 30 seconds or more. [Logout notifier script](https://github.com/runelite/cs2-scripts/blob/a0cda81c8673a8a7a894241f94497fbed00d2eab/scripts/%5Bclientscript%2Clogout_timer_notifier%5D.cs2) · [Local notification procedure](https://github.com/runelite/cs2-scripts/blob/a0cda81c8673a8a7a894241f94497fbed00d2eab/scripts/%5Bproc%2Clocal_notification%5D.cs2)
- **Expiry.** The logged-in loop calls the same native getter. At zero it queues an idle packet with an empty payload and sets a separate logout-state counter to 250 client updates. Manual logout paths also use that counter. The packet contains no countdown value, and the static trace leaves the server's disconnect timing unverified.

### What the client sends

These packet IDs and payload lengths come from the Windows `235-4` binary. Packet IDs can change between revisions.

| ID | What it carries |
| --- | --- |
| `0x01` | Keyboard events and timing deltas. Variable length. |
| `0x12`, `0x48` | Pointer click reports with coordinates, timing, and input flags. 6 and 7 bytes. |
| `0x21` | Pending scroll delta. 2 bytes. |
| `0x2C` | AFK countdown expired. 0 bytes. |
| `0x31` | Camera pitch and yaw. 4 bytes. A held arrow key can keep triggering these reports, subject to a 20-client-update cooldown. |
| `0x37` | Connection keepalive. 0 bytes. It uses its own network counter. |
| `0x46`, `0x53` | Buffered pointer coordinates and sample timing. Variable length. The `0x46` path can advance the AFK timestamp. The `0x53` path keeps a separate sample timestamp. |

## How the same activity may inform the Escape Crystal

The client can read the configured crystal delay from `TELEPORT_CRYSTAL_AFK_DELAY` (varbit `14849`). The crystal scripts inspected here check whether the player has an active crystal and show its active state in the interface. They expose no elapsed inactivity value. Jagex also documents an AFK-dependent crystal teleport during the Wardens' red-skull mechanic. [Jagex Escape Crystal update](https://secure.runescape.com/m=news/more-sailing-and-interface-changes?oldschool=1)

An arrow key press shows how the same input reaches both paths. The initial press updates the local activity timestamp. Holding the key continues to produce camera reports for the server while the local logout countdown can keep decreasing. The shared input can therefore be processed on different schedules.

### What counts as activity for the crystal

Jagex lists typing, clicking, and tapping as activity. The OSRS Wiki records the later addition of mouse movement and camera pans and zooms. It also documents how character movement and damage affect activation. The exact server timer rules are still unverified. [Jagex's Escape Crystal notes](https://secure.runescape.com/m=news/more-poll-79-changes?oldschool=1) · [OSRS Wiki gameplay notes](https://oldschool.runescape.wiki/w/Escape_crystal)

| Activity or condition | Effect on the Escape Crystal |
| --- | --- |
| Typing | Counts as activity. |
| Clicking or tapping in the game, including to walk or run | Counts as activity when the input is made. |
| Moving the mouse over the game | Counts as activity. |
| Panning or zooming the camera | Counts as activity. This includes scrolling when it changes the camera zoom. |
| Holding any key | Counts as activity for as long as the key is held. Verified in game. |
| Character still walking or running | Delays activation until the character stops. Continued movement from an earlier command has no verified timer-reset effect of its own. |
| Taking a hit, including a zero | Can trigger auto-teleport once the inactivity delay and other activation conditions are met. |
| Focus gain or loss by itself, or scrolling without zooming | Timer-reset behavior is unverified. |

## What RuneLite can observe

- `Client.getKeyboardIdleTicks()` returns the number of client ticks since the last key press.
- `Client.getMouseIdleTicks()` returns the number of client ticks since the last mouse movement.
- `Client.getGameCycle()` counts client cycles, the same unit as both idle counters. One game tick is 30 client cycles: `Constants.GAME_TICK_LENGTH` (600 ms) divided by `Constants.CLIENT_TICK_LENGTH` (20 ms).
- A RuneLite `KeyListener` receives key presses and releases before the game handles them, including presses the game later discards, unless an earlier listener consumes them.
- `VarClientID.CAMERA_ZOOM_SMALL` and `CAMERA_ZOOM_BIG` hold the camera zoom for fixed and resizable mode.

## How the plugin estimates the crystal's timer

The plugin samples once per game tick and counts the ticks since the last activity. The countdown is the configured delay minus that count, never below zero.

A tick resets the count to zero when any of these hold:

- **New input since the previous sample.** The smaller idle counter is lower than the client cycles that passed since the previous sample. Comparing against the previous idle value instead would miss input that lands early in a tick.
- **A key is held.** The plugin keeps a synchronized set of held keys from RuneLite's key listener events: a press adds the key and a release removes it. Left and right copies of a modifier are tracked separately. The set is cleared on focus loss, when leaving the game, and on shutdown. `KeyManager` only delivers keys aimed at the game canvas, so typing into the sidebar or other RuneLite panels is not counted.
- **The camera zoom changed.** Scrolling to zoom may not move the mouse, so the idle counters can miss it. Zoom changes are ignored while `CUTSCENE_STATUS` (varbit `542`) is 1 and on the tick it changes, because the game sets and restores the camera itself around a cutscene.

Camera rotation is not tracked separately. Every player-driven rotation already comes with mouse movement or a held key. A rotation without either comes from the game, such as a cutscene, and should not reset the count.

The first sample after the plugin starts, or after logging in or hopping, has no history. The plugin then seeds the count from the current idle time, rounded down to whole ticks. A held key seeds it at zero. Region loading keeps the running count, because the player stays in the game.

Known limits:

- With Num Lock on, the game discards presses of the numpad digit and decimal keys. In the deobfuscated Java client (revision 206), those keys translate to game codes with a 128 flag, and the key-press handler drops any press with that flag, so it never reaches the game's held-key table or resets its keyboard idle counter. The key still types its character into text input such as the chatbox. The plugin sees the press before the game discards it, so holding numpad 5 keeps the countdown at full. Whether the server counts it toward the crystal's timer is unverified. [Discarded numpad press](https://github.com/open-osrs/runelite/blob/915fb55c0a2a1c000dc04a431e68f3bbb29a40cf/runescape-client/src/main/java/KeyHandler.java#L111) · [Key-typed handler](https://github.com/open-osrs/runelite/blob/915fb55c0a2a1c000dc04a431e68f3bbb29a40cf/runescape-client/src/main/java/KeyHandler.java#L175-L189)
- RuneLite's `KeyManager` stops delivering an event once a listener consumes it. A press consumed by an earlier listener is not counted. If a release is consumed first, the key stays held until focus loss or leaving the game. RuneLite most likely does not pass a consumed event on to the game either, in which case the game also still treats the key as held. This is not confirmed in public source.
- The game resets the keyboard idle counter only on a new key press, not while a key stays held, and clears the held-key table on focus loss. [Key queue processing](https://github.com/open-osrs/runelite/blob/915fb55c0a2a1c000dc04a431e68f3bbb29a40cf/runescape-client/src/main/java/Client.java#L1856-L1882)
- A zoom change made by the game outside a cutscene also resets the count.

## Possession while items are stored

While `HOLDING_INVENTORY_LOCATION` (varbit `14283`) is non-zero, the game holds the player's items and the inventory and equipment no longer show them. The plugin then reads `HOLDING_INVENTORY_CONTAINS_TELEPORT_CRYSTAL` (varbit `15262`) to tell whether a crystal is among the stored items. A drop in the crystal count while items are stored is not treated as the crystal being used.

Until the inventory or equipment container has loaded, such as just after login, the plugin keeps the last known possession. Leaving the game resets it to carrying a crystal, so a fresh login does not raise a missing-crystal alert before the containers arrive.
