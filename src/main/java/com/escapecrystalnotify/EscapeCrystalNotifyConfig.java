package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.crystal.teleport.TeleportNpcType;
import com.escapecrystalnotify.safeguard.SafeguardDefaults;
import java.awt.Color;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import static com.escapecrystalnotify.crystal.overlays.model.CrystalDefaults.*;


@ConfigGroup(EscapeCrystalNotifyConfig.GROUP)
public interface EscapeCrystalNotifyConfig extends Config
{
	String GROUP = "escapecrystalnotify";

	@RequiredArgsConstructor
	enum InactivityTimeFormat {
		SECONDS ("Seconds"),
		SECONDS_MMSS ("Seconds (M:SS)"),
		GAME_TICKS ("Ticks");

		private final String formatName;

		public String toString() {
			return this.formatName;
		}
	}

	@RequiredArgsConstructor
	enum OverlayDisplayType {
		REMAINING_TIME ("Remaining Time"),
		CURRENT_SETTING ("Current Setting"),
		DISABLED ("Disabled");

		private final String formatName;

		public String toString() {
			return this.formatName;
		}
	}

	@RequiredArgsConstructor
	enum ModelOverlayType {
		ITEM_FILL ("Item Fill"),
		BACKGROUND_FILL ("Background Fill"),
		DISABLED ("Disabled");

		private final String formatName;

		public String toString() {
			return this.formatName;
		}
	}

	@RequiredArgsConstructor
	enum WidgetPriority {
		LOW("Low", Overlay.PRIORITY_LOW),
		NORMAL("Normal", Overlay.PRIORITY_MED),
		HIGH("High", Overlay.PRIORITY_HIGH),
		HIGHEST("Highest", Overlay.PRIORITY_HIGHEST);

		private final String displayName;
		@Getter
		private final float priority;

		@Override
		public String toString() {
			return displayName;
		}
	}

	@RequiredArgsConstructor
	enum WidgetLayer {
		ABOVE_SCENE("Above Scene", OverlayLayer.ABOVE_SCENE),
		UNDER_WIDGETS("Under Widgets", OverlayLayer.UNDER_WIDGETS),
		ABOVE_WIDGETS("Above Widgets", OverlayLayer.ABOVE_WIDGETS),
		ALWAYS_ON_TOP("Always on Top", OverlayLayer.ALWAYS_ON_TOP);

		private final String displayName;
		@Getter
		private final OverlayLayer layer;

		@Override
		public String toString() {
			return displayName;
		}
	}

	@ConfigItem(
		keyName = "requireHardcoreAccountType",
		name = "Only Display for Hardcore Modes",
		description = "Only display when logged in as a HCIM, HCGIM, or on a Hardcore Main world",
		position = 1
	)
	default boolean requireHardcoreAccountType() { return true; }

	@ConfigItem(
		keyName = "showSidePanel",
		name = "Show Side Panel",
		description = "Show the sidebar icon and panel for configuring escape crystal limits",
		position = 2
	)
	default boolean showSidePanel() { return true; }

	@ConfigSection(
			name = "Location Filter",
			description = "Filter locations where reminders are shown",
			closedByDefault = true,
			position = 3
	)
	String displayRegionFilter = "displayRegionFilter";

	@ConfigItem(
			keyName = "displayBosses",
			name = "Enable for Unsafe Bosses",
			description = "Enable overlays for unsafe bosses",
			section = "displayRegionFilter",
			position = 1
	)
	default boolean displayBosses() { return true; }

	@ConfigItem(
			keyName = "displayRaids",
			name = "Enable in Unsafe Raids",
			description = "Enable overlays in unsafe raids",
			section = "displayRegionFilter",
			position = 2
	)
	default boolean displayRaids() { return true; }

	@ConfigItem(
			keyName = "displayDungeons",
			name = "Enable in Unsafe Dungeons",
			description = "Enable overlays in unsafe dungeons",
			section = "displayRegionFilter",
			position = 3
	)
	default boolean displayDungeons() { return true; }

	@ConfigItem(
			keyName = "displayMinigames",
			name = "Enable in Unsafe Minigames",
			description = "Enable overlays in unsafe minigames",
			section = "displayRegionFilter",
			position = 4
	)
	default boolean displayMinigames() { return true; }

	@ConfigItem(
			keyName = "displayAreas",
			name = "Enable in Unsafe Areas",
			description = "Enable overlays in unsafe areas that are not a boss, raid, dungeon, or minigame",
			section = "displayRegionFilter",
			position = 5
	)
	default boolean displayAreas() { return true; }

	@ConfigItem(
			keyName = "displayTeleportDisabled",
			name = "Enable in Teleport Disabled Areas",
			description = "Enable the reminder overlay in areas where your escape crystal cannot teleport you out",
			section = "displayRegionFilter",
			position = 6
	)
	default boolean displayTeleportDisabled() { return true; }

	@ConfigItem(
			keyName = "displayEverywhere",
			name = "Enable Everywhere",
			description = "Enable overlays in all non-safe locations",
			section = "displayRegionFilter",
			position = 7
	)
	default boolean displayEverywhere() { return false; }

	@ConfigItem(
			keyName = "excludeZulrahWithEliteDiary",
			name = "Exclude Zulrah With Elite Diary",
			description = "Don't display at Zulrah when you have completed the Western Elite Diary. Note: this exclusion is removed if you die and trigger the revival.",
			section = "displayRegionFilter",
			position = 8
	)
	default boolean excludeZulrahWithEliteDiary() { return true; }

	@ConfigItem(
			keyName = "excludeSafeForRegularHardcoreRegions",
			name = "Exclude Safe Regular HC Regions",
			description = "Don't display in regions that are explicitly safe for regular hardcores (CoX, Inferno, etc.). Displays remain enabled on HCGIM and Hardcore Main.",
			section = "displayRegionFilter",
			position = 9
	)
	default boolean excludeSafeForRegularHardcoreRegions() { return true; }

	@ConfigItem(
			keyName = "excludeRegionIds",
			name = "Exclude Region IDs",
			description = "Region IDs to exclude, separated by commas or whitespace",
			section = "displayRegionFilter",
			position = 10
	)
	default String excludeRegionIds() { return ""; }

	@ConfigItem(
			keyName = "includeRegionIds",
			name = "Include Region IDs",
			description = "Region IDs to include, separated by commas or whitespace",
			section = "displayRegionFilter",
			position = 11
	)
	default String includeRegionIds() { return ""; }

	@ConfigSection(
			name = "Entrance Overlay",
			description = "Reminder overlay on boss and dungeon entrances with optional enter-option deprioritization",
			closedByDefault = true,
			position = 4
	)
	String entranceOverlaySettings = "entranceOverlaySettings";

	@ConfigItem(
			keyName = "deprioritizeEntranceEnterOption",
			name = "Deprioritize Entrance Enter Option",
			description = "Deprioritize the enter menu option when your escape crystal is missing, inactive, or above the limit set in the sidebar panel",
			section = "entranceOverlaySettings",
			position = 1
	)
	default boolean deprioritizeEntranceEnterOption() { return true; }

	@ConfigItem(
			keyName = "displayEntranceOverlay",
			name = "Display Entrance Overlay",
			description = "Display entrance reminders when your escape crystal is missing, inactive, or above the limit set in the sidebar panel",
			section = "entranceOverlaySettings",
			position = 2
	)
	default boolean displayEntranceOverlay() { return true; }

	@Alpha
	@ConfigItem(
			keyName = "entranceOverlayFillColor",
			name = "Entrance Overlay Fill Color",
			description = "Fill color of the entrance reminder overlay for deprioritized entrances",
			section = "entranceOverlaySettings",
			position = 3
	)
	default Color entranceOverlayFillColor() { return new Color(205,50,50,75); }

	@Alpha
	@ConfigItem(
			keyName = "prioritizedEntranceOverlayFillColor",
			name = "Prioritized Entrance Overlay Fill Color",
			description = "Fill color of the entrance reminder overlay for prioritized entrances",
			section = "entranceOverlaySettings",
			position = 4
	)
	default Color prioritizedEntranceOverlayFillColor() { return new Color(255,140,0,75); }

	@ConfigItem(
			keyName = "entranceOverlayImageScale",
			name = "Image Scale",
			description = "Scale of the inactive escape crystal image",
			section = "entranceOverlaySettings",
			position = 5
	)
	default double entranceOverlayImageScale()
	{
		return 1.0;
	}

	@ConfigItem(
			keyName = "deprioritizedMenuText",
			name = "Deprioritized Menu Text",
			description = "Text displayed in the deprioritized menu option for entrances",
			section = "entranceOverlaySettings",
			position = 6
	)
	default String deprioritizedMenuText() { return "Where's Your Crystal?"; }

	@Alpha
	@ConfigItem(
			keyName = "deprioritizedMenuTextColor",
			name = "Deprioritized Menu Text Color",
			description = "Color of the deprioritized menu option text",
			section = "entranceOverlaySettings",
			position = 7
	)
	default Color deprioritizedMenuTextColor() { return new Color(255,106,213,255); }

	@Alpha
	@ConfigItem(
			keyName = "escapeCrystalDisabledTextColor",
			name = "Escape Crystal Disabled Text Color",
			description = "Color of the warning text on entrances where escape crystals cannot teleport you out",
			section = "entranceOverlaySettings",
			position = 8
	)
	default Color escapeCrystalDisabledTextColor() { return new Color(255,0,0,255); }

	@Alpha
	@ConfigItem(
			keyName = "highSettingOverlayFillColor",
			name = "High Setting Overlay Fill Color",
			description = "Entrance fill color when your escape crystal setting exceeds the encounter's limit",
			section = "entranceOverlaySettings",
			position = 9
	)
	default Color highSettingOverlayFillColor() { return new Color(255,140,0,75); }

	@Alpha
	@ConfigItem(
			keyName = "highSettingOverlayTextColor",
			name = "High Setting Overlay Text Color",
			description = "Color of the high-setting warning and current/limit values above an entrance",
			section = "entranceOverlaySettings",
			position = 10
	)
	default Color highSettingOverlayTextColor() { return new Color(255,140,0); }

	@ConfigItem(
			keyName = "highSettingMenuTextColor",
			name = "High Setting Menu Text Color",
			description = "Color of the entrance menu reminder when your escape crystal setting exceeds the encounter's limit",
			section = "entranceOverlaySettings",
			position = 11
	)
	default Color highSettingMenuTextColor() { return new Color(255,140,0); }

	@ConfigItem(
			keyName = "showSetCrystalMaximumOption",
			name = "Show Set Crystal Limit Option",
			description = "Add 'Set crystal limit' to supported entrances' right-click menus to edit their crystal limit",
			section = "entranceOverlaySettings",
			position = 12
	)
	default boolean showSetCrystalMaximumOption() { return true; }

	@ConfigSection(
		name = "On-Screen Widget",
		description = "Settings for the movable and resizable on-screen widget",
		closedByDefault = true,
		position = 5
	)
	String onScreenWidgetSettings = "onScreenWidgetSettings";

	@ConfigItem(
		keyName = "enableOnScreenWidget",
		name = "Enable On-Screen Widget",
		description = "Display the movable and resizable on-screen widget",
		section = "onScreenWidgetSettings",
		position = 1
	)
	default boolean enableOnScreenWidget() { return true; }

	@ConfigItem(
		keyName = "alwaysDisplayOnScreenWidget",
		name = "Display Everywhere",
		description = "Display the on-screen widget in all non-safe locations, ignoring Location Filter",
		section = "onScreenWidgetSettings",
		position = 2
	)
	default boolean alwaysDisplayOnScreenWidget() { return false; }

	@ConfigItem(
		keyName = "onlyDisplayInactiveOnScreenWidget",
		name = "Only Show When Inactive",
		description = "Only display the on-screen widget when your escape crystal is inactive or missing",
		section = "onScreenWidgetSettings",
		position = 3
	)
	default boolean onlyDisplayInactiveOnScreenWidget() { return false; }

	@ConfigItem(
		keyName = "displayDisabledLeftClickTeleportText",
		name = "Display Left-Click Disabled",
		description = "Display text indicating that your escape crystal is not set to left-click teleport",
		section = "onScreenWidgetSettings",
		position = 4
	)
	default boolean displayDisabledLeftClickTeleportText() { return true; }

	@ConfigItem(
		keyName = "onScreenWidgetDisplayFormat",
		name = "Display Format",
		description = "Type of information shown on the on-screen widget",
		section = "onScreenWidgetSettings",
		position = 5
	)
	default OverlayDisplayType onScreenWidgetDisplayFormat()
	{
		return OverlayDisplayType.REMAINING_TIME;
	}

	@ConfigItem(
		keyName = "onScreenWidgetInactivityTimeFormat",
		name = "Time Format",
		description = "Format for displaying time information on the on-screen widget",
		section = "onScreenWidgetSettings",
		position = 6
	)
	default InactivityTimeFormat onScreenWidgetInactivityTimeFormat()
	{
		return InactivityTimeFormat.SECONDS;
	}

	@Range(min = 1, max = 20)
	@ConfigItem(
		keyName = "activeCrystalWidgetScale",
		name = "Active Widget Size",
		description = "Size of the active on-screen widget",
		section = "onScreenWidgetSettings",
		position = 7
	)
	default int activeCrystalWidgetScale()
	{
		return 4;
	}

	@Range(min = 1, max = 20)
	@ConfigItem(
		keyName = "inactiveCrystalWidgetScale",
		name = "Inactive Widget Size",
		description = "Size of the inactive on-screen widget",
		section = "onScreenWidgetSettings",
		position = 8
	)
	default int inactiveCrystalWidgetScale()
	{
		// Larger than the active widget so a switched-off crystal stands out.
		return 5;
	}

	@ConfigItem(
		keyName = "onScreenWidgetTimeExpiredText",
		name = "Time Expired Text",
		description = "Text drawn on the on-screen widget when the inactivity teleport is expected to trigger",
		section = "onScreenWidgetSettings",
		position = 9
	)
	default String onScreenWidgetTimeExpiredText() { return "Tele"; }

	@ConfigItem(
		keyName = "onScreenWidgetPendingTeleportText",
		name = "Pending Teleport Text",
		description = "Text drawn on the on-screen widget after the countdown reaches 0 while the teleport is pending",
		section = "onScreenWidgetSettings",
		position = 10
	)
	default String onScreenWidgetPendingTeleportText() { return "●"; }

	@ConfigItem(
		keyName = "activeWidgetPriority",
		name = "Active Widget Priority",
		description = "Higher priority places the active widget closer to its chosen corner when overlays share a corner",
		section = onScreenWidgetSettings,
		position = 11
	)
	default WidgetPriority activeWidgetPriority() { return WidgetPriority.NORMAL; }

	@ConfigItem(
		keyName = "activeWidgetLayer",
		name = "Active Widget Layer",
		description = "Controls where the active widget draws relative to the scene and game interface",
		section = onScreenWidgetSettings,
		position = 12
	)
	default WidgetLayer activeWidgetLayer() { return WidgetLayer.ALWAYS_ON_TOP; }

	@ConfigItem(
		keyName = "inactiveWidgetPriority",
		name = "Inactive Widget Priority",
		description = "Higher priority places the inactive widget closer to its chosen corner when overlays share a corner",
		section = onScreenWidgetSettings,
		position = 13
	)
	default WidgetPriority inactiveWidgetPriority() { return WidgetPriority.LOW; }

	@ConfigItem(
		keyName = "inactiveWidgetLayer",
		name = "Inactive Widget Layer",
		description = "Controls where the inactive widget draws relative to the scene and game interface",
		section = onScreenWidgetSettings,
		position = 14
	)
	default WidgetLayer inactiveWidgetLayer() { return WidgetLayer.ABOVE_SCENE; }

	@ConfigSection(
		name = "Info Box",
		description = "Settings for the info box display",
		closedByDefault = true,
		position = 6
)
	String infoBoxDisplaySettings = "infoBoxDisplaySettings";

	@ConfigItem(
		keyName = "enableInfoBox",
		name = "Enable Info Box",
		description = "Enable the info box display",
		section = "infoBoxDisplaySettings",
		position = 1
	)
	default boolean enableInfoBox() { return true; }

	@ConfigItem(
		keyName = "alwaysDisplayInfoBox",
		name = "Display Everywhere",
		description = "Display the info box in all non-safe locations, ignoring Location Filter",
		section = "infoBoxDisplaySettings",
		position = 2
	)
	default boolean alwaysDisplayInfoBox() { return true; }

	@ConfigItem(
		keyName = "infoBoxDisplayFormat",
		name = "Display Format",
		description = "Type of information shown on the info box",
		section = "infoBoxDisplaySettings",
		position = 3
	)
	default OverlayDisplayType infoBoxDisplayFormat()
	{
		return OverlayDisplayType.REMAINING_TIME;
	}

	@ConfigItem(
		keyName = "infoBoxInactivityTimeFormat",
		name = "Time Format",
		description = "Format for displaying time information on the info box",
		section = "infoBoxDisplaySettings",
		position = 4
	)
	default InactivityTimeFormat infoBoxInactivityTimeFormat()
	{
		return InactivityTimeFormat.SECONDS;
	}

	@ConfigItem(
		keyName = "infoBoxTimeExpiredText",
		name = "Time Expired Text",
		description = "Text shown on the info box when the inactivity teleport is expected to trigger",
		section = "infoBoxDisplaySettings",
		position = 5
	)
	default String infoBoxTimeExpiredText() { return "Tele"; }

	@ConfigItem(
		keyName = "infoBoxPendingTeleportText",
		name = "Pending Teleport Text",
		description = "Text shown on the info box after the countdown reaches 0 while the teleport is pending",
		section = "infoBoxDisplaySettings",
		position = 6
	)
	default String infoBoxPendingTeleportText() { return "•"; }

	@ConfigItem(
		keyName = "infoBoxMissingCrystalText",
		name = "Missing Crystal Text",
		description = "Text shown on the info box when you are missing an escape crystal",
		section = "infoBoxDisplaySettings",
		position = 7
	)
	default String infoBoxMissingCrystalText() { return "Missing"; }

	@ConfigSection(
		name = "Inventory Highlight",
		description = "Settings for inventory and equipment highlighting",
		closedByDefault = true,
		position = 7
	)
	String inventoryDisplaySettings = "inventoryDisplaySettings";

	@ConfigItem(
		keyName = "enableInventoryDisplay",
		name = "Enable Inventory Display",
		description = "Enable highlighting and status text on the escape crystal in your inventory and equipment",
		section = "inventoryDisplaySettings",
		position = 1
	)
	default boolean enableInventoryDisplay() { return true; }

	@ConfigItem(
		keyName = "alwaysDisplayInventory",
		name = "Display Everywhere",
		description = "Display the inventory highlight in all locations, including safe regions",
		section = "inventoryDisplaySettings",
		position = 2
	)
	default boolean alwaysDisplayInventory() { return true; }

	@ConfigItem(
		keyName = "inventoryDisplayFormat",
		name = "Display Format",
		description = "Type of information shown on the escape crystal in your inventory and equipment",
		section = "inventoryDisplaySettings",
		position = 3
	)
	default OverlayDisplayType inventoryDisplayFormat()
	{
		return OverlayDisplayType.REMAINING_TIME;
	}

	@ConfigItem(
		keyName = "inventoryTimeFormat",
		name = "Time Format",
		description = "Format for displaying time information in your inventory and equipment",
		section = "inventoryDisplaySettings",
		position = 4
	)
	default InactivityTimeFormat inventoryInactivityTimeFormat()
	{
		return InactivityTimeFormat.SECONDS;
	}

	@ConfigItem(
		keyName = "inventoryOverlayType",
		name = "Overlay Type",
		description = "Method of highlighting the escape crystal in your inventory and equipment",
		section = "inventoryDisplaySettings",
		position = 5
	)
	default ModelOverlayType inventoryOverlayType()
	{
		return ModelOverlayType.ITEM_FILL;
	}

	@Alpha
	@ConfigItem(
		keyName = "inventoryActiveFillColor",
		name = "Active Fill Color",
		description = "Highlight fill color on the escape crystal in your inventory and equipment while active",
		section = "inventoryDisplaySettings",
		position = 6
	)
	default Color inventoryActiveFillColor() { return new Color(50,205,50,75); }

	@Alpha
	@ConfigItem(
		keyName = "inventoryInactiveFillColor",
		name = "Inactive Fill Color",
		description = "Highlight fill color on the escape crystal in your inventory and equipment while inactive",
		section = "inventoryDisplaySettings",
		position = 7
	)
	default Color inventoryInactiveFillColor() { return new Color(205,50,50,75); }

	@ConfigItem(
		keyName = "inventoryActiveText",
		name = "Active Crystal Text",
		description = "Status text drawn on the escape crystal in your inventory and equipment while active",
		section = "inventoryDisplaySettings",
		position = 8
	)
	default String inventoryActiveText() { return "Active"; }

	@Alpha
	@ConfigItem(
		keyName = "inventoryActiveTextColor",
		name = "Active Text Color",
		description = "Color of the status text drawn on the escape crystal while active",
		section = "inventoryDisplaySettings",
		position = 9
	)
	default Color inventoryActiveTextColor() { return Color.GREEN; }

	@ConfigItem(
		keyName = "inventoryInactiveText",
		name = "Inactive Crystal Text",
		description = "Status text drawn on the escape crystal in your inventory and equipment while inactive",
		section = "inventoryDisplaySettings",
		position = 10
	)
	default String inventoryInactiveText() { return "Inactive"; }

	@Alpha
	@ConfigItem(
		keyName = "inventoryInactiveTextColor",
		name = "Inactive Text Color",
		description = "Color of the status text drawn on the escape crystal while inactive",
		section = "inventoryDisplaySettings",
		position = 11
	)
	default Color inventoryInactiveTextColor() { return Color.RED; }

	@ConfigItem(
		keyName = "inventoryTimeExpiredText",
		name = "Time Expired Text",
		description = "Text drawn on the escape crystal in your inventory and equipment when the inactivity teleport is expected to trigger",
		section = "inventoryDisplaySettings",
		position = 12
	)
	default String inventoryTimeExpiredText() { return "Tele"; }

	@ConfigItem(
		keyName = "inventoryPendingTeleportText",
		name = "Pending Teleport Text",
		description = "Text drawn on the escape crystal in your inventory and equipment after the countdown reaches 0 while the teleport is pending",
		section = "inventoryDisplaySettings",
		position = 13
	)
	default String inventoryPendingTeleportText() { return "•"; }

	@ConfigSection(
		name = "3D Crystal",
		description = "Floating crystal with status colors and resource fill, visible only in your client",
		closedByDefault = DEFAULT_SECTION_CLOSED,
		position = 8
	)
	String crystal3dSettings = "crystal3dSettings";

	@ConfigSection(
		name = "3D Crystal: Appearance",
		description = "Shared status colors and animation for all three placements",
		closedByDefault = true,
		position = 9
	)
	String crystal3dAppearanceSettings = "crystal3dAppearanceSettings";

	@ConfigSection(
		name = "3D Crystal: Above Head",
		description = "Size and position settings used when Placement is Above Head",
		closedByDefault = true,
		position = 10
	)
	String crystal3dAboveHeadSettings = "crystal3dAboveHeadSettings";

	@ConfigSection(
		name = "3D Crystal: Left of Head",
		description = "Size and position settings used when Placement is Left of Head",
		closedByDefault = true,
		position = 11
	)
	String crystal3dLeftSettings = "crystal3dLeftSettings";

	@ConfigSection(
		name = "3D Crystal: Right of Head",
		description = "Size and position settings used when Placement is Right of Head",
		closedByDefault = true,
		position = 12
	)
	String crystal3dBesideSettings = "crystal3dBesideSettings";

	@ConfigItem(
		keyName = "enableCrystal3d", name = "Enable 3D Crystal",
		description = "Display a floating 3D crystal near your character",
		section = crystal3dSettings, position = 1
	)
	default boolean enableCrystal3d() { return DEFAULT_ENABLED; }

	@ConfigItem(
		keyName = "crystal3dDisplayEverywhere", name = "Display Everywhere",
		description = "Display the 3D crystal in all non-safe locations, ignoring Location Filter",
		section = crystal3dSettings, position = 2
	)
	default boolean crystal3dDisplayEverywhere() { return DEFAULT_DISPLAY_EVERYWHERE; }

	@ConfigItem(
		keyName = "crystal3dDisplayStyle", name = "Placement",
		description = "Each placement remembers its own size and position in the matching section below. Left and right follow the direction your character faces.",
		section = crystal3dSettings, position = 3
	)
	default Crystal3dDisplayStyle crystal3dDisplayStyle() { return DEFAULT_DISPLAY_STYLE; }

	@ConfigItem(
		keyName = "crystal3dActiveColor", name = "Active Color",
		description = "Crystal color when carrying an active escape crystal. Game lighting affects its rendered appearance.",
		section = crystal3dAppearanceSettings, position = 1
	)
	default Color crystal3dActiveColor() { return DEFAULT_ACTIVE_COLOR; }

	@ConfigItem(
		keyName = "crystal3dInactiveColor", name = "Inactive Color",
		description = "Crystal color when your escape crystal is inactive or missing",
		section = crystal3dAppearanceSettings, position = 2
	)
	default Color crystal3dInactiveColor() { return DEFAULT_INACTIVE_COLOR; }

	@ConfigItem(
		keyName = "crystal3dFillMode", name = "Fill Shows",
		description = "Show remaining inactivity time, hitpoints, or prayer as the crystal's fill level. Hitpoints and prayer are capped at your normal maximum; Solid Color uses only the active/inactive color.",
		section = crystal3dSettings, position = 4
	)
	default Crystal3dFillMode crystal3dFillMode() { return DEFAULT_FILL_MODE; }

	@Range(min = MIN_SIZE, max = MAX_SIZE)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "crystal3dSize", name = "Size",
		description = "Relative size for the Above Head placement",
		section = crystal3dAboveHeadSettings, position = 0
	)
	default int crystal3dSize() { return DEFAULT_SIZE; }

	@Range(min = MIN_HEIGHT, max = MAX_HEIGHT)
	@ConfigItem(
		keyName = "crystal3dHeight", name = "Manual Height",
		description = "Gap above your head when Avoid Overhead Icons is off (128 scene units = 1 tile)",
		section = crystal3dAboveHeadSettings, position = 3
	)
	default int crystal3dHeight() { return DEFAULT_HEIGHT; }

	@Range(min = MIN_SPIN_SECONDS, max = MAX_SPIN_SECONDS)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "crystal3dSpinSeconds", name = "Seconds per Rotation",
		description = "Time for one full turn. Higher values rotate more slowly; 0 turns rotation off.",
		section = crystal3dAppearanceSettings, position = 3
	)
	default int crystal3dSpinSeconds() { return DEFAULT_SPIN_SECONDS; }

	@Range(min = MIN_BOB_HEIGHT, max = MAX_BOB_HEIGHT)
	@ConfigItem(
		keyName = "crystal3dBobHeight", name = "Bobbing Amount",
		description = "Amount of up-and-down movement in scene units (0 turns bobbing off)",
		section = crystal3dAppearanceSettings, position = 4
	)
	default int crystal3dBobHeight() { return DEFAULT_BOB_HEIGHT; }

	@ConfigItem(
		keyName = "crystal3dAutomaticClearance", name = "Avoid Overhead Icons",
		description = "Automatically move above prayers, skulls, bars, chat, and hint arrows, hiding if there is no room. Turn off to use Manual Height.",
		section = crystal3dAboveHeadSettings, position = 1
	)
	default boolean crystal3dAutomaticClearance() { return DEFAULT_AUTOMATIC_CLEARANCE; }

	@Range(min = MIN_PADDING, max = MAX_PADDING)
	@ConfigItem(
		keyName = "crystal3dClearancePadding", name = "Extra Gap (Pixels)",
		description = "Extra screen-pixel gap between the crystal and overhead icons or text when Avoid Overhead Icons is on",
		section = crystal3dAboveHeadSettings, position = 2
	)
	default int crystal3dClearancePadding() { return DEFAULT_CLEARANCE_PADDING; }

	@Range(min = 0, max = MAX_SIDE_OFFSET)
	@ConfigItem(
		keyName = "crystal3dSideOffset", name = "Distance to Right",
		description = "Distance to your character's right; 0 centers it (128 scene units = 1 tile)",
		section = crystal3dBesideSettings, position = 1
	)
	default int crystal3dSideOffset() { return DEFAULT_SIDE_OFFSET; }

	@Range(min = MIN_SIDE_OFFSET, max = MAX_SIDE_OFFSET)
	@ConfigItem(
		keyName = "crystal3dForwardOffset", name = "Back / Forward",
		description = "Negative moves behind your character, positive moves in front; 0 centers it (128 scene units = 1 tile)",
		section = crystal3dBesideSettings, position = 2
	)
	default int crystal3dForwardOffset() { return DEFAULT_FORWARD_OFFSET; }

	@Range(min = MIN_SIDE_HEIGHT, max = MAX_SIDE_HEIGHT)
	@ConfigItem(
		keyName = "crystal3dSideHeight", name = "Down / Up",
		description = "Negative lowers the crystal, positive raises it; 0 aligns its center with the top of your head (128 scene units = 1 tile)",
		section = crystal3dBesideSettings, position = 3
	)
	default int crystal3dSideHeight() { return DEFAULT_SIDE_HEIGHT; }

	@Range(min = MIN_SIZE, max = MAX_SIZE)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "crystal3dRightSize", name = "Size",
		description = "Relative size for Right of Head (at 100%, 40% as large as the default Above Head crystal)",
		section = crystal3dBesideSettings, position = 0
	)
	default int crystal3dRightSize() { return DEFAULT_SIZE; }

	@Range(min = MIN_SIZE, max = MAX_SIZE)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "crystal3dLeftSize", name = "Size",
		description = "Relative size for Left of Head (at 100%, 40% as large as the default Above Head crystal)",
		section = crystal3dLeftSettings, position = 0
	)
	default int crystal3dLeftSize() { return DEFAULT_SIZE; }

	@Range(min = 0, max = MAX_SIDE_OFFSET)
	@ConfigItem(
		keyName = "crystal3dLeftOffset", name = "Distance to Left",
		description = "Distance to your character's left; 0 centers it (128 scene units = 1 tile)",
		section = crystal3dLeftSettings, position = 1
	)
	default int crystal3dLeftOffset() { return DEFAULT_SIDE_OFFSET; }

	@Range(min = MIN_SIDE_OFFSET, max = MAX_SIDE_OFFSET)
	@ConfigItem(
		keyName = "crystal3dLeftForwardOffset", name = "Back / Forward",
		description = "Negative moves behind your character, positive moves in front; 0 centers it (128 scene units = 1 tile)",
		section = crystal3dLeftSettings, position = 2
	)
	default int crystal3dLeftForwardOffset() { return DEFAULT_FORWARD_OFFSET; }

	@Range(min = MIN_SIDE_HEIGHT, max = MAX_SIDE_HEIGHT)
	@ConfigItem(
		keyName = "crystal3dLeftHeight", name = "Down / Up",
		description = "Negative lowers the crystal, positive raises it; 0 aligns its center with the top of your head (128 scene units = 1 tile)",
		section = crystal3dLeftSettings, position = 3
	)
	default int crystal3dLeftHeight() { return DEFAULT_SIDE_HEIGHT; }

	@RequiredArgsConstructor
	enum Crystal3dDisplayStyle {
		ABOVE_HEAD("Above Head"),
		LEFT_OF_HEAD("Left of Head"),
		RIGHT_OF_HEAD("Right of Head");

		private final String displayName;
		@Override public String toString() { return displayName; }
	}

	@RequiredArgsConstructor
	enum Crystal3dFillMode {
		INACTIVITY_TIME("Inactivity Time Remaining"),
		HITPOINTS("Hitpoints"),
		PRAYER_POINTS("Prayer Points"),
		DISABLED("Solid Color");

		private final String displayName;
		@Override public String toString() { return displayName; }
	}

	@ConfigSection(
		name = "Player Outline",
		description = "Outline your character to show whether your escape crystal is active",
		closedByDefault = true,
		position = 13
	)
	String playerOutlineSettings = "playerOutlineSettings";

	@ConfigItem(
		keyName = "enablePlayerOutline", name = "Enable Player Outline",
		description = "Outline your character using the active or inactive color",
		section = playerOutlineSettings, position = 1
	)
	default boolean enablePlayerOutline() { return false; }

	@ConfigItem(
		keyName = "alwaysDisplayPlayerOutline", name = "Display Everywhere",
		description = "Display the player outline in all non-safe locations, ignoring Location Filter",
		section = playerOutlineSettings, position = 3
	)
	default boolean alwaysDisplayPlayerOutline() { return false; }

	@Alpha
	@ConfigItem(
		keyName = "playerOutlineActiveColor", name = "Active Color",
		description = "Outline color while carrying or wearing an active escape crystal (transparent by default)",
		section = playerOutlineSettings, position = 4
	)
	default Color playerOutlineActiveColor() { return new Color(50, 205, 50, 0); }

	@Alpha
	@ConfigItem(
		keyName = "playerOutlineInactiveColor", name = "Inactive Color",
		description = "Outline color while your escape crystal is inactive or missing",
		section = playerOutlineSettings, position = 5
	)
	default Color playerOutlineInactiveColor() { return new Color(200, 50, 50, 200); }

	@Range(min = 1, max = 10)
	@ConfigItem(
		keyName = "playerOutlineWidth", name = "Border Width",
		description = "Width of the player body outline",
		section = playerOutlineSettings, position = 6
	)
	default int playerOutlineWidth() { return 4; }

	@Range(min = 0, max = 4)
	@ConfigItem(
		keyName = "playerOutlineFeather", name = "Outline Feather",
		description = "How much the body outline edge fades (0-4)",
		section = playerOutlineSettings, position = 7
	)
	default int playerOutlineFeather() { return 4; }

	@ConfigSection(
		name = "Player Circle",
		description = "Draw a circle beneath your character independently of the body outline",
		closedByDefault = true, position = 14
	)
	String playerCircleSettings = "playerCircleSettings";

	@ConfigItem(
		keyName = "enablePlayerCircle", name = "Enable Player Circle",
		description = "Display a ground circle beneath your character using the active or inactive color",
		section = playerCircleSettings, position = 1
	)
	default boolean enablePlayerCircle() { return false; }

	@ConfigItem(
		keyName = "playerCircleDisplay", name = "Display Options",
		description = "Choose whether to display the circle, crystal image, or both",
		section = playerCircleSettings, position = 2
	)
	default PlayerCircleDisplay playerCircleDisplay() { return PlayerCircleDisplay.CIRCLE_AND_CRYSTAL; }

	@RequiredArgsConstructor
	enum PlayerCircleDisplay {
		CIRCLE_AND_CRYSTAL("Circle & Crystal"),
		CIRCLE_ONLY("Circle Only"),
		CRYSTAL_ONLY("Crystal Only");
		private final String displayName;
		@Override public String toString() { return displayName; }
	}

	@ConfigItem(
		keyName = "alwaysDisplayPlayerCircle", name = "Display Everywhere",
		description = "Display the player circle in all non-safe locations, ignoring Location Filter",
		section = playerCircleSettings, position = 3
	)
	default boolean alwaysDisplayPlayerCircle() { return false; }

	@Alpha
	@ConfigItem(
		keyName = "playerCircleActiveColor", name = "Active Color",
		description = "Circle color while carrying or wearing an active escape crystal (transparent by default)",
		section = playerCircleSettings, position = 4
	)
	default Color playerCircleActiveColor() { return new Color(50, 205, 50, 0); }

	@Alpha
	@ConfigItem(
		keyName = "playerCircleInactiveColor", name = "Inactive Color",
		description = "Circle color while your escape crystal is inactive or missing",
		section = playerCircleSettings, position = 5
	)
	default Color playerCircleInactiveColor() { return new Color(200, 50, 50, 200); }

	@Range(min = 1, max = 10)
	@ConfigItem(
		keyName = "playerCircleWidth", name = "Border Width",
		description = "Width of the ground circle border",
		section = playerCircleSettings, position = 6
	)
	default int playerCircleWidth() { return 4; }

	@Range(min = 0, max = 10)
	@ConfigItem(
		keyName = "groundCircleGlow", name = "Glow",
		description = "Soft glow around the ground circle (0 disables the glow)",
		section = playerCircleSettings, position = 7
	)
	default int groundCircleGlow() { return 8; }

	@ConfigSection(
		name = "Teleport NPC", description = "A temporary NPC reacting to an escape crystal teleport",
		closedByDefault = true, position = 15
	)
	String teleportNpcSettings = "teleportNpcSettings";

	@ConfigItem(
		keyName = "enableTeleportNpc", name = "Enable Teleport NPC",
		description = "Show a client-only NPC with your chosen overhead text during your escape crystal teleport animation. Works for all account types.",
		section = teleportNpcSettings, position = 1
	)
	default boolean enableTeleportNpc() { return false; }

	@ConfigItem(
		keyName = "teleportNpcType", name = "NPC",
		description = "Choose the NPC that appears during your next escape crystal teleport",
		section = teleportNpcSettings, position = 2
	)
	default TeleportNpcType teleportNpcType() { return TeleportNpcType.DEATH; }

	@ConfigItem(
		keyName = "teleportNpcText", name = "NPC Text",
		description = "Text displayed above the teleport NPC. Leave blank to hide the text.",
		section = teleportNpcSettings, position = 3
	)
	default String teleportNpcText() { return "-10k"; }

	@ConfigSection(
		name = "Notifications",
		description = "Configure preferences for RuneLite notifications",
		closedByDefault = true,
		position = 16
	)
	String notificationSettings = "notificationSettings";

	@ConfigItem(
		keyName = "requireCombatForNotifications",
		name = "Only Send in Combat",
		description = "Only send notifications while in combat or within the combat grace period",
		section = "notificationSettings",
		position = 1
	)
	default boolean requireCombatForNotifications() { return true; }

	@Range(min = 0)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "combatGracePeriodSeconds",
		name = "Combat Grace Period",
		description = "Seconds after leaving combat during which notifications can still be sent (0 = only during combat)",
		section = "notificationSettings",
		position = 2
	)
	default int combatGracePeriodSeconds() { return 10; }

	@ConfigItem(
		keyName = "notificationInactivityTimeFormat",
		name = "Time Format",
		description = "Format for displaying time information in RuneLite notifications",
		section = "notificationSettings",
		position = 3
	)
	default InactivityTimeFormat notificationInactivityTimeFormat()
	{
		return InactivityTimeFormat.SECONDS;
	}

	@ConfigItem(
		keyName = "notifyInactive",
		name = "Inactive Crystal",
		description = "Send a notification when your escape crystal is not active",
		section = "notificationSettings",
		position = 4
	)
	default boolean notifyInactive() { return true; }

	@ConfigItem(
		keyName = "notifyMissing",
		name = "Missing Crystal",
		description = "Send a notification when you are not carrying an escape crystal",
		section = "notificationSettings",
		position = 5
	)
	default boolean notifyMissing() { return true; }

	@Range(min = 0)
	@ConfigItem(
		keyName = "notifyTimeUntilTeleportThreshold",
		name = "Time Remaining Threshold",
		description = "Send a notification when your escape crystal is about to trigger. Uses ticks when Time Format is Ticks, or seconds for Seconds and Seconds (M:SS); 0 disables this notification.",
		section = "notificationSettings",
		position = 6
	)
	default int notifyTimeUntilTeleportThreshold() { return 0; }

	@ConfigItem(
		keyName = "notifyNonLeftClickTeleport",
		name = "Non-Left-Click Teleport",
		description = "Send a notification when the left-click option on your escape crystal is not set to teleport",
		section = "notificationSettings",
		position = 7
	)
	default boolean notifyNonLeftClickTeleport() { return true; }

	// ---- Generated by ./gradlew generateSafeguardConfig: one section per boss given a safeguard(...) in
	// SupportedAreas. Edit src/test/resources/com/escapecrystalnotify/safeguard-config-section.txt instead of this block.

	@ConfigSection(
		name = "Leviathan Safeguards",
		description = "Configure optional safeguards for the fixed Leviathan logout bug",
		closedByDefault = true,
		position = 17
	)
	String leviathanSafeguardSettings = "leviathanSafeguardSettings";

	@ConfigItem(
		keyName = "leviathanLogoutSafeguardMode",
		name = "Mode",
		description = "Controls Leviathan left-click logout prevention. The logout bug has been fixed, so safeguards are disabled by default.",
		section = leviathanSafeguardSettings,
		position = 1
	)
	default SafeguardAccountType leviathanLogoutSafeguardMode() { return SafeguardDefaults.LOGOUT_MODE; }

	@ConfigItem(
		keyName = "displayLeviathanBugInfo",
		name = "Display Bug Info",
		description = "Display information about Leviathan's logout bug",
		section = leviathanSafeguardSettings,
		position = 2
	)
	default boolean displayLeviathanBugInfo() { return true; }

	@ConfigItem(
		keyName = "displayLeviathanFixInfo",
		name = "Display Fix Info",
		description = "Display that the Leviathan logout bug has been fixed. Right-click the notice and confirm to uncheck this setting.",
		section = leviathanSafeguardSettings,
		position = 3
	)
	default boolean displayLeviathanFixInfo() { return true; }

	@ConfigItem(
		keyName = "displayLeviathanLogoutSetting",
		name = "Display Logout Setting",
		description = "Display information about the current configured logout setting",
		section = leviathanSafeguardSettings,
		position = 4
	)
	default boolean displayLeviathanLogoutSetting() { return true; }

	@ConfigItem(
		keyName = "leviathanSixHourMode",
		name = "6-Hour Mode",
		description = "Controls Leviathan's 6-hour logout warnings and entrance safeguards independently of Mode. Enabled for hardcore accounts by default.",
		section = leviathanSafeguardSettings,
		position = 5
	)
	default SafeguardAccountType leviathanSixHourMode() { return SafeguardDefaults.SIX_HOUR_MODE; }

	@Alpha
	@ConfigItem(
		keyName = "leviathanLogoutBugHighlightColor",
		name = "6-Hour Entrance Highlight Color",
		description = "Color used to highlight entrances when the 6-hour warning threshold is reached. Controlled by 6-Hour Mode.",
		section = leviathanSafeguardSettings,
		position = 6
	)
	default Color leviathanLogoutBugHighlightColor() { return SafeguardDefaults.HIGHLIGHT_COLOR; }

	@ConfigItem(
		keyName = "leviathanLogoutBugMessage",
		name = "6-Hour Warning Message",
		description = "Message displayed at entrances when the 6-hour warning threshold is reached. Controlled by 6-Hour Mode.",
		section = leviathanSafeguardSettings,
		position = 7
	)
	default String leviathanLogoutBugMessage() { return SafeguardDefaults.MESSAGE; }

	@Range(min = 0, max = SafeguardDefaults.MAX_WARNING_TICKS)
	@ConfigItem(
		keyName = "leviathanSixHourWarningTicks",
		name = "6-Hour Warning Ticks",
		description = "Ticks elapsed since login before Leviathan's 6-hour warnings and entrance safeguards activate. One tick is about 0.6 seconds; 31500 ticks is 5 hours 15 minutes. Controlled by 6-Hour Mode.",
		section = leviathanSafeguardSettings,
		position = 8
	)
	default int leviathanSixHourWarningTicks() { return SafeguardDefaults.WARNING_TICKS; }

	@ConfigSection(
		name = "Doom Safeguards",
		description = "Configure optional safeguards for the fixed Doom logout bug",
		closedByDefault = true,
		position = 18
	)
	String doomSafeguardSettings = "doomSafeguardSettings";

	@ConfigItem(
		keyName = "doomLogoutSafeguardMode",
		name = "Mode",
		description = "Controls Doom left-click logout prevention. The logout bug has been fixed, so safeguards are disabled by default.",
		section = doomSafeguardSettings,
		position = 1
	)
	default SafeguardAccountType doomLogoutSafeguardMode() { return SafeguardDefaults.LOGOUT_MODE; }

	@ConfigItem(
		keyName = "displayDoomBugInfo",
		name = "Display Bug Info",
		description = "Display information about Doom's logout bug",
		section = doomSafeguardSettings,
		position = 2
	)
	default boolean displayDoomBugInfo() { return true; }

	@ConfigItem(
		keyName = "displayDoomFixInfo",
		name = "Display Fix Info",
		description = "Display that the Doom logout bug has been fixed. Right-click the notice and confirm to uncheck this setting.",
		section = doomSafeguardSettings,
		position = 3
	)
	default boolean displayDoomFixInfo() { return true; }

	@ConfigItem(
		keyName = "displayDoomLogoutSetting",
		name = "Display Logout Setting",
		description = "Display information about the current configured logout setting",
		section = doomSafeguardSettings,
		position = 4
	)
	default boolean displayDoomLogoutSetting() { return true; }

	@ConfigItem(
		keyName = "doomSixHourMode",
		name = "6-Hour Mode",
		description = "Controls Doom's 6-hour logout warnings and entrance safeguards independently of Mode. Enabled for hardcore accounts by default.",
		section = doomSafeguardSettings,
		position = 5
	)
	default SafeguardAccountType doomSixHourMode() { return SafeguardDefaults.SIX_HOUR_MODE; }

	@Alpha
	@ConfigItem(
		keyName = "doomLogoutBugHighlightColor",
		name = "6-Hour Entrance Highlight Color",
		description = "Color used to highlight entrances when the 6-hour warning threshold is reached. Controlled by 6-Hour Mode.",
		section = doomSafeguardSettings,
		position = 6
	)
	default Color doomLogoutBugHighlightColor() { return SafeguardDefaults.HIGHLIGHT_COLOR; }

	@ConfigItem(
		keyName = "doomLogoutBugMessage",
		name = "6-Hour Warning Message",
		description = "Message displayed at entrances when the 6-hour warning threshold is reached. Controlled by 6-Hour Mode.",
		section = doomSafeguardSettings,
		position = 7
	)
	default String doomLogoutBugMessage() { return SafeguardDefaults.MESSAGE; }

	@Range(min = 0, max = SafeguardDefaults.MAX_WARNING_TICKS)
	@ConfigItem(
		keyName = "doomSixHourWarningTicks",
		name = "6-Hour Warning Ticks",
		description = "Ticks elapsed since login before Doom's 6-hour warnings and entrance safeguards activate. One tick is about 0.6 seconds; 31500 ticks is 5 hours 15 minutes. Controlled by 6-Hour Mode.",
		section = doomSafeguardSettings,
		position = 8
	)
	default int doomSixHourWarningTicks() { return SafeguardDefaults.WARNING_TICKS; }

	/** The position of the first section after the safeguard sections. */
	int AFTER_SAFEGUARD_SECTIONS = 19;
	// ---- End of the generated safeguard sections ----

	@ConfigSection(
		name = "Non-HC Inventory Highlight",
		description = "Minimal inventory and equipment highlight for non-hardcore accounts",
		closedByDefault = true,
		position = AFTER_SAFEGUARD_SECTIONS
	)
	String nonHardcoreInventorySettings = "nonHardcoreInventorySettings";

	@ConfigItem(
		keyName = "enableNonHardcoreInventoryHighlight",
		name = "Enable Non-HC Inventory Highlight",
		description = "Enable minimal highlighting (no text) when Only Display for Hardcore Modes is on and you are on a non-hardcore account",
		section = "nonHardcoreInventorySettings",
		position = 1
	)
	default boolean enableNonHardcoreInventoryHighlight() { return true; }

	@ConfigItem(
		keyName = "nonHardcoreInventoryOverlayType",
		name = "Overlay Type",
		description = "Method of highlighting the escape crystal in your inventory and equipment for non-hardcore accounts",
		section = "nonHardcoreInventorySettings",
		position = 2
	)
	default ModelOverlayType nonHardcoreInventoryOverlayType()
	{
		return ModelOverlayType.ITEM_FILL;
	}

	@Alpha
	@ConfigItem(
		keyName = "nonHardcoreInventoryActiveFillColor",
		name = "Active Fill Color",
		description = "Highlight fill color on the escape crystal in your inventory and equipment while active for non-hardcore accounts",
		section = "nonHardcoreInventorySettings",
		position = 3
	)
	default Color nonHardcoreInventoryActiveFillColor() { return new Color(50,205,50,75); }

	@Alpha
	@ConfigItem(
		keyName = "nonHardcoreInventoryInactiveFillColor",
		name = "Inactive Fill Color",
		description = "Highlight fill color on the escape crystal in your inventory and equipment while inactive for non-hardcore accounts",
		section = "nonHardcoreInventorySettings",
		position = 4
	)
	default Color nonHardcoreInventoryInactiveFillColor() { return new Color(205,50,50,75); }

	@ConfigSection(
		name = "Debug",
		description = "Settings for testing and debugging the plugin",
		closedByDefault = true,
		position = AFTER_SAFEGUARD_SECTIONS + 1
	)
	String debugSettings = "debugSettings";

	@ConfigItem(
		keyName = "enableDebugMode",
		name = "Enable Testing Mode",
		description = "Shows an overlay and a side panel with all plugin state information for debugging. Developer mode only.",
		section = "debugSettings",
		position = 1
	)
	default boolean enableDebugMode() { return false; }

	@ConfigItem(
		keyName = "showDebugOverlay",
		name = "Show Debug Overlay",
		description = "While Enable Testing Mode is on, shows the on-screen debug overlay with the sections chosen below",
		section = "debugSettings",
		position = 2
	)
	default boolean showDebugOverlay() { return true; }

	@ConfigItem(
		keyName = "showDebugPanel",
		name = "Show Debug Panel",
		description = "While Enable Testing Mode is on, adds a side panel with every overlay section and more: region rules, crystal limits, safeguards, selected regions, client state and a log of recent changes",
		section = "debugSettings",
		position = 3
	)
	default boolean showDebugPanel() { return true; }

	@ConfigItem(
		keyName = "showPlayerLocationSection",
		name = "Show Player Location Section",
		description = "Display player location information in the testing overlay",
		section = "debugSettings",
		position = 4
	)
	default boolean showPlayerLocationSection() { return true; }

	@ConfigItem(
		keyName = "showEscapeCrystalSection",
		name = "Show Escape Crystal Section",
		description = "Display escape crystal status information in the testing overlay",
		section = "debugSettings",
		position = 5
	)
	default boolean showEscapeCrystalSection() { return true; }

	@ConfigItem(
		keyName = "showAccountInfoSection",
		name = "Show Account Info Section",
		description = "Display account information in the testing overlay",
		section = "debugSettings",
		position = 6
	)
	default boolean showAccountInfoSection() { return true; }

	@ConfigItem(
		keyName = "showPossibleEntrancesSection",
		name = "Show Possible Entrances Section",
		description = "Display possible entrances information in the testing overlay",
		section = "debugSettings",
		position = 7
	)
	default boolean showPossibleEntrancesSection() { return true; }

	@ConfigItem(
		keyName = "showValidEntrancesSection",
		name = "Show Valid Entrances Section",
		description = "Display valid entrances information in the testing overlay",
		section = "debugSettings",
		position = 8
	)
	default boolean showValidEntrancesSection() { return true; }

	@ConfigItem(
		keyName = "showSpecialRegionSection",
		name = "Show Special Region Section",
		description = "Display special region status information in the testing overlay",
		section = "debugSettings",
		position = 9
	)
	default boolean showSpecialRegionSection() { return true; }

	@ConfigItem(
		keyName = "showNotificationSection",
		name = "Show Notification Section",
		description = "Display notification status information in the testing overlay",
		section = "debugSettings",
		position = 10
	)
	default boolean showNotificationSection() { return true; }

	@ConfigItem(
		keyName = "testingAccountTypeOverride",
		name = "Testing Account Type Override",
		description = "Override the detected account type for testing purposes. Set to 'Default' to use the actual account type.",
		section = "debugSettings",
		position = 11
	)
	default TestingAccountType testingAccountTypeOverride() { return TestingAccountType.DEFAULT; }

	@ConfigItem(
		keyName = "testingZulrahDiaryOverride",
		name = "Testing Zulrah Diary Override",
		description = "Override the Western Elite Diary and Zulrah revive state for testing Exclude Zulrah With Elite Diary. Set to 'Default' to use the actual values.",
		section = "debugSettings",
		position = 12
	)
	default TestingZulrahDiary testingZulrahDiaryOverride() { return TestingZulrahDiary.DEFAULT; }

	@Range(min = -1)
	@ConfigItem(
		keyName = "ticksSinceLoginOverride",
		name = "Ticks Since Login Override",
		description = "Override the ticks since login for testing logout bug warnings. Set to -1 to use actual value.",
		section = "debugSettings",
		position = 13
	)
	default int ticksSinceLoginOverride() { return -1; }

	@ConfigItem(
		keyName = "debugEntranceObjects",
		name = "Objects",
		description = "Comma or whitespace-separated entrance object IDs to test while Enable Testing Mode is on. Uses the normal entrance overlay and crystal reminder settings. Leave blank to disable.",
		section = "debugSettings",
		position = 14
	)
	default String debugEntranceObjects() { return ""; }

	@ConfigItem(
		keyName = "debugEntranceNpcs",
		name = "NPCs",
		description = "Comma or whitespace-separated entrance NPC IDs to test while Enable Testing Mode is on. Uses the normal entrance overlay and crystal reminder settings. Leave blank to disable.",
		section = "debugSettings",
		position = 15
	)
	default String debugEntranceNpcs() { return ""; }

	@ConfigItem(
		keyName = "debugTeleportNpcOnAnyTeleport",
		name = "Teleport NPC on Any Teleport",
		description = "While Enable Testing Mode and Enable Teleport NPC are on, show the NPC during any standard teleport animation (714), without consuming an escape crystal.",
		section = "debugSettings",
		position = 16
	)
	default boolean debugTeleportNpcOnAnyTeleport() { return false; }

	@ConfigItem(
		keyName = "teleportLeadTicksOverride",
		name = "Teleport Lead Ticks Override",
		description = "Override how many ticks after the inactivity delay the server starts the teleport, for the countdown. Only used while Enable Testing Mode is on. Set to -1 to use the default of 2.",
		section = "debugSettings",
		position = 17
	)
	@Range(min = -1, max = 20)
	default int teleportLeadTicksOverride() { return -1; }

	@RequiredArgsConstructor
	enum TestingZulrahDiary {
		DEFAULT ("Default (Actual Values)", null),
		NOT_COMPLETED ("Diary Not Completed", false),
		REVIVE_UNUSED ("Diary Completed, Revive Unused", true),
		REVIVE_USED ("Diary Completed, Revive Used", false);

		private final String displayName;
		/** Whether Zulrah counts as safe, as with these values, or null to read the real ones. */
		@Getter
		private final Boolean safe;

		public String toString() {
			return this.displayName;
		}
	}

	@RequiredArgsConstructor
	enum TestingAccountType {
		DEFAULT ("Default (Actual Account Type)", null),
		NON_HARDCORE ("Non-Hardcore", HardcoreType.NON_HARDCORE),
		STANDARD_HARDCORE ("Standard Hardcore", HardcoreType.STANDARD_HARDCORE),
		GROUP_HARDCORE ("Group Hardcore", HardcoreType.GROUP_HARDCORE),
		HARDCORE_MAIN ("Hardcore Main", HardcoreType.HARDCORE_MAIN);

		private final String displayName;
		/** The account type to act as, or null to use the real one. */
		@Getter
		private final HardcoreType accountType;

		public String toString() {
			return this.displayName;
		}
	}

	@RequiredArgsConstructor
	enum SafeguardAccountType {
		ALWAYS ("All Account Types"),
		HC_ONLY ("Hardcore Only"),
		DISABLED ("Disabled");

		private final String displayName;

		public String toString() {
			return this.displayName;
		}
	}
}

