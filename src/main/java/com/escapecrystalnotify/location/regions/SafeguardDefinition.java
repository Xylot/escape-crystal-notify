package com.escapecrystalnotify.location.regions;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A boss with a logout safeguard and six-hour warning, written on its region table entry with
 * {@code .safeguard(...)}. Its entrance is treated as one where logging out could hit the logout bug.
 * The lobby is where the notice panel and six-hour warning show; logout is blocked in the encounter outside it.
 */
public final class SafeguardDefinition
{
	/** The name used in menus, notices and the settings section, such as "Doom". */
	private final String shortName;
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

	private static Set<Integer> ids(int[] ids)
	{
		return Arrays.stream(ids).boxed().collect(Collectors.toUnmodifiableSet());
	}

	public String getShortName() { return shortName; }
	public Set<Integer> getLobbyChunkIds() { return lobbyChunkIds; }
	public boolean hasFloors() { return !floorBossNpcIds.isEmpty(); }
	public Set<Integer> getFloorBossNpcIds() { return floorBossNpcIds; }
	public Set<Integer> getFloorClearedObjectIds() { return floorClearedObjectIds; }
	public boolean isFloorBoss(int npcId) { return floorBossNpcIds.contains(npcId); }
	public boolean clearsFloor(int objectId) { return floorClearedObjectIds.contains(objectId); }
}
