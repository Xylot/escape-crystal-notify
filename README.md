# Escape Crystal Notify
Provides an all-in-one suite for managing your Escape Crystal in Old School Runescape. 

Useful for HCIM/HCGIM and Hardcore Main. Hardcore Main is detected by world type and uses the same hardcore settings and dangerous-death locations as HCGIM.

# Features
- Scalable on-screen reminder widget
- Info Box Display
- Inventory & equipment tab highlighting and info
- Floating 3D crystal above, left of or right of your character, in your active/inactive colors, filled to show the remaining inactivity time, your hitpoints or your prayer
- Independent player outline and glowing ground circle, each with its own active/inactive colors, width, and location settings; the circle also supports a crystal image
- Optional client-only NPC saying "-75k" during the player's escape crystal teleport animation
- Boss entrance highlight and overlay reminder
- Deprioritized left-click entry on boss entrances when an Escape Crystal is not active (Wilderness bosses are always left-click entry)
- Crystal limits: a side panel to set the highest crystal setting you want for each boss, raid, dungeon and minigame
  - Entrances are highlighted in a separate color when your crystal is set higher than that encounter's limit
  - Optional "Set crystal limit" option in supported entrances' right-click menus
- All display types support countdown to teleport and/or current setting, in seconds, minutes and seconds (M:SS) or game ticks
- Configurable location based filtering to only notify you in locations that are a dangerous death for your account type
- Optional warning in areas where the escape crystal cannot teleport you out
- Configurable notifications to remind you when:
  - You are missing an escape crystal
  - Carrying an inactive escape crystal
  - Close to triggering the inactivity teleport
  - Do not have your escape crystal set to left-click teleport
  - Optionally only while in combat, or for a few seconds after
- Minimal inventory highlighting for non-HC accounts
- Optional safeguards for Leviathan's fixed logout bug (disabled by default)
  - Option to disable left-click logouts while inside of Leviathan's arena
  - Warning message when approaching a 6-hour logout while at Leviathan's entry boat
- Optional safeguards for Doom's fixed logout bug (disabled by default)
  - Option to disable left-click logouts while inside of Doom's arena
  - Warning message when approaching a 6-hour logout while at Doom's entry boat
  - Logout is re-enabled between levels

# In Game View - Inventory Highlighting
Active, teleport queued and inactive, with the item fill, background fill and text only overlay types:

![Inventory Item Fill - Active](./resources/images/inventory-item-fill-active.png) ![Inventory Item Fill - Teleport Queued](./resources/images/inventory-item-fill-tele.png) ![Inventory Item Fill - Inactive](./resources/images/inventory-item-fill-inactive.png)

![Inventory Background Fill - Active](./resources/images/inventory-background-fill-active.png) ![Inventory Background Fill - Teleport Queued](./resources/images/inventory-background-fill-tele.png) ![Inventory Background Fill - Inactive](./resources/images/inventory-background-fill-inactive.png)

![Inventory Text Only - Active](./resources/images/inventory-disabled-active.png) ![Inventory Text Only - Teleport Queued](./resources/images/inventory-disabled-tele.png) ![Inventory Text Only - Inactive](./resources/images/inventory-disabled-inactive.png)

Time shown in minutes and seconds and in game ticks, and with the time display off:

![Inventory Time in M:SS](./resources/images/inventory-time-seconds-mmss.png) ![Inventory Time in Ticks](./resources/images/inventory-time-game-ticks.png) ![Inventory Without Time](./resources/images/inventory-format-disabled.png)

# In Game View - Equipment Tab Highlighting
![Equipment Item Fill - Active](./resources/images/equipment-item-fill-active.png) ![Equipment Item Fill - Teleport Queued](./resources/images/equipment-item-fill-tele.png) ![Equipment Item Fill - Inactive](./resources/images/equipment-item-fill-inactive.png)

![Equipment Background Fill - Active](./resources/images/equipment-background-fill-active.png) ![Equipment Background Fill - Teleport Queued](./resources/images/equipment-background-fill-tele.png) ![Equipment Background Fill - Inactive](./resources/images/equipment-background-fill-inactive.png)

# In Game View - Entrance Highlighting and Enter Option Deprioritization
![Entrance Overlay Reminder Enabled Example 1](./resources/images/entrance-overlay-deprioritized-1.png)

![Entrance Overlay Reminder Enabled Example 2](./resources/images/entrance-overlay-deprioritized-2.png)

![Entrance Overlay Reminder Enabled Wilderness](./resources/images/entrance-overlay-prioritized.png)

# In Game View - On-Screen Widget
Active, not set to left-click teleport, teleport queued and inactive:

![Widget Active](./resources/images/widget-active.png) ![Widget Active - No Left Click](./resources/images/widget-no-left-click.png) ![Widget Teleport Queued](./resources/images/widget-tele.png) ![Widget Inactive](./resources/images/widget-inactive.png) ![Widget Without Time](./resources/images/widget-format-disabled.png)

# In Game View - Info Box
Active, teleport queued, inactive and missing:

![Info Box Active](./resources/images/info-box-active.png) ![Info Box Teleport Queued](./resources/images/info-box-tele.png) ![Info Box Inactive](./resources/images/info-box-inactive.png) ![Info Box Missing](./resources/images/info-box-missing.png)

# In Game View - 3D Crystal
Above head, left of head and right of head, active and inactive:

![3D Crystal Above Head - Active](./resources/images/crystal-3d-above-head-active.png) ![3D Crystal Above Head - Inactive](./resources/images/crystal-3d-above-head-inactive.png)

![3D Crystal Left of Head - Active](./resources/images/crystal-3d-left-of-head-active.png) ![3D Crystal Left of Head - Inactive](./resources/images/crystal-3d-left-of-head-inactive.png)

![3D Crystal Right of Head - Active](./resources/images/crystal-3d-right-of-head-active.png) ![3D Crystal Right of Head - Inactive](./resources/images/crystal-3d-right-of-head-inactive.png)

Filled to show half of the inactivity time remaining, and as a solid color:

![3D Crystal Inactivity Time Fill](./resources/images/crystal-3d-fill-inactivity-time.png) ![3D Crystal Solid Color](./resources/images/crystal-3d-fill-disabled.png)

# In Game View - Player Outline and Ground Circle
![Player Outline - Active](./resources/images/player-outline-active.png) ![Player Outline - Inactive](./resources/images/player-outline-inactive.png)

Circle and crystal, circle only and crystal only:

![Player Circle and Crystal - Active](./resources/images/player-circle-circle-and-crystal-active.png) ![Player Circle and Crystal - Inactive](./resources/images/player-circle-circle-and-crystal-inactive.png)

![Player Circle Only - Active](./resources/images/player-circle-circle-only-active.png) ![Player Circle Only - Inactive](./resources/images/player-circle-circle-only-inactive.png)

![Player Crystal Only - Active](./resources/images/player-circle-crystal-only-active.png) ![Player Crystal Only - Inactive](./resources/images/player-circle-crystal-only-inactive.png)

The active outline and circle colors are transparent by default, so only an inactive crystal is highlighted; the active pictures use a visible green.

# In Game View - Logout Safeguard Panels
![Leviathan Safeguard Disabled](./resources/images/bug-panel-leviathan-safeguard-disabled.png) ![Leviathan Safeguard Enabled](./resources/images/bug-panel-leviathan-safeguard-enabled.png)

![Doom Safeguard Disabled](./resources/images/bug-panel-doom-safeguard-disabled.png) ![Doom Safeguard Enabled](./resources/images/bug-panel-doom-safeguard-enabled.png)

# In Game View - Minimal Non-HC Inventory Highlight
![Non-HC Highlight - Active](./resources/images/inventory-non-hardcore-active.png) ![Non-HC Highlight - Inactive](./resources/images/inventory-non-hardcore-inactive.png)

# Crystal Limits Side Panel
The highest crystal setting you want for each encounter, in seconds. Search for an encounter, see which supported entrances are nearby, or reset a limit to its default.

<details>
<summary>Crystal limits panel</summary>

![Crystal Limits Panel](./resources/images/settings/panel-crystal-limits.png)

</details>

# Configuration
![Settings Panel Sections](./resources/images/settings/settings-collapsed.png)

Each section, opened:

<details><summary>Location Filter</summary>

![Location Filter Settings](./resources/images/settings/settings-location-filter.png)
</details>
<details><summary>Entrance Overlay</summary>

![Entrance Overlay Settings](./resources/images/settings/settings-entrance-overlay.png)
</details>
<details><summary>On-Screen Widget</summary>

![On-Screen Widget Settings](./resources/images/settings/settings-on-screen-widget.png)
</details>
<details><summary>Info Box</summary>

![Info Box Settings](./resources/images/settings/settings-info-box.png)
</details>
<details><summary>Inventory Highlight</summary>

![Inventory Highlight Settings](./resources/images/settings/settings-inventory-highlight.png)
</details>
<details><summary>3D Crystal</summary>

![3D Crystal Settings](./resources/images/settings/settings-3d-crystal.png)
</details>
<details><summary>3D Crystal: Appearance</summary>

![3D Crystal Appearance Settings](./resources/images/settings/settings-3d-crystal-appearance.png)
</details>
<details><summary>3D Crystal: Above Head</summary>

![3D Crystal Above Head Settings](./resources/images/settings/settings-3d-crystal-above-head.png)
</details>
<details><summary>3D Crystal: Left of Head</summary>

![3D Crystal Left of Head Settings](./resources/images/settings/settings-3d-crystal-left-of-head.png)
</details>
<details><summary>3D Crystal: Right of Head</summary>

![3D Crystal Right of Head Settings](./resources/images/settings/settings-3d-crystal-right-of-head.png)
</details>
<details><summary>Player Outline</summary>

![Player Outline Settings](./resources/images/settings/settings-player-outline.png)
</details>
<details><summary>Player Circle</summary>

![Player Circle Settings](./resources/images/settings/settings-player-circle.png)
</details>
<details><summary>Teleport NPC</summary>

![Teleport NPC Settings](./resources/images/settings/settings-teleport-npc.png)
</details>
<details><summary>Notification Settings</summary>

![Notification Settings](./resources/images/settings/settings-notifications.png)
</details>
<details><summary>Leviathan Safeguards</summary>

![Leviathan Safeguard Settings](./resources/images/settings/settings-leviathan-safeguards.png)
</details>
<details><summary>Doom Safeguards</summary>

![Doom Safeguard Settings](./resources/images/settings/settings-doom-safeguards.png)
</details>
<details><summary>Non-HC Inventory Highlight</summary>

![Non-HC Inventory Highlight Settings](./resources/images/settings/settings-non-hc-inventory-highlight.png)
</details>
<details><summary>Debug</summary>

![Debug Settings](./resources/images/settings/settings-debug.png)
</details>
