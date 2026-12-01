package com.escapecrystalnotify.safeguard;

import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.SafeguardDefinition;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A boss with a logout safeguard and six-hour warning: one for each region table entry written with
 * {@code .safeguard(...)}, which gives its name, lobby and floors. This adds the wording of its notices, which is
 * the same for every boss apart from the name. Its settings are read by {@link SafeguardSettings} under keys
 * from its name.
 */
public final class SafeguardBoss
{
	// ---- The notices, filled in with the boss's name by fill() ----
	private static final String BUG_HEADER = "WARNING: {NAME} BUG";
	private static final String FIXED_HEADER = "{NAME} BUG FIXED";
	private static final String FIX_INFO = "{The Full Name} logout bug has been fixed. Safeguards are now disabled by default and remain available as an optional setting.";
	private static final String INSTRUCTION = "Navigate to the '{Name} Safeguards' section in the 'Escape Crystal Notify' settings to enable left-click logout prevention and/or hide this panel";
	private static final String FIX_TARGET = "{Name} logout bug";
	private static final String BETWEEN_FLOORS_NOTE = "Left-Click enabled between floors";
	private static final List<SafeguardBoss> ALL = Arrays.stream(RegionDefinition.values())
		.filter(region -> region.getSafeguard() != null)
		.map(SafeguardBoss::new)
		.collect(Collectors.toUnmodifiableList());

	private final RegionDefinition region;
	private final SafeguardDefinition safeguard;
	/** The regions of the encounter itself. */
	private final Set<Integer> regionIds;

	private SafeguardBoss(RegionDefinition region)
	{
		this.region = region;
		this.safeguard = region.getSafeguard();
		this.regionIds = region.getEncounterRegionIdSet();
	}

	/** Every safeguarded boss, in region table order. */
	public static List<SafeguardBoss> all()
	{
		return ALL;
	}

	/** The safeguarded boss of this region table entry. */
	public static SafeguardBoss of(RegionDefinition region)
	{
		for (SafeguardBoss boss : ALL)
		{
			if (boss.region == region) return boss;
		}
		throw new IllegalArgumentException(region + " has no .safeguard(...) in the region table");
	}

	/** The boss whose lobby the player is in, or null. The lobbies never overlap. */
	public static SafeguardBoss atLobby(LocationMonitor location)
	{
		for (SafeguardBoss boss : ALL)
		{
			if (boss.isAtLobby(location)) return boss;
		}
		return null;
	}

	/** The boss whose encounter the player is in, lobby included, or null. */
	public static SafeguardBoss atRegion(LocationMonitor location)
	{
		for (SafeguardBoss boss : ALL)
		{
			if (boss.isAtRegion(location)) return boss;
		}
		return null;
	}

	public RegionDefinition getRegion() { return region; }
	public boolean isAtLobby(LocationMonitor location) { return safeguard.getLobbyChunkIds().contains(location.getCurrentChunkId()); }
	public boolean isAtRegion(LocationMonitor location) { return isRegion(location.getCurrentRegionId()); }
	public boolean isRegion(int regionId) { return regionIds.contains(regionId); }
	public Set<Integer> getLobbyChunkIds() { return safeguard.getLobbyChunkIds(); }
	/** True for a boss whose logout is safe again once a floor has no boss left. */
	public boolean hasFloors() { return safeguard.hasFloors(); }
	public boolean isFloorBoss(int npcId) { return safeguard.isFloorBoss(npcId); }
	public boolean clearsFloor(int objectId) { return safeguard.clearsFloor(objectId); }

	/** The name used in menus, notices and the settings section, such as "Doom". */
	public String getShortName() { return safeguard.getShortName(); }

	/** The target of this boss's "Confirm fix" menu entry. */
	public String getFixTarget() { return fill(FIX_TARGET); }
	public String getBugHeader() { return fill(BUG_HEADER); }
	public String getFixedHeader() { return fill(FIXED_HEADER); }
	public String getFixInfoText() { return fill(FIX_INFO); }
	public String getInstructionText() { return fill(INSTRUCTION); }
	/** Extra protected-status line for bosses whose logout is unblocked between floors, or null. */
	public String getProtectedNote() { return hasFloors() ? BETWEEN_FLOORS_NOTE : null; }

	/**
	 * Fills in a template with this boss's name. For Doom: {@code {Name}} is "Doom", {@code {name}} is "doom",
	 * {@code {NAME}} is "DOOM", and {@code {The Full Name}} is "The Doom of Mokhaiotl" (Leviathan's region name
	 * already starts with "The").
	 */
	public String fill(String template)
	{
		String name = getShortName();
		String fullName = region.getRegionName();
		return template
			.replace("{Name}", name)
			.replace("{name}", Character.toLowerCase(name.charAt(0)) + name.substring(1))
			.replace("{NAME}", name.toUpperCase())
			.replace("{The Full Name}", fullName.startsWith("The ") ? fullName : "The " + fullName);
	}

	@Override
	public String toString() { return getShortName(); }
}
