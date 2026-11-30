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
		Map.entry("EscapeCrystalNotifyRegionEntranceSixHourOverlay", "SixHourEntranceOverlay"),
		Map.entry("EscapeCrystalNotifyTestingOverlay", "DebugOverlay"));

	/** Overlays whose drawing changed on purpose and is not compared. */
	static final java.util.Set<String> UNCOMPARED_RENDERS = java.util.Set.of("DebugOverlay");

	private Roles()
	{
	}

	static String overlay(Object overlay)
	{
		String name = overlay.getClass().getSimpleName();
		return OVERLAYS.getOrDefault(name, name);
	}
}
