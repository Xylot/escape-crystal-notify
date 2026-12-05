package com.escapecrystalnotify.differential;

import java.util.Map;

/** One name for each part that the two versions call differently, so their outputs line up. */
final class Roles
{
	private static final Map<String, String> OVERLAYS = Map.ofEntries(
		Map.entry("EscapeCrystalNotifyOverlayActive", "ActiveCrystalOverlay"),
		Map.entry("EscapeCrystalNotifyOverlayInactive", "InactiveCrystalOverlay"),
		Map.entry("EscapeCrystalNotifyInventoryOverlay", "InventoryOverlay"),
		Map.entry("EscapeCrystalNotifyPlayerOutlineOverlay", "PlayerOutlineOverlay"),
		Map.entry("EscapeCrystalNotifyTeleportNpcOverlay", "TeleportNpcOverlay"),
		Map.entry("EscapeCrystalNotifyTextOverlayPanel", "SafeguardPanel"),
		Map.entry("EscapeCrystalNotifyTeleportDisabledPanel", "TeleportDisabledPanel"),
		Map.entry("EscapeCrystalNotifyRegionEntranceOverlay", "EntranceOverlay"),
		// Both entrance overlays share a role: the six-hour drawing moved into the entrance overlay. Overlays that
		// share a role are drawn onto one canvas, in registration order, and registering either registers the role.
		Map.entry("EscapeCrystalNotifyRegionEntranceSixHourOverlay", "EntranceOverlay"),
		Map.entry("SixHourEntranceOverlay", "EntranceOverlay"),
		Map.entry("EscapeCrystalNotifyTestingOverlay", "DebugOverlay"));

	/** Overlays whose drawing changed on purpose and is not compared. */
	static final java.util.Set<String> UNCOMPARED_RENDERS = java.util.Set.of("DebugOverlay");

	private Roles()
	{
	}

	/**
	 * A class's name without the old "EscapeCrystalNotify" prefix, so the same place in both versions reads the
	 * same: EscapeCrystalNotifyCrystal3d and Crystal3d are both Crystal3d. Overlays use their role names.
	 */
	static String plainName(String simpleName)
	{
		String outer = simpleName.contains("$") ? simpleName.substring(0, simpleName.indexOf('$')) : simpleName;
		String inner = simpleName.substring(outer.length());
		if (OVERLAYS.containsKey(outer)) return OVERLAYS.get(outer) + inner;
		if (outer.startsWith("EscapeCrystalNotify") && !outer.equals("EscapeCrystalNotifyPlugin")
			&& !outer.equals("EscapeCrystalNotifyConfig"))
		{
			return outer.substring("EscapeCrystalNotify".length()) + inner;
		}
		return simpleName;
	}

	static String overlay(Object overlay)
	{
		String name = overlay.getClass().getSimpleName();
		return OVERLAYS.getOrDefault(name, name);
	}
}
