package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Checks of the area table that the lookups in {@link AreaIndex} and the rest of the plugin rely on. The table is
 * written in the code, not by players, so it is checked here rather than while the plugin runs.
 */
public class AreaTableTest
{
	/**
	 * A group-hardcore-only area makes its regions safe for regular hardcore accounts, so one sharing a region with
	 * an area dangerous to every hardcore account must say where it is, or that area would count as safe too.
	 */
	@Test
	public void groupHardcoreOnlyAreasSharingARegionWithADangerousAreaHaveAnInstanceFloorRule()
	{
		for (AreaDefinition safe : SupportedAreas.definitions())
		{
			if (safe.getDeathType() != AreaDeathType.GROUP_HARDCORE_ONLY || safe.getInstancePlanes() != null) continue;
			for (AreaDefinition dangerous : SupportedAreas.definitions())
			{
				if (dangerous.getDeathType() != AreaDeathType.ALL_HARDCORE) continue;
				for (int regionId : safe.getRegionIds())
				{
					assertFalse(safe.getName() + " would make " + dangerous.getName() + " safe in region " + regionId,
						Arrays.stream(dangerous.getRegionIds()).anyMatch(id -> id == regionId));
				}
			}
		}
	}

	/** Each region has one floor rule, so two areas giving the same region different floors would lose one. */
	@Test
	public void noRegionHasTwoDifferentFloorRules()
	{
		Map<Integer, AreaDefinition> ruled = new HashMap<>();
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			for (Map.Entry<Integer, Integer> rule : area.getPlaneRules().entrySet())
			{
				AreaDefinition other = ruled.putIfAbsent(rule.getKey(), area);
				assertTrue(area.getName() + " and " + (other == null ? "" : other.getName()) + " give region "
					+ rule.getKey() + " different floors",
					other == null || other.getPlaneRules().get(rule.getKey()).equals(rule.getValue()));
			}
		}
	}

	/** {@link AreaIndex#chunkRequirements} keeps one chunk rule per region, so a second would be lost. */
	@Test
	public void noRegionHasTwoChunkRules()
	{
		Map<Integer, AreaDefinition> ruled = new HashMap<>();
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			for (int regionId : area.getRegionIds())
			{
				if (area.chunkRule(regionId) == null) continue;
				AreaDefinition other = ruled.putIfAbsent(regionId, area);
				assertNull(area.getName() + " and " + (other == null ? "" : other.getName()) + " both have a chunk rule for region "
					+ regionId, other);
			}
		}
	}

	/**
	 * Floor rules, excluded chunks and safe rules are looked up by region or chunk, whichever area is selected, so
	 * each must only cover regions no other area has, or it would apply to that area too.
	 */
	@Test
	public void regionWideRulesOnlyCoverTheirOwnArea()
	{
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			Set<Integer> ruled = new HashSet<>(area.getPlaneRules().keySet());
			for (int chunk : area.getExcludedChunkIds()) ruled.add(region(chunk));
			if (area.getSafeRule() != null) ruled.addAll(area.getRegionIdSet());
			for (AreaDefinition other : SupportedAreas.definitions())
			{
				if (other == area) continue;
				for (int regionId : ruled)
				{
					assertFalse(area.getName() + "'s floor, excluded chunk or safe rule in region " + regionId + " would also apply to "
						+ other.getName(), other.getRegionIdSet().contains(regionId));
				}
			}
		}
	}

	/** The side panel's spinner cannot start below the minimum, and below it a limit would never warn. */
	@Test
	public void everyDefaultCrystalLimitIsAtLeastTheMinimum()
	{
		for (AreaDefinition encounter : AreaIndex.ENCOUNTERS)
		{
			assertTrue(encounter.getName(), encounter.getDefaultLimitSeconds() >= CrystalLimits.MIN_SECONDS);
		}
	}

	/** The side panel lists bosses and raids by name. */
	@Test
	public void everyAreaHasItsOwnName()
	{
		assertUnique("name", SupportedAreas.definitions(), area -> List.of(area.getName()));
	}

	/** The side panel lists every boss and raid all the time, so none may be removed by a quest. */
	@Test
	public void noBossOrRaidEndsWithAQuest()
	{
		for (AreaDefinition encounter : AreaIndex.ENCOUNTERS) assertNull(encounter.getName(), encounter.getUntilQuest());
	}

	/**
	 * A safe rule takes the area out of the selected regions, but where only the entrance warns the entrance is
	 * warned about without them, so an area with a safe rule may not have such regions.
	 */
	@Test
	public void anAreaWithASafeRuleWarnsAcrossAllOfItsRegions()
	{
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			if (area.getSafeRule() == null || area.getEntrance() == null) continue;
			assertFalse(area.getName(), area.getEntrance().isSafe());
			assertFalse(area.getName(), area.getEntrance().isBossInstanced());
		}
	}

	/** {@code EntranceIndex.findEntrance} takes the first entrance with an ID, so no two may share one. */
	@Test
	public void noTwoEntrancesShareAnId()
	{
		assertUnique("entrance ID", entrances(), entrance -> boxed(entrance.getEntranceIds()));
	}

	/** Each ID an entrance despawns as or ends on names one entrance, and is not an entrance itself. */
	@Test
	public void despawnAndEndingIdsBelongToOneEntranceAndAreNoEntrances()
	{
		Function<EntranceDefinition, List<Integer>> despawn = entrance -> entrance.getDespawnId() == -1 ? List.of() : List.of(entrance.getDespawnId());
		Function<EntranceDefinition, List<Integer>> ending = entrance -> entrance.getEndingNpcId() == -1 ? List.of() : List.of(entrance.getEndingNpcId());
		assertUnique("despawn ID", entrances(), despawn);
		assertUnique("ending NPC ID", entrances(), ending);
		Set<Integer> entranceIds = new HashSet<>();
		entrances().forEach(entrance -> entranceIds.addAll(boxed(entrance.getEntranceIds())));
		for (EntranceDefinition entrance : entrances())
		{
			for (int id : despawn.apply(entrance)) assertFalse("Despawn ID " + id + " is an entrance", entranceIds.contains(id));
			for (int id : ending.apply(entrance)) assertFalse("Ending NPC " + id + " is an entrance", entranceIds.contains(id));
		}
	}

	/**
	 * The six-hour warning at an entrance names the boss whose lobby the player is in, and one floor flag serves
	 * every boss, so each safeguarded entrance must be in its own lobby and no two bosses may share a lobby or region.
	 */
	@Test
	public void eachSafeguardHasItsOwnLobbyAndRegions()
	{
		List<SafeguardDefinition> safeguards = AreaIndex.SAFEGUARDS;
		for (SafeguardDefinition boss : safeguards)
		{
			List<Integer> found = boss.getArea().getEntrance().getFoundInChunkIds();
			assertNotNull(boss + "'s entrance must have chunks", found);
			for (int chunk : found) assertTrue(boss + "'s entrance chunk " + chunk + " is outside its lobby", boss.isLobbyChunk(chunk));
		}
		assertUnique("lobby chunk", safeguards, boss -> new ArrayList<>(boss.getLobbyChunkIds()));
		assertUnique("encounter region", safeguards, boss -> new ArrayList<>(boss.getArea().getOwnRegionIdSet()));
	}

	@Test
	public void nightmareZoneIsOnlySafeOnTheFloorsItsDreamsAreBuiltOn()
	{
		assertFalse("King Black Dragon's lair", AreaIndex.isSafeForRegularHardcore(9033, 0));
		for (int plane = 1; plane < 4; plane++) assertTrue("floor " + plane, AreaIndex.isSafeForRegularHardcore(9033, plane));
	}

	@Test
	public void groupHardcoreOnlyAreasWithoutAFloorRuleAreSafeOnEveryFloor()
	{
		// The Inferno: region 9043, no other area.
		for (int plane = 0; plane < 4; plane++) assertTrue("floor " + plane, AreaIndex.isSafeForRegularHardcore(9043, plane));
	}

	private static List<EntranceDefinition> entrances()
	{
		List<EntranceDefinition> entrances = new ArrayList<>();
		for (AreaDefinition area : SupportedAreas.definitions()) if (area.getEntrance() != null) entrances.add(area.getEntrance());
		return entrances;
	}

	private static <T> void assertUnique(String what, List<T> items, Function<T, ? extends List<?>> values)
	{
		Map<Object, T> seen = new HashMap<>();
		for (T item : items)
		{
			for (Object value : values.apply(item))
			{
				T other = seen.putIfAbsent(value, item);
				assertTrue(item + " and " + other + " share the " + what + " " + value, other == null || other == item);
			}
		}
	}

	private static List<Integer> boxed(int[] ids)
	{
		return Arrays.stream(ids).boxed().collect(java.util.stream.Collectors.toList());
	}

	private static int region(int chunk)
	{
		return ((chunk >> 14) << 8) | ((chunk & 2047) >> 3);
	}
}
