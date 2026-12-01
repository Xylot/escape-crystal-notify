package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * The bosses marked {@code .safeguard(...)} in the candidate's region table, read by reflection, so the safeguard
 * scenarios cover each one without being written out per boss. Adding a safeguarded boss adds its scenarios,
 * which have no golden traces until they are recorded. Read from the candidate only: an older baseline may not
 * have safeguards in its table, and it is played on the same scenarios either way.
 */
final class Safeguards
{
	/** What a scenario needs to know about one safeguarded boss. */
	static final class Boss
	{
		/** As in its settings keys, such as "doom". */
		final String key;
		/** As in "displayDoomFixInfo". */
		final String name;
		final int lobbyChunk;
		/** A point in the encounter outside the lobby. */
		final int[] fight;
		final int entranceId;
		final boolean entranceIsNpc;
		final int entranceChunk;
		/** The ID the entrance despawns as, or -1 when it despawns as itself. */
		final int entranceDespawnId;
		final List<Integer> floorBossNpcs;
		final List<Integer> floorClearedObjects;

		private Boss(Object region)
		{
			Object safeguard = Snapshots.call(region, "getSafeguard");
			Object entrance = Snapshots.call(region, "getRegionEntrance");
			name = String.valueOf(Snapshots.call(safeguard, "getShortName"));
			key = Character.toLowerCase(name.charAt(0)) + name.substring(1);
			List<Integer> lobby = sorted(Snapshots.call(safeguard, "getLobbyChunkIds"));
			lobbyChunk = lobby.get(0);
			fight = fightPoint(sorted(Snapshots.call(region, "getEncounterRegionIdSet")), lobby);
			entranceId = ((int[]) Snapshots.call(entrance, "getEntranceIds"))[0];
			entranceIsNpc = String.valueOf(Snapshots.call(entrance, "getObjectType")).contains("NPC");
			entranceChunk = sorted(Snapshots.call(entrance, "getFoundInChunkIds")).get(0);
			entranceDespawnId = (Integer) Snapshots.call(entrance, "getDespawnId");
			floorBossNpcs = sorted(Snapshots.call(safeguard, "getFloorBossNpcIds"));
			floorClearedObjects = sorted(Snapshots.call(safeguard, "getFloorClearedObjectIds"));
		}
	}

	private static List<Boss> bosses;

	private Safeguards()
	{
	}

	static synchronized List<Boss> all()
	{
		if (bosses != null) return bosses;
		List<Boss> found = new ArrayList<>();
		Class<?> table = Suite.CANDIDATE.loadAny("com.escapecrystalnotify.location.regions.RegionDefinition");
		if (table == null) throw new IllegalStateException(Suite.CANDIDATE + " has no region table");
		for (Object region : table.getEnumConstants())
		{
			if (Snapshots.call(region, "getSafeguard") != null) found.add(new Boss(region));
		}
		if (found.isEmpty()) throw new IllegalStateException("The candidate's region table has no safeguarded boss");
		bosses = found;
		return bosses;
	}

	/** The centre of the first encounter region whose centre is not in the lobby, or of its first chunk that is not. */
	private static int[] fightPoint(List<Integer> regions, List<Integer> lobby)
	{
		for (int region : regions)
		{
			int[] centre = Catalog.regionCentre(region);
			if (!lobby.contains(chunkAt(centre))) return centre;
			for (int x = 0; x < 8; x++)
			{
				for (int y = 0; y < 8; y++)
				{
					int chunk = ((((region >> 8) << 3) + x) << 11) | (((region & 0xFF) << 3) + y);
					if (!lobby.contains(chunk)) return Catalog.chunkCentre(chunk);
				}
			}
		}
		throw new IllegalStateException("Every encounter region is lobby");
	}

	private static int chunkAt(int[] point)
	{
		return ((point[0] >> 3) << 11) | (point[1] >> 3);
	}

	private static List<Integer> sorted(Object ids)
	{
		return new ArrayList<>(new TreeSet<>((Collection<Integer>) ids));
	}
}
