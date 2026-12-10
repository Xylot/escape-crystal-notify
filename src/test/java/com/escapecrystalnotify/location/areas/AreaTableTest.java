package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.testing.Tiles;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.escapecrystalnotify.testing.Reads;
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
	 * Where an area dangerous to every hardcore account shares a region with one that can be safe, the dangerous one
	 * wins wherever both apply. So the two must be told apart by their instance floors, floors or chunks, or the
	 * safe one would never be safe there, as Nightmare Zone's dreams would warn as the King Black Dragon's lair.
	 */
	@Test
	public void areasThatCanBeSafeAreToldApartFromDangerousOnesInTheirRegions()
	{
		for (AreaDefinition safe : SupportedAreas.definitions())
		{
			if (safe.getDeathType() != AreaDeathType.GROUP_HARDCORE_ONLY && safe.getSafeRule() == null) continue;
			for (AreaDefinition dangerous : SupportedAreas.definitions())
			{
				if (dangerous == safe || dangerous.getDeathType() != AreaDeathType.ALL_HARDCORE || dangerous.getSafeRule() != null) continue;
				for (int regionId : canBeSafeIn(safe))
				{
					if (!dangerous.getRegionIdSet().contains(regionId)) continue;
					assertTrue(dangerous.getName() + " would make " + safe.getName() + " dangerous in region " + regionId,
						toldApart(safe, dangerous, regionId));
				}
			}
		}
	}

	/**
	 * The regions where the area can be safe: all of them with a safe rule, otherwise only its own, as a
	 * group-hardcore-only area is never safe in its entrance's regions.
	 */
	private static Set<Integer> canBeSafeIn(AreaDefinition area)
	{
		return area.getSafeRule() != null ? area.getRegionIdSet() : area.getOwnRegionIdSet();
	}

	/** True when no place in this region is in both areas: their instance floors, floors or chunks never meet. */
	private static boolean toldApart(AreaDefinition a, AreaDefinition b, int regionId)
	{
		Set<Integer> aFloors = a.getInstancePlanes(), bFloors = b.getInstancePlanes();
		if (aFloors != null && bFloors != null && aFloors.stream().noneMatch(bFloors::contains)) return true;
		Integer aPlane = a.getPlaneRules().get(regionId), bPlane = b.getPlaneRules().get(regionId);
		if (aPlane != null && bPlane != null && !aPlane.equals(bPlane)) return true;
		Set<Integer> aChunks = a.chunkRule(regionId), bChunks = b.chunkRule(regionId);
		return aChunks != null && bChunks != null && aChunks.stream().noneMatch(bChunks::contains);
	}

	/** Excluded chunks and floor rules only apply to their own area, so each must be in one of its regions. */
	@Test
	public void excludedChunksAndFloorRulesAreInsideTheirArea()
	{
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			for (int chunk : area.getExcludedChunkIds())
			{
				assertTrue(area.getName() + " excludes chunk " + chunk + " outside its regions",
					area.getOwnRegionIdSet().contains(Tiles.regionOfChunk(chunk)));
			}
			for (int regionId : area.getPlaneRules().keySet())
			{
				assertTrue(area.getName() + " has a floor rule for region " + regionId + " outside its regions",
					area.getRegionIdSet().contains(regionId));
			}
		}
	}

	/** A region is either the area's or its entrance's: the two parts warn differently. */
	@Test
	public void noRegionIsBothAnAreasAndItsEntrances()
	{
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			for (int regionId : area.getEntranceRegionIdSet())
			{
				assertFalse(area.getName() + " lists region " + regionId + " for both the area and its entrance",
					area.getOwnRegionIdSet().contains(regionId));
			}
		}
	}

	/** The six-hour warning is shown at an entrance, so a safeguarded boss needs one. */
	@Test
	public void areasThatRelyOnTheirEntranceHaveOne()
	{
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			if (area.getSafeguard() != null) assertNotNull(area.getName() + " has a safeguard", area.getEntrance());
		}
	}

	/** The side panel's spinner cannot start below the minimum, and below it a limit would never warn. */
	@Test
	public void everyDefaultCrystalLimitIsAtLeastTheMinimum()
	{
		for (AreaDefinition encounter : AreaTable.supported().getAreas().getEncounters())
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

	/** {@code EntranceIndex#findEntrance} takes the first entrance with an ID, so no two may share one. */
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
		List<SafeguardDefinition> safeguards = SafeguardDefinition.all();
		for (SafeguardDefinition boss : safeguards)
		{
			List<Integer> found = boss.getArea().getEntrance().getFoundInChunkIds();
			assertNotNull(boss + "'s entrance must have chunks", found);
			for (int chunk : found) assertTrue(boss + "'s entrance chunk " + chunk + " is outside its lobby", boss.isLobbyChunk(chunk));
		}
		for (SafeguardDefinition boss : safeguards)
		{
			for (int chunk : boss.getLobbyChunkIds())
			{
				assertNotNull(boss + "'s lobby chunk " + chunk + " is outside its area",
					boss.getArea().partAt(new Place(Tiles.regionOfChunk(chunk), chunk, 0, 0, false), id -> 0));
			}
		}
		assertUnique("lobby chunk", safeguards, boss -> new ArrayList<>(boss.getLobbyChunkIds()));
		assertUnique("encounter region", safeguards, boss -> new ArrayList<>(boss.getArea().getOwnRegionIdSet()));
	}

	/** A regular hardcore account, with group-hardcore-only areas safe for it. */
	private static final AreaSelection REGULAR = new AreaSelection(Set.of(AreaType.values()), false,
		HardcoreType.STANDARD_HARDCORE, Set.of(), true);

	@Test
	public void nightmareZoneIsOnlySafeOnTheFloorsItsDreamsAreBuiltOn()
	{
		Place lair = Places.place(9033);
		assertEquals("King Black Dragon's lair", AreaResult.DANGEROUS, AreaTable.supported().getAreas().match(lair, id -> 0, REGULAR, rule -> false).getResult());
		for (int plane = 1; plane < 4; plane++)
		{
			Place dream = new Place(9033, lair.getChunkId(), 0, plane, true);
			assertEquals("floor " + plane, AreaResult.SAFE, AreaTable.supported().getAreas().match(dream, id -> 0, REGULAR, rule -> false).getResult());
		}
	}

	@Test
	public void groupHardcoreOnlyAreasWithoutAFloorRuleAreSafeOnEveryFloor()
	{
		// The Inferno: region 9043, no other area.
		Place inferno = Places.place(9043);
		for (int plane = 0; plane < 4; plane++)
		{
			Place place = new Place(9043, inferno.getChunkId(), 0, plane, true);
			assertEquals("floor " + plane, AreaResult.SAFE, AreaTable.supported().getAreas().match(place, id -> 0, REGULAR, rule -> false).getResult());
		}
	}

	/**
	 * The Fight Caves and the Inferno are safe for a regular hardcore account, but Mor Ul Rek around their entrances
	 * is not made safe by them: it is a dungeon, dangerous for every hardcore account while dungeons are selected.
	 */
	@Test
	public void morUlRekIsADungeonNotMadeSafeByItsCaves()
	{
		AreaSelection noDungeons = new AreaSelection(Set.of(AreaType.BOSS, AreaType.RAID, AreaType.MINIGAME), false,
			HardcoreType.STANDARD_HARDCORE, Set.of(), true);
		AreaSelection group = new AreaSelection(Set.of(AreaType.values()), false, HardcoreType.GROUP_HARDCORE, Set.of(), true);
		assertEquals("Fight Caves", AreaResult.SAFE, AreaTable.supported().getAreas().match(Places.place(9551), id -> 0, REGULAR, rule -> false).getResult());
		assertEquals("Inferno", AreaResult.SAFE, AreaTable.supported().getAreas().match(Places.place(9043), id -> 0, REGULAR, rule -> false).getResult());
		for (int regionId : new int[] {9552, 9807, 9808, 10063, 10064})
		{
			Place city = Places.place(regionId);
			assertEquals("region " + regionId, AreaResult.DANGEROUS, AreaTable.supported().getAreas().match(city, id -> 0, REGULAR, rule -> false).getResult());
			assertEquals("region " + regionId + " with dungeons off", AreaResult.NONE,
				AreaTable.supported().getAreas().match(city, id -> 0, noDungeons, rule -> false).getResult());
			assertEquals("region " + regionId + " for a group hardcore", AreaResult.DANGEROUS,
				AreaTable.supported().getAreas().match(city, id -> 0, group, rule -> false).getResult());
		}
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

	/** Abyssal Sire's and Cerberus's entrances only count while the player is in the region the entrance is in. */
	@Test
	public void sireAndCerberusEntrancesOnlyCountInTheirOwnRegion()
	{
		assertEquals(Set.of(12106), SupportedAreas.BOSS_ABYSSAL_SIRE.definition().getEntrance().getConditions().getRegions());
		assertEquals(Set.of(5139), SupportedAreas.BOSS_CERBERUS.definition().getEntrance().getConditions().getRegions());
	}

	/** Skotizo's altar is only its entrance while the player carries a full dark totem, the item that starts the fight. */
	@Test
	public void skotizosAltarOnlyCountsWithAFullDarkTotem()
	{
		AreaDefinition skotizo = SupportedAreas.BOSS_SKOTIZO.definition();
		EntranceDefinition altar = skotizo.getEntrance();
		assertArrayEquals(new int[]{net.runelite.api.gameval.ObjectID.CATA_ALTAR}, altar.getEntranceIds());
		assertEquals(Set.of(net.runelite.api.gameval.ItemID.CATA_TOTEM), altar.getConditions().getCarriedItems());
		Place catacombs = Places.place(6557);
		assertFalse(altar.getConditions().holdAt(catacombs, Reads.carrying(item -> false)));
		assertFalse("Only part of the totem", altar.getConditions().holdAt(catacombs,
			Reads.carrying(item -> item == net.runelite.api.gameval.ItemID.CATA_TOTEM1)));
		assertTrue(altar.getConditions().holdAt(catacombs, Reads.carrying(item -> item == net.runelite.api.gameval.ItemID.CATA_TOTEM)));
		assertTrue("With an entrance, Skotizo's crystal limit can be set", skotizo.hasCrystalLimit());
	}

	/**
	 * The table lists every varbit and item a rule checks, with the areas that check it: entrance varbits, safe rule
	 * varbits and entrance items alike. The debug panel shows them with their values.
	 */
	@Test
	public void theTableTracksEveryVarbitAndItemTheRulesCheck()
	{
		AreaTable table = AreaTable.supported();
		assertEquals(Set.of("The Hueycoatl"), table.getTrackedVarbits().get(net.runelite.api.gameval.VarbitID.HUEY_IN_AREA));
		assertEquals(Set.of("Zulrah"), table.getTrackedVarbits().get(net.runelite.api.gameval.VarbitID.ZULRAH_REVIVE));
		assertEquals(Set.of("Chambers of Xeric"), table.getTrackedVarbits().get(net.runelite.api.gameval.VarbitID.RAIDS_TIMER));
		assertEquals(Map.of(net.runelite.api.gameval.ItemID.CATA_TOTEM, Set.of("Skotizo")), table.getTrackedItems());
	}

	/** The totem is used up to start the fight, so Skotizo's room counts without it: only the altar needs it. */
	@Test
	public void skotizosRoomCountsWithoutTheTotem()
	{
		AreaDefinition skotizo = SupportedAreas.BOSS_SKOTIZO.definition();
		assertTrue(skotizo.getConditions().getCarriedItems().isEmpty());
		assertEquals(AreaDefinition.Part.OWN, skotizo.partAt(Places.place(9048), id -> 0));
	}
}
