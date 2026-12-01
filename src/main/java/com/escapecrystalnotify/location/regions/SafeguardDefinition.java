package com.escapecrystalnotify.location.regions;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A boss with a logout safeguard and six-hour warning, written on its region table entry with
 * {@code .safeguard(...)}. Its entrance is treated as one where logging out could hit the logout bug.
 * The lobby is where the notice panel and six-hour warning show; logout is blocked in the encounter outside it.
 * Its notices are the same for every boss apart from the name, which {@link #fill} puts in, and its settings
 * are read by {@code SafeguardSettings} under keys from its name.
 */
public final class SafeguardDefinition
{
	// ---- The notices, filled in with the boss's name by fill() ----
	private static final String BUG_HEADER = "WARNING: {NAME} BUG";
	private static final String FIXED_HEADER = "{NAME} BUG FIXED";
	private static final String FIX_INFO = "{The Full Name} logout bug has been fixed. Safeguards are now disabled by default and remain available as an optional setting.";
	private static final String INSTRUCTION = "Navigate to the '{Name} Safeguards' section in the 'Escape Crystal Notify' settings to enable left-click logout prevention and/or hide this panel";
	private static final String FIX_TARGET = "{Name} logout bug";
	private static final String BETWEEN_FLOORS_NOTE = "Left-Click enabled between floors";

	/** The name used in menus, notices and the settings section, such as "Doom". */
	private final String shortName;
	/** The region table entry this safeguard is written on; set while the table is built. */
	private RegionDefinition region;
	/** The regions of the encounter itself, without its entrance's. */
	private Set<Integer> encounterRegionIds = Set.of();
	private Set<Integer> lobbyChunkIds = Set.of();
	/** NPCs whose spawn starts a floor, for bosses whose logout is safe again once a floor is cleared. */
	private Set<Integer> floorBossNpcIds = Set.of();
	/** Objects whose spawn means the current floor is cleared. */
	private Set<Integer> floorClearedObjectIds = Set.of();

	private SafeguardDefinition(String shortName)
	{
		this.shortName = shortName;
	}

	/**
	 * A safeguard whose settings section and notices use this name. It becomes part of the settings' keys and the
	 * generated config's method names ({@code doomSixHourMode()}), so it must be one word: a capital letter, then
	 * letters and digits.
	 */
	public static SafeguardDefinition safeguard(String shortName)
	{
		if (!shortName.matches("[A-Z][A-Za-z0-9]*"))
		{
			throw new IllegalArgumentException("A safeguard's short name must be one capitalised word, not '" + shortName + "'");
		}
		return new SafeguardDefinition(shortName);
	}

	/** The chunks of the lobby, where the notice shows and logout is never blocked. */
	public SafeguardDefinition lobby(Integer... chunkIds)
	{
		this.lobbyChunkIds = Set.of(chunkIds);
		return this;
	}

	/**
	 * Logout is safe again once a floor has no boss left: a floor starts when one of the boss NPCs spawns,
	 * and is cleared when one of the objects spawns.
	 */
	public SafeguardDefinition unblockedBetweenFloors(int[] bossNpcIds, int... clearedObjectIds)
	{
		this.floorBossNpcIds = ids(bossNpcIds);
		this.floorClearedObjectIds = ids(clearedObjectIds);
		return this;
	}

	/** Ties the safeguard to the entry it is written on. Called once, by the entry's constructor. */
	void attach(RegionDefinition region, int[] encounterRegionIds)
	{
		this.region = region;
		this.encounterRegionIds = ids(encounterRegionIds);
	}

	private static Set<Integer> ids(int[] ids)
	{
		return Arrays.stream(ids).boxed().collect(Collectors.toUnmodifiableSet());
	}

	/** Every safeguarded boss, in region table order. */
	public static List<SafeguardDefinition> all()
	{
		return RegionIndex.SAFEGUARDS;
	}

	public RegionDefinition getRegion() { return region; }
	public String getShortName() { return shortName; }
	public Set<Integer> getLobbyChunkIds() { return lobbyChunkIds; }
	public boolean isLobbyChunk(int chunkId) { return lobbyChunkIds.contains(chunkId); }
	/** True for a region of the encounter, lobby included, but not the entrance's own regions. */
	public boolean isRegion(int regionId) { return encounterRegionIds.contains(regionId); }
	public boolean hasFloors() { return !floorBossNpcIds.isEmpty(); }
	public Set<Integer> getFloorBossNpcIds() { return floorBossNpcIds; }
	public Set<Integer> getFloorClearedObjectIds() { return floorClearedObjectIds; }
	public boolean isFloorBoss(int npcId) { return floorBossNpcIds.contains(npcId); }
	public boolean clearsFloor(int objectId) { return floorClearedObjectIds.contains(objectId); }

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
		String fullName = region.getRegionName();
		return template
			.replace("{Name}", shortName)
			.replace("{name}", Character.toLowerCase(shortName.charAt(0)) + shortName.substring(1))
			.replace("{NAME}", shortName.toUpperCase())
			.replace("{The Full Name}", fullName.startsWith("The ") ? fullName : "The " + fullName);
	}

	@Override
	public String toString() { return shortName; }
}
