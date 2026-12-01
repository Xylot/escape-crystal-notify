package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.crystal.teleport.TeleportNpcType;
import com.escapecrystalnotify.safeguard.SafeguardDefaults;
import java.awt.Color;
import lombok.Getter;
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

	enum InactivityTimeFormat {
		SECONDS ("Seconds"),
		SECONDS_MMSS ("Seconds (MM:SS)"),
		GAME_TICKS ("Ticks");

		private final String formatName;

		InactivityTimeFormat(String formatName) {
			this.formatName = formatName;
		}

		public String toString() {
			return this.formatName;
		}
	}

	enum OverlayDisplayType {
		REMAINING_TIME ("Remaining Time"),
		CURRENT_SETTING ("Current Setting"),
		DISABLED ("Disabled");

		private final String formatName;

		OverlayDisplayType(String formatName) {
			this.formatName = formatName;
		}

		public String toString() {
			return this.formatName;
		}
	}

	enum ModelOverlayType {
		ITEM_FILL ("Item Fill"),
		BACKGROUND_FILL ("Background Fill"),
		DISABLED ("Disabled");

		private final String formatName;

		ModelOverlayType(String formatName) {
			this.formatName = formatName;
		}

		public String toString() {
			return this.formatName;
		}
	}

	enum WidgetPriority {
		LOW("Low", Overlay.PRIORITY_LOW),
		NORMAL("Normal", Overlay.PRIORITY_MED),
		HIGH("High", Overlay.PRIORITY_HIGH),
		HIGHEST("Highest", Overlay.PRIORITY_HIGHEST);

		private final String displayName;
		@Getter
		private final float priority;

		WidgetPriority(String displayName, float priority) {
			this.displayName = displayName;
			this.priority = priority;
		}

		@Override
		public String toString() {
			return displayName;
		}
	}

	enum WidgetLayer {
		ABOVE_SCENE("Above Scene", OverlayLayer.ABOVE_SCENE),
		UNDER_WIDGETS("Under Widgets", OverlayLayer.UNDER_WIDGETS),
		ABOVE_WIDGETS("Above Widgets", OverlayLayer.ABOVE_WIDGETS),
		ALWAYS_ON_TOP("Always on Top", OverlayLayer.ALWAYS_ON_TOP);

		private final String displayName;
		@Getter
		private final OverlayLayer layer;

		WidgetLayer(String displayName, OverlayLayer layer) {
			this.displayName = displayName;
			this.layer = layer;
		}

		@Override
		public String toString() {
			return displayName;
		}
	}

	@ConfigItem(
		keyName = "requireHardcoreAccountType",
		name = "Only display for hardcore modes",
		description = "Only display when logged in as a HCIM, HCGIM, or on a Hardcore Main world",
		position = 1
	)
	default boolean requireHardcoreAccountType() { return true; }

	@ConfigItem(
		keyName = "showSidePanel",
		name = "Show Side Panel",
		description = "Show the sidebar icon and panel for configuring crystal warning thresholds",
		position = 2
	)
	default boolean showSidePanel() { return true; }

	@ConfigSection(
			name = "Location Filter",
			description = "Filter locations where the reminder is shown",
			closedByDefault = true,
			position = 3
	)
	String displayRegionFilter = "displayRegionFilter";

	@ConfigItem(
			keyName = "displayBosses",
			name = "Enable for Unsafe Bosses",
			description = "Enable the overlays for unsafe bosses",
			section = "displayRegionFilter",
			position = 1
	)
	default boolean displayBosses() { return true; }

	@ConfigItem(
			keyName = "displayRaids",
			name = "Enable in Unsafe Raids",
			description = "Enable the overlays in unsafe raids",
			section = "displayRegionFilter",
			position = 2
	)
	default boolean displayRaids() { return true; }

	@ConfigItem(
			keyName = "displayDungeons",
			name = "Enable in Unsafe Dungeons",
			description = "Enable the overlays when inside unsafe dungeons",
			section = "displayRegionFilter",
			position = 3
	)
	default boolean displayDungeons() { return true; }

	@ConfigItem(
			keyName = "displayMinigames",
			name = "Enable in Unsafe Minigames",
			description = "Enable the overlays when in unsafe minigames",
			section = "displayRegionFilter",
			position = 4
	)
	default boolean displayMinigames() { return true; }

	@ConfigItem(
			keyName = "displayTeleportDisabled",
			name = "Enable in Teleport Disabled Areas",
			description = "Enable the reminder overlay when in areas where your escape crystal cannot teleport you out",
			section = "displayRegionFilter",
			position = 5
	)
	default boolean displayTeleportDisabled() { return true; }

	@ConfigItem(
			keyName = "displayEverywhere",
			name = "Enable Everywhere",
			description = "Enable the overlays at all times",
			section = "displayRegionFilter",
			position = 6
	)
	default boolean displayEverywhere() { return false; }

	@ConfigItem(
			keyName = "excludeZulrahWithEliteDiary",
			name = "Exclude Zulrah With Elite Diary",
			description = "Don't display at Zulrah when you have completed the Western Elite Diary. Note: This exclusion is removed if you die and proc the revival.",
			section = "displayRegionFilter",
			position = 7
	)
	default boolean excludeZulrahWithEliteDiary() { return true; }

	@ConfigItem(
			keyName = "excludeSafeForRegularHardcoreRegions",
			name = "Exclude Safe Regular HC Regions",
			description = "Don't display at regions that are explicitly safe for regular hardcores (Cox, inferno, etc..). Displays will still be enabled when playing on a HCGIM or Hardcore Main.",
			section = "displayRegionFilter",
			position = 8
	)
	default boolean excludeSafeForRegularHardcoreRegions() { return true; }

	@ConfigItem(
			keyName = "excludeRegionIds",
			name = "Exclude Region IDs",
			description = "Region IDs to exclude, separated by commas or whitespace.",
			section = "displayRegionFilter",
			position = 9
	)
	default String excludeRegionIds() { return ""; }

	@ConfigItem(
			keyName = "includeRegionIds",
			name = "Include Region IDs",
			description = "Region IDs to include, separated by commas or whitespace.",
			section = "displayRegionFilter",
			position = 10
	)
	default String includeRegionIds() { return ""; }

	@ConfigSection(
			name = "Entrance Overlay",
			description = "Add a reminder overlay to boss/dungeon entrances and optional deprioritization of the enter menu option",
			closedByDefault = true,
			position = 4
	)
	String entranceOverlaySettings = "entranceOverlaySettings";

	@ConfigItem(
			keyName = "deprioritizeEntranceEnterOption",
			name = "Deprioritize Entrance Enter Option",
			description = "Deprioritize the enter menu option when your Escape Crystal is missing, inactive, or above the maximum set in the sidebar panel",
			section = "entranceOverlaySettings",
			position = 1
	)
	default boolean deprioritizeEntranceEnterOption() { return true; }

	@ConfigItem(
			keyName = "displayEntranceOverlay",
			name = "Display Entrance Overlay",
			description = "Display entrance reminders when your Escape Crystal is missing, inactive, or above the maximum set in the sidebar panel",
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
			description = "The scale of the inactive Escape Crystal image",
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
			description = "Text to display in the deprioritized menu option for entrances",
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
			description = "Color of the Escape Crystal disabled text overlay (Some regions of the game do not allow Escape Crystals)",
			section = "entranceOverlaySettings",
			position = 8
	)
	default Color escapeCrystalDisabledTextColor() { return new Color(255,0,0,255); }

	@Alpha
	@ConfigItem(
			keyName = "highSettingOverlayFillColor",
			name = "High Setting Overlay Fill Color",
			description = "Entrance fill color when your Escape Crystal setting exceeds the encounter's maximum",
			section = "entranceOverlaySettings",
			position = 9
	)
	default Color highSettingOverlayFillColor() { return new Color(255,140,0,75); }

	@Alpha
	@ConfigItem(
			keyName = "highSettingOverlayTextColor",
			name = "High Setting Overlay Text Color",
			description = "Color of the excessive-setting warning and current/maximum values above an entrance",
			section = "entranceOverlaySettings",
			position = 10
	)
	default Color highSettingOverlayTextColor() { return new Color(255,140,0); }

	@ConfigItem(
			keyName = "highSettingMenuTextColor",
			name = "High Setting Menu Text Color",
			description = "Color of the entrance menu reminder when your Escape Crystal setting exceeds the encounter's maximum",
			section = "entranceOverlaySettings",
			position = 11
	)
	default Color highSettingMenuTextColor() { return new Color(255,140,0); }

	@ConfigItem(
			keyName = "showSetCrystalMaximumOption",
			name = "Show Set Crystal Maximum Option",
			description = "Add Set crystal maximum to supported entrances' right-click menus to edit their warning threshold",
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
		description = "Always enable the on-screen display regardless of location",
		section = "onScreenWidgetSettings",
		position = 2
	)
	default boolean alwaysDisplayOnScreenWidget() { return false; }

	@ConfigItem(
		keyName = "onlyDisplayInactiveOnScreenWidget",
		name = "Only Show When Inactive",
		description = "Only enable the on-screen display when your crystal is inactive",
		section = "onScreenWidgetSettings",
		position = 3
	)
	default boolean onlyDisplayInactiveOnScreenWidget() { return false; }

	@ConfigItem(
		keyName = "displayDisabledLeftClickTeleportText",
		name = "Display Left Click Disabled",
		description = "Display text indicating the the crystal is not set to be left click teleport",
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
		description = "Format for displaying the time information shown on the on-screen widget",
		section = "onScreenWidgetSettings",
		position = 6
	)
	default InactivityTimeFormat onScreenWidgetInactivityTimeFormat()
	{
		return InactivityTimeFormat.SECONDS;
	}

	@ConfigItem(
		keyName = "activeCrystalWidgetScale",
		name = "Active Widget Size",
		description = "The size of the active crystal widget",
		section = "onScreenWidgetSettings",
		position = 7
	)
	default int activeCrystalWidgetScale()
	{
		return 4;
	}

	@ConfigItem(
		keyName = "inactiveCrystalWidgetScale",
		name = "Inactive Widget Size",
		description = "The size of the inactive crystal widget",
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
		description = "Text to draw onto the crystal's inventory model when the inactivity time has been reached",
		section = "onScreenWidgetSettings",
		position = 9
	)
	default String onScreenWidgetTimeExpiredText() { return "Tele"; }

	@ConfigItem(
		keyName = "activeWidgetPriority",
		name = "Active Widget Priority",
		description = "Higher priority places the active widget closer to its chosen corner when overlays share a corner.",
		section = onScreenWidgetSettings,
		position = 10
	)
	default WidgetPriority activeWidgetPriority() { return WidgetPriority.NORMAL; }

	@ConfigItem(
		keyName = "activeWidgetLayer",
		name = "Active Widget Layer",
		description = "Controls where the active widget draws relative to the scene and game interface.",
		section = onScreenWidgetSettings,
		position = 11
	)
	default WidgetLayer activeWidgetLayer() { return WidgetLayer.ALWAYS_ON_TOP; }

	@ConfigItem(
		keyName = "inactiveWidgetPriority",
		name = "Inactive Widget Priority",
		description = "Higher priority places the inactive widget closer to its chosen corner when overlays share a corner.",
		section = onScreenWidgetSettings,
		position = 12
	)
	default WidgetPriority inactiveWidgetPriority() { return WidgetPriority.LOW; }

	@ConfigItem(
		keyName = "inactiveWidgetLayer",
		name = "Inactive Widget Layer",
		description = "Controls where the inactive widget draws relative to the scene and game interface.",
		section = onScreenWidgetSettings,
		position = 13
	)
	default WidgetLayer inactiveWidgetLayer() { return WidgetLayer.ABOVE_SCENE; }

	@ConfigSection(
		name = "Info Box",
		description = "Settings for Info Box",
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
		description = "Always enable the info box display regardless of location",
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
		description = "Format for displaying the time left before triggering the inactivity teleport on the info box",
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
		description = "Text to draw onto the crystal's inventory model when the inactivity time has been reached",
		section = "infoBoxDisplaySettings",
		position = 5
	)
	default String infoBoxTimeExpiredText() { return "Tele"; }

	@ConfigItem(
		keyName = "infoBoxMissingCrystalText",
		name = "Missing Crystal Text",
		description = "Text to draw onto the crystal's inventory model when you are missing an Escape Crystal",
		section = "infoBoxDisplaySettings",
		position = 6
	)
	default String infoBoxMissingCrystalText() { return "Missing"; }

	@ConfigSection(
		name = "Inventory Highlight",
		description = "Settings for inventory & equipment screen",
		closedByDefault = true,
		position = 7
	)
	String inventoryDisplaySettings = "inventoryDisplaySettings";

	@ConfigItem(
		keyName = "enableInventoryDisplay",
		name = "Enable Inventory Display",
		description = "Enable the Inventory display",
		section = "inventoryDisplaySettings",
		position = 1
	)
	default boolean enableInventoryDisplay() { return true; }

	@ConfigItem(
		keyName = "alwaysDisplayInventory",
		name = "Display Everywhere",
		description = "Always enable the inventory display regardless of location",
		section = "inventoryDisplaySettings",
		position = 2
	)
	default boolean alwaysDisplayInventory() { return true; }

	@ConfigItem(
		keyName = "inventoryDisplayFormat",
		name = "Display Format",
		description = "Type of information shown on the inventory model",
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
		description = "Format for displaying the time left before triggering the inactivity teleport in the inventory & equipment menus",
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
		description = "Method of highlighting the crystal's inventory & equipment model",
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
		description = "Color of the background fill to draw onto the crystal's inventory model while active",
		section = "inventoryDisplaySettings",
		position = 6
	)
	default Color inventoryActiveFillColor() { return new Color(50,205,50,75); }

	@Alpha
	@ConfigItem(
		keyName = "inventoryInactiveFillColor",
		name = "Inactive Fill Color",
		description = "Color of the background fill to draw onto the crystal's inventory model while inactive",
		section = "inventoryDisplaySettings",
		position = 7
	)
	default Color inventoryInactiveFillColor() { return new Color(205,50,50,75); }

	@ConfigItem(
		keyName = "inventoryActiveText",
		name = "Active Crystal Text",
		description = "Text to draw onto the crystal's inventory model while active",
		section = "inventoryDisplaySettings",
		position = 8
	)
	default String inventoryActiveText() { return "Active"; }

	@Alpha
	@ConfigItem(
		keyName = "inventoryActiveTextColor",
		name = "Active Text Color",
		description = "Color of the text to draw onto the crystal's inventory model while active",
		section = "inventoryDisplaySettings",
		position = 9
	)
	default Color inventoryActiveTextColor() { return Color.GREEN; }

	@ConfigItem(
		keyName = "inventoryInactiveText",
		name = "Inactive Crystal Text",
		description = "Text to draw onto the crystal's inventory model while inactive",
		section = "inventoryDisplaySettings",
		position = 10
	)
	default String inventoryInactiveText() { return "Inactive"; }

	@Alpha
	@ConfigItem(
		keyName = "inventoryInactiveTextColor",
		name = "Inactive Text Color",
		description = "Color of the text to draw onto the crystal's inventory model while inactive",
		section = "inventoryDisplaySettings",
		position = 11
	)
	default Color inventoryInactiveTextColor() { return Color.RED; }

	@ConfigItem(
		keyName = "inventoryTimeExpiredText",
		name = "Time Expired Text",
		description = "Text to draw onto the crystal's inventory model when the inactivity time has been reached",
		section = "inventoryDisplaySettings",
		position = 12
	)
	default String inventoryTimeExpiredText() { return "Tele"; }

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
		description = "Position adjustments used only when Placement is Above head",
		closedByDefault = true,
		position = 10
	)
	String crystal3dAboveHeadSettings = "crystal3dAboveHeadSettings";

	@ConfigSection(
		name = "3D Crystal: Left of Head",
		description = "Saved size and position used only when Placement is Left of head",
		closedByDefault = true,
		position = 11
	)
	String crystal3dLeftSettings = "crystal3dLeftSettings";

	@ConfigSection(
		name = "3D Crystal: Right of Head",
		description = "Saved size and position used only when Placement is Right of head",
		closedByDefault = true,
		position = 12
	)
	String crystal3dBesideSettings = "crystal3dBesideSettings";

	@ConfigItem(
		keyName = "enableCrystal3d", name = "Enable 3D Crystal",
		description = "Show a floating 3D crystal near your character",
		section = crystal3dSettings, position = 1
	)
	default boolean enableCrystal3d() { return DEFAULT_ENABLED; }

	@ConfigItem(
		keyName = "crystal3dDisplayEverywhere", name = "Show Everywhere",
		description = "On: show in every location. Off: show only in notification regions, using the inventory display's region rules. The inventory display does not need to be enabled.",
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
		description = "Crystal color when carried with inactivity teleport enabled. Game lighting affects its rendered appearance.",
		section = crystal3dAppearanceSettings, position = 1
	)
	default Color crystal3dActiveColor() { return DEFAULT_ACTIVE_COLOR; }

	@ConfigItem(
		keyName = "crystal3dInactiveColor", name = "Inactive Color",
		description = "Crystal color when inactivity teleport is disabled or the escape crystal is missing",
		section = crystal3dAppearanceSettings, position = 2
	)
	default Color crystal3dInactiveColor() { return DEFAULT_INACTIVE_COLOR; }

	@ConfigItem(
		keyName = "crystal3dFillMode", name = "Fill Shows",
		description = "Show remaining inactivity time, hitpoints or prayer as the crystal's fill level. Hitpoints and prayer are capped at your normal maximum. Solid color uses only the active/inactive color.",
		section = crystal3dSettings, position = 4
	)
	default Crystal3dFillMode crystal3dFillMode() { return DEFAULT_FILL_MODE; }

	@Range(min = MIN_SIZE, max = MAX_SIZE)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "crystal3dSize", name = "Size",
		description = "Saved size for Above head, relative to its default size. Left and right have their own size settings.",
		section = crystal3dAboveHeadSettings, position = 0
	)
	default int crystal3dSize() { return DEFAULT_SIZE; }

	@Range(min = MIN_HEIGHT, max = MAX_HEIGHT)
	@ConfigItem(
		keyName = "crystal3dHeight", name = "Manual Height",
		description = "Above head only, when Avoid overhead icons is off: gap above your head. 128 scene units = one tile.",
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
		description = "Amount of gentle up-and-down movement in scene units. 0 turns bobbing off.",
		section = crystal3dAppearanceSettings, position = 4
	)
	default int crystal3dBobHeight() { return DEFAULT_BOB_HEIGHT; }

	@ConfigItem(
		keyName = "crystal3dAutomaticClearance", name = "Avoid Overhead Icons",
		description = "Above head only: automatically move above prayers, skulls, bars, chat and hint arrows. Stay close when these are absent; hide if there is no room. Turn off to use Manual height.",
		section = crystal3dAboveHeadSettings, position = 1
	)
	default boolean crystal3dAutomaticClearance() { return DEFAULT_AUTOMATIC_CLEARANCE; }

	@Range(min = MIN_PADDING, max = MAX_PADDING)
	@ConfigItem(
		keyName = "crystal3dClearancePadding", name = "Extra Gap (Pixels)",
		description = "Above head only, when Avoid overhead icons is on: extra space between the crystal and overhead icons or text, in screen pixels.",
		section = crystal3dAboveHeadSettings, position = 2
	)
	default int crystal3dClearancePadding() { return DEFAULT_CLEARANCE_PADDING; }

	@Range(min = 0, max = MAX_SIDE_OFFSET)
	@ConfigItem(
		keyName = "crystal3dSideOffset", name = "Distance to Right",
		description = "Right of head only: distance to your character's right. 0 centers it. 128 scene units = one tile.",
		section = crystal3dBesideSettings, position = 1
	)
	default int crystal3dSideOffset() { return DEFAULT_SIDE_OFFSET; }

	@Range(min = MIN_SIDE_OFFSET, max = MAX_SIDE_OFFSET)
	@ConfigItem(
		keyName = "crystal3dForwardOffset", name = "Back / Forward",
		description = "Right of head only: negative moves behind your character, positive moves in front. 0 centers it. 128 scene units = one tile.",
		section = crystal3dBesideSettings, position = 2
	)
	default int crystal3dForwardOffset() { return DEFAULT_FORWARD_OFFSET; }

	@Range(min = MIN_SIDE_HEIGHT, max = MAX_SIDE_HEIGHT)
	@ConfigItem(
		keyName = "crystal3dSideHeight", name = "Down / Up",
		description = "Right of head only: negative lowers the crystal, positive raises it. 0 aligns its center with the top of your head. 128 scene units = one tile.",
		section = crystal3dBesideSettings, position = 3
	)
	default int crystal3dSideHeight() { return DEFAULT_SIDE_HEIGHT; }

	@Range(min = MIN_SIZE, max = MAX_SIZE)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "crystal3dRightSize", name = "Size",
		description = "Saved size for Right of head. At 100%, the crystal is 40% as large as the default Above head crystal.",
		section = crystal3dBesideSettings, position = 0
	)
	default int crystal3dRightSize() { return DEFAULT_SIZE; }

	@Range(min = MIN_SIZE, max = MAX_SIZE)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "crystal3dLeftSize", name = "Size",
		description = "Saved size for Left of head. At 100%, the crystal is 40% as large as the default Above head crystal.",
		section = crystal3dLeftSettings, position = 0
	)
	default int crystal3dLeftSize() { return DEFAULT_SIZE; }

	@Range(min = 0, max = MAX_SIDE_OFFSET)
	@ConfigItem(
		keyName = "crystal3dLeftOffset", name = "Distance to Left",
		description = "Left of head only: distance to your character's left. 0 centers it. 128 scene units = one tile.",
		section = crystal3dLeftSettings, position = 1
	)
	default int crystal3dLeftOffset() { return DEFAULT_SIDE_OFFSET; }

	@Range(min = MIN_SIDE_OFFSET, max = MAX_SIDE_OFFSET)
	@ConfigItem(
		keyName = "crystal3dLeftForwardOffset", name = "Back / Forward",
		description = "Left of head only: negative moves behind your character, positive moves in front. 0 centers it. 128 scene units = one tile.",
		section = crystal3dLeftSettings, position = 2
	)
	default int crystal3dLeftForwardOffset() { return DEFAULT_FORWARD_OFFSET; }

	@Range(min = MIN_SIDE_HEIGHT, max = MAX_SIDE_HEIGHT)
	@ConfigItem(
		keyName = "crystal3dLeftHeight", name = "Down / Up",
		description = "Left of head only: negative lowers the crystal, positive raises it. 0 aligns its center with the top of your head. 128 scene units = one tile.",
		section = crystal3dLeftSettings, position = 3
	)
	default int crystal3dLeftHeight() { return DEFAULT_SIDE_HEIGHT; }

	enum Crystal3dDisplayStyle {
		ABOVE_HEAD("Above head"),
		LEFT_OF_HEAD("Left of head"),
		RIGHT_OF_HEAD("Right of head");

		private final String displayName;
		Crystal3dDisplayStyle(String displayName) { this.displayName = displayName; }
		@Override public String toString() { return displayName; }
	}

	enum Crystal3dFillMode {
		INACTIVITY_TIME("Inactivity time remaining"),
		HITPOINTS("Hitpoints"),
		PRAYER_POINTS("Prayer points"),
		DISABLED("Solid color");

		private final String displayName;
		Crystal3dFillMode(String displayName) { this.displayName = displayName; }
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
		description = "Outline your character using the active or inactive color. Follows the hardcore mode filter.",
		section = playerOutlineSettings, position = 1
	)
	default boolean enablePlayerOutline() { return false; }

	@ConfigItem(
		keyName = "alwaysDisplayPlayerOutline", name = "Display Everywhere",
		description = "Always enable the player outline regardless of location",
		section = playerOutlineSettings, position = 3
	)
	default boolean alwaysDisplayPlayerOutline() { return false; }

	@Alpha
	@ConfigItem(
		keyName = "playerOutlineActiveColor", name = "Active Color",
		description = "Outline color while carrying or wearing an active escape crystal",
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
		description = "How much the body outline edge fades (0-4).",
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
		description = "Show a ground circle using the active or inactive color. Follows the hardcore mode filter.",
		section = playerCircleSettings, position = 1
	)
	default boolean enablePlayerCircle() { return false; }

	@ConfigItem(
		keyName = "playerCircleDisplay", name = "Display Options",
		description = "Choose whether to display the circle, crystal image, or both",
		section = playerCircleSettings, position = 2
	)
	default PlayerCircleDisplay playerCircleDisplay() { return PlayerCircleDisplay.CIRCLE_AND_CRYSTAL; }

	enum PlayerCircleDisplay {
		CIRCLE_AND_CRYSTAL("Circle & Crystal"),
		CIRCLE_ONLY("Circle Only"),
		CRYSTAL_ONLY("Crystal Only");
		private final String displayName;
		PlayerCircleDisplay(String displayName) { this.displayName = displayName; }
		@Override public String toString() { return displayName; }
	}

	@ConfigItem(
		keyName = "alwaysDisplayPlayerCircle", name = "Display Everywhere",
		description = "Always enable the player circle regardless of location",
		section = playerCircleSettings, position = 3
	)
	default boolean alwaysDisplayPlayerCircle() { return false; }

	@Alpha
	@ConfigItem(
		keyName = "playerCircleActiveColor", name = "Active Color",
		description = "Circle color while carrying or wearing an active escape crystal",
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
	default String teleportNpcText() { return "-75k"; }

	@ConfigSection(
		name = "Notification Settings",
		description = "Configure preferences for Runelite notifications",
		closedByDefault = true,
		position = 16
	)
	String notificationSettings = "notificationSettings";

	@ConfigItem(
		keyName = "requireCombatForNotifications",
		name = "Only Send in Combat",
		description = "Only show notifications when in combat or recently in combat",
		section = "notificationSettings",
		position = 1
	)
	default boolean requireCombatForNotifications() { return true; }

	@ConfigItem(
		keyName = "combatGracePeriodSeconds",
		name = "Combat Grace Period",
		description = "How many seconds after combat to enable notifications (0 = only during combat)",
		section = "notificationSettings",
		position = 2
	)
	default int combatGracePeriodSeconds() { return 10; }

	@ConfigItem(
		keyName = "notificationInactivityTimeFormat",
		name = "Time Format",
		description = "Format for displaying the time information shown in your RuneLite notifications",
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
		description = "Sends a notification when your escape crystal is not enabled",
		section = "notificationSettings",
		position = 4
	)
	default boolean notifyInactive() { return true; }

	@ConfigItem(
		keyName = "notifyMissing",
		name = "Missing Crystal",
		description = "Sends a notification when you are not carrying your escape crystal",
		section = "notificationSettings",
		position = 5
	)
	default boolean notifyMissing() { return true; }

	@ConfigItem(
		keyName = "notifyTimeUntilTeleportThreshold",
		name = "Time Remaining Threshold",
		description = "Sends a notification when your escape crystal is about to trigger. Note that this respects the time format you specified above (Ticks vs Seconds). A value of 0 will disable the notification.",
		section = "notificationSettings",
		position = 6
	)
	default int notifyTimeUntilTeleportThreshold() { return 0; }

	@ConfigItem(
		keyName = "notifyNonLeftClickTeleport",
		name = "Non Left Click Teleport",
		description = "Sends a notification when the left click option on your escape crystal is not set to teleport",
		section = "notificationSettings",
		position = 7
	)
	default boolean notifyNonLeftClickTeleport() { return true; }

	// ---- Generated by ./gradlew generateSafeguardConfig: one section per boss marked .safeguard(...) in the
	// region table. Edit src/test/resources/com/escapecrystalnotify/safeguard-config-section.txt instead of this block.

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
		description = "Settings for minimal inventory highlighting for non-hardcore accounts",
		closedByDefault = true,
		position = AFTER_SAFEGUARD_SECTIONS
	)
	String nonHardcoreInventorySettings = "nonHardcoreInventorySettings";

	@ConfigItem(
		keyName = "enableNonHardcoreInventoryHighlight",
		name = "Enable Non-HC Inventory Highlight",
		description = "Enable minimal inventory highlighting for non-hardcore accounts (no overlay text, just highlight)",
		section = "nonHardcoreInventorySettings",
		position = 1
	)
	default boolean enableNonHardcoreInventoryHighlight() { return true; }

	@ConfigItem(
		keyName = "nonHardcoreInventoryOverlayType",
		name = "Overlay Type",
		description = "Method of highlighting the crystal's inventory & equipment model for non-hardcore accounts",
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
		description = "Color of the background fill to draw onto the crystal's inventory model while active for non-hardcore accounts",
		section = "nonHardcoreInventorySettings",
		position = 3
	)
	default Color nonHardcoreInventoryActiveFillColor() { return new Color(50,205,50,75); }

	@Alpha
	@ConfigItem(
		keyName = "nonHardcoreInventoryInactiveFillColor",
		name = "Inactive Fill Color",
		description = "Color of the background fill to draw onto the crystal's inventory model while inactive for non-hardcore accounts",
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
		description = "While Enable Testing Mode is on, adds a side panel with every overlay section and more: region rules, warning thresholds, safeguards, region targets, client state and a log of recent changes",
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

	enum TestingZulrahDiary {
		DEFAULT ("Default (Actual Values)", null, null),
		NOT_COMPLETED ("Diary Not Completed", false, false),
		REVIVE_UNUSED ("Diary Completed, Revive Unused", true, false),
		REVIVE_USED ("Diary Completed, Revive Used", true, true);

		private final String displayName;
		/** The values to act as, or null to use the real ones. */
		private final Boolean diaryCompleted, reviveUsed;

		TestingZulrahDiary(String displayName, Boolean diaryCompleted, Boolean reviveUsed) {
			this.displayName = displayName;
			this.diaryCompleted = diaryCompleted;
			this.reviveUsed = reviveUsed;
		}

		public Boolean getDiaryCompleted() {
			return this.diaryCompleted;
		}

		public Boolean getReviveUsed() {
			return this.reviveUsed;
		}

		public String toString() {
			return this.displayName;
		}
	}

	enum TestingAccountType {
		DEFAULT ("Default (Actual Account Type)", null),
		NON_HARDCORE ("Non-Hardcore", HardcoreType.NON_HARDCORE),
		STANDARD_HARDCORE ("Standard Hardcore", HardcoreType.STANDARD_HARDCORE),
		GROUP_HARDCORE ("Group Hardcore", HardcoreType.GROUP_HARDCORE),
		HARDCORE_MAIN ("Hardcore Main", HardcoreType.HARDCORE_MAIN);

		private final String displayName;
		/** The account type to act as, or null to use the real one. */
		private final HardcoreType accountType;

		TestingAccountType(String displayName, HardcoreType accountType) {
			this.displayName = displayName;
			this.accountType = accountType;
		}

		public HardcoreType getAccountType() {
			return this.accountType;
		}

		public String toString() {
			return this.displayName;
		}
	}

	enum SafeguardAccountType {
		ALWAYS ("All Account Types"),
		HC_ONLY ("Hardcore Only"),
		DISABLED ("Disabled");

		private final String displayName;

		SafeguardAccountType(String displayName) {
			this.displayName = displayName;
		}

		public String toString() {
			return this.displayName;
		}
	}
}

