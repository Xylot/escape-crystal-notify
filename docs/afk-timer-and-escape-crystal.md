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
| Holding an arrow key | Can keep producing camera reports. Whether the server counts every report or only a change in angle is unverified. |
| Character still walking or running | Delays activation until the character stops. Continued movement from an earlier command has no verified timer-reset effect of its own. |
| Taking a hit, including a zero | Can trigger auto-teleport once the inactivity delay and other activation conditions are met. |
| Focus gain or loss by itself, scrolling without zooming, or holding a key that does not move the camera | Timer-reset behavior is unverified. |

## What RuneLite can observe

- `Client.getKeyboardIdleTicks()` returns the number of client ticks since the last key press.
- `Client.getMouseIdleTicks()` returns the number of client ticks since the last mouse movement.
