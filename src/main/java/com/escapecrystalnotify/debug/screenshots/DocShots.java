package com.escapecrystalnotify.debug.screenshots;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.Crystal3dDisplayStyle;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.Crystal3dFillMode;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.ModelOverlayType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.OverlayDisplayType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.PlayerCircleDisplay;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.TestingAccountType;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.debug.screenshots.DocShot.Target;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * DELETE BEFORE MERGE. The pictures the doc screenshot sweep takes. Every shot starts from {@link #BASE_SETTINGS},
 * which switches every crystal display off and lets each show everywhere, then switches on only what it is about,
 * so no other display gets in the picture. A null value puts a setting back to its default, so the pictures show
 * what a new user sees rather than the settings of whoever runs the sweep.
 */
public final class DocShots
{
	/** The crystal states the shots can show. Times are fixed so every run draws the same text. */
	public static final Map<String, CrystalState> STATES;
	public static final Map<String, Object> BASE_SETTINGS;
	public static final List<DocShot> ALL;
	/**
	 * The inventory shots again, named equipment-*, for the crystal worn in the equipment tab. A separate run, as the
	 * tab has to be opened by hand and the crystal worn.
	 */
	public static final List<DocShot> EQUIPMENT;

	/** The active outline and circle are transparent by default; their shots use this so there is something to see. */
	private static final Color VISIBLE_ACTIVE = new Color(50, 205, 50, 255);
	/** Appearance and placement settings shown at their defaults. */
	private static final List<String> AT_DEFAULTS = List.of(
		"crystal3dActiveColor", "crystal3dInactiveColor", "crystal3dSize", "crystal3dHeight",
		"crystal3dAutomaticClearance", "crystal3dClearancePadding", "crystal3dSideOffset", "crystal3dForwardOffset",
		"crystal3dSideHeight", "crystal3dRightSize", "crystal3dLeftSize", "crystal3dLeftOffset",
		"crystal3dLeftForwardOffset", "crystal3dLeftHeight",
		"playerOutlineActiveColor", "playerOutlineInactiveColor", "playerOutlineWidth", "playerOutlineFeather",
		"playerCircleActiveColor", "playerCircleInactiveColor", "playerCircleWidth", "groundCircleGlow");

	static
	{
		CrystalState active = CrystalState.builder()
			.withPlayer(true)
			.active(true)
			.ringOfLifeActive(true)
			.leftClickTeleportEnabled(true)
			// Set to 3 ticks with all of them left, so the time left and the setting both read 2s, or 3 in ticks
			// (1.8 seconds, rounded).
			.inactivityTicks(3)
			.expectedServerInactivityTicks(0)
			.expectedTicksUntilTeleport(3)
			.build();
		Map<String, CrystalState> states = new LinkedHashMap<>();
		states.put("active", active);
		// For the M:SS shot only: 2 seconds would show as 0:02, which says little about the format.
		states.put("active-mmss", active.toBuilder().inactivityTicks(150).expectedTicksUntilTeleport(150).build());
		states.put("no-left-click", active.toBuilder().leftClickTeleportEnabled(false).build());
		states.put("tele", active.toBuilder().expectedServerInactivityTicks(3).expectedTicksUntilTeleport(0).build());
		states.put("inactive", active.toBuilder().active(false).build());
		states.put("missing", active.toBuilder().withPlayer(false).build());
		// For the 3D crystal's inactivity fill, which is full whenever all the time is left.
		states.put("half-left", active.toBuilder().inactivityTicks(150).expectedServerInactivityTicks(75)
			.expectedTicksUntilTeleport(75).build());
		STATES = Collections.unmodifiableMap(states);

		Map<String, Object> base = new LinkedHashMap<>();
		base.put("requireHardcoreAccountType", true);
		base.put("testingAccountTypeOverride", TestingAccountType.STANDARD_HARDCORE);
		base.put("displayEverywhere", true);
		base.put("showDebugOverlay", false);
		base.put("displayEntranceOverlay", false);
		base.put("notifyInactive", false);
		base.put("notifyMissing", false);
		base.put("notifyTimeUntilTeleportThreshold", 0);
		base.put("notifyNonLeftClickTeleport", false);
		base.put("enableTeleportNpc", false);

		base.put("enableOnScreenWidget", false);
		base.put("alwaysDisplayOnScreenWidget", true);
		base.put("onlyDisplayInactiveOnScreenWidget", false);
		base.put("displayDisabledLeftClickTeleportText", true);
		base.put("onScreenWidgetDisplayFormat", OverlayDisplayType.REMAINING_TIME);
		base.put("onScreenWidgetInactivityTimeFormat", InactivityTimeFormat.SECONDS);

		base.put("enableInfoBox", false);
		base.put("alwaysDisplayInfoBox", true);
		base.put("infoBoxDisplayFormat", OverlayDisplayType.REMAINING_TIME);
		base.put("infoBoxInactivityTimeFormat", InactivityTimeFormat.SECONDS);

		base.put("enableInventoryDisplay", false);
		base.put("alwaysDisplayInventory", true);
		base.put("inventoryDisplayFormat", OverlayDisplayType.REMAINING_TIME);
		base.put("inventoryTimeFormat", InactivityTimeFormat.SECONDS);
		base.put("inventoryOverlayType", ModelOverlayType.ITEM_FILL);
		base.put("enableNonHardcoreInventoryHighlight", false);

		base.put("enableCrystal3d", false);
		base.put("crystal3dDisplayEverywhere", true);
		base.put("crystal3dDisplayStyle", Crystal3dDisplayStyle.ABOVE_HEAD);
		base.put("crystal3dFillMode", Crystal3dFillMode.INACTIVITY_TIME);
		// Still, so every shot sees the crystal from the same side and the fill modes can be compared.
		base.put("crystal3dSpinSeconds", 0);
		base.put("crystal3dBobHeight", 0);

		base.put("enablePlayerOutline", false);
		base.put("alwaysDisplayPlayerOutline", true);
		base.put("enablePlayerCircle", false);
		base.put("alwaysDisplayPlayerCircle", true);
		base.put("playerCircleDisplay", PlayerCircleDisplay.CIRCLE_AND_CRYSTAL);
		AT_DEFAULTS.forEach(key -> base.put(key, null));
		BASE_SETTINGS = Collections.unmodifiableMap(base);

		List<DocShot> shots = new ArrayList<>();
		addInventory(shots);
		addWidget(shots);
		addInfoBox(shots);
		addCrystal3d(shots);
		addPlayer(shots);
		ALL = Collections.unmodifiableList(shots);

		List<DocShot> equipment = new ArrayList<>();
		addInventory(equipment);
		equipment.replaceAll(shot -> new DocShot(equipmentName(shot.getName()), equipmentName(shot.getGroup()),
			shot.getTarget(), shot.getSettings(), shot.getState()));
		EQUIPMENT = Collections.unmodifiableList(equipment);
	}

	private static String equipmentName(String inventoryName)
	{
		return "equipment-" + inventoryName.substring("inventory-".length());
	}

	private DocShots()
	{
	}

	private static void addInventory(List<DocShot> shots)
	{
		for (ModelOverlayType type : ModelOverlayType.values())
		{
			for (String state : List.of("active", "tele", "inactive"))
			{
				shots.add(shot("inventory-" + slug(type) + "-" + state, "inventory-" + slug(type), Target.CRYSTAL_ITEM, state,
					"enableInventoryDisplay", true, "inventoryOverlayType", type));
			}
		}
		// The base format and time format are already in the shots above.
		// Not CURRENT_SETTING: with all the time left it reads the same as the shots above.
		for (OverlayDisplayType format : List.of(OverlayDisplayType.DISABLED))
		{
			shots.add(shot("inventory-format-" + slug(format), "inventory-format", Target.CRYSTAL_ITEM, "active",
				"enableInventoryDisplay", true, "inventoryDisplayFormat", format));
		}
		for (InactivityTimeFormat format : otherThan(InactivityTimeFormat.SECONDS))
		{
			String state = format == InactivityTimeFormat.SECONDS_MMSS ? "active-mmss" : "active";
			shots.add(shot("inventory-time-" + slug(format), "inventory-time", Target.CRYSTAL_ITEM, state,
				"enableInventoryDisplay", true, "inventoryTimeFormat", format));
		}
		for (String state : List.of("active", "inactive"))
		{
			shots.add(shot("inventory-non-hardcore-" + state, "inventory-non-hardcore", Target.CRYSTAL_ITEM, state,
				"enableInventoryDisplay", true, "enableNonHardcoreInventoryHighlight", true,
				"testingAccountTypeOverride", TestingAccountType.NON_HARDCORE));
		}
	}

	private static void addWidget(List<DocShot> shots)
	{
		// No "missing": the widget looks the same as inactive.
		for (String state : List.of("active", "no-left-click", "tele", "inactive"))
		{
			shots.add(shot("widget-" + state, "widget", Target.WIDGET, state, "enableOnScreenWidget", true));
		}
		// Not CURRENT_SETTING: with all the time left it reads the same as the shots above.
		for (OverlayDisplayType format : List.of(OverlayDisplayType.DISABLED))
		{
			shots.add(shot("widget-format-" + slug(format), "widget-format", Target.WIDGET, "active",
				"enableOnScreenWidget", true, "onScreenWidgetDisplayFormat", format));
		}
	}

	private static void addInfoBox(List<DocShot> shots)
	{
		for (String state : List.of("active", "tele", "inactive", "missing"))
		{
			shots.add(shot("info-box-" + state, "info-box", Target.INFO_BOX, state, "enableInfoBox", true));
		}
		// Not CURRENT_SETTING: with all the time left it reads the same as the shots above.
		for (OverlayDisplayType format : List.of(OverlayDisplayType.DISABLED))
		{
			shots.add(shot("info-box-format-" + slug(format), "info-box-format", Target.INFO_BOX, "active",
				"enableInfoBox", true, "infoBoxDisplayFormat", format));
		}
	}

	private static void addCrystal3d(List<DocShot> shots)
	{
		for (Crystal3dDisplayStyle style : Crystal3dDisplayStyle.values())
		{
			for (String state : List.of("active", "inactive"))
			{
				shots.add(shot("crystal-3d-" + slug(style) + "-" + state, "crystal-3d-" + slug(style), Target.PLAYER, state,
					"enableCrystal3d", true, "crystal3dDisplayStyle", style));
			}
		}
		for (Crystal3dFillMode mode : Crystal3dFillMode.values())
		{
			String state = mode == Crystal3dFillMode.INACTIVITY_TIME ? "half-left" : "active";
			shots.add(shot("crystal-3d-fill-" + slug(mode), "crystal-3d-fill", Target.PLAYER, state,
				"enableCrystal3d", true, "crystal3dFillMode", mode));
		}
	}

	private static void addPlayer(List<DocShot> shots)
	{
		for (String state : List.of("active", "inactive"))
		{
			shots.add(shot("player-outline-" + state, "player-outline", Target.PLAYER, state, "enablePlayerOutline", true,
				"playerOutlineActiveColor", VISIBLE_ACTIVE));
		}
		for (PlayerCircleDisplay display : PlayerCircleDisplay.values())
		{
			for (String state : List.of("active", "inactive"))
			{
				shots.add(shot("player-circle-" + slug(display) + "-" + state, "player-circle-" + slug(display), Target.PLAYER,
					state, "enablePlayerCircle", true, "playerCircleDisplay", display, "playerCircleActiveColor", VISIBLE_ACTIVE));
			}
		}
	}

	/** Every setting these shots change, so the sweep can put each one back. */
	public static Set<String> touchedKeys(List<DocShot> shots)
	{
		Set<String> keys = new LinkedHashSet<>(BASE_SETTINGS.keySet());
		shots.forEach(shot -> keys.addAll(shot.getSettings().keySet()));
		return keys;
	}

	private static DocShot shot(String name, String group, Target target, String state, Object... keyValues)
	{
		if (!STATES.containsKey(state)) throw new IllegalArgumentException("No crystal state " + state);
		Map<String, Object> settings = new LinkedHashMap<>();
		for (int i = 0; i < keyValues.length; i += 2)
		{
			settings.put((String) keyValues[i], keyValues[i + 1]);
		}
		return new DocShot(name, group, target, Collections.unmodifiableMap(settings), state);
	}

	private static <E extends Enum<E>> List<E> otherThan(E skipped)
	{
		List<E> values = new ArrayList<>(java.util.EnumSet.allOf(skipped.getDeclaringClass()));
		values.remove(skipped);
		return values;
	}

	private static String slug(Enum<?> value)
	{
		return value.name().toLowerCase(Locale.ROOT).replace('_', '-');
	}
}
