package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

/** An encounter and its entrance share one table entry, each with its own regions and chunk rule. */
public class EntranceAreaTest
{
	/** Bosses on a regular hardcore account, for which only the regions dangerous to every hardcore account count. */
	private static final AreaSelection BOSSES = new AreaSelection(Set.of(AreaType.BOSSES), false,
		HardcoreType.STANDARD_HARDCORE, Set.of());

	@Test
	public void aChunkRuleCoversOnlyItsOwnArea()
	{
		Map<Integer, List<Integer>> chunks = AreaIndex.chunkRequirements(BOSSES);
		assertEquals(List.of(561533, 561534, 563581, 563582, 565630, 567678), chunks.get(8751));
		assertFalse(chunks.containsKey(9007));
		assertFalse(chunks.containsKey(9008));
		assertTrue(AreaIndex.regionIds(BOSSES).containsAll(List.of(9007, 9008, 8751)));
	}

	@Test
	public void aSafeEntranceAreaOnlyWarnsAtTheEntrance()
	{
		List<Integer> warning = AreaIndex.regionIds(BOSSES);
		Set<Integer> entranceOnly = AreaIndex.entranceOnlyRegionIds(BOSSES);
		assertTrue(warning.contains(12682));
		assertFalse(warning.contains(12582));
		assertTrue(entranceOnly.contains(12582));
		assertFalse(entranceOnly.contains(12682));
	}

	@Test
	public void theEncounterRegionsLeaveOutTheEntrance()
	{
		assertEquals(Set.of(8291), SupportedAreas.BOSS_THE_LEVIATHAN.definition().getEncounterRegionIdSet());
		assertEquals(Set.of(8291, 8292), SupportedAreas.BOSS_THE_LEVIATHAN.definition().getRegionIdSet());
	}

	@Test
	public void everyEntranceChunkRuleIsInsideTheEntranceRegions()
	{
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			EntranceDefinition entrance = area.getEntrance();
			if (entrance == null || entrance.getWarnChunkIds() == null) continue;
			assertTrue(area.getKey() + " has warn chunks but no entrance regions", entrance.getRegionIds().length > 0);
			for (int chunk : entrance.getWarnChunkIds())
			{
				int regionId = ((chunk >> 11) >> 3) << 8 | ((chunk & 2047) >> 3);
				assertTrue(area.getKey() + " chunk " + chunk + " is in region " + regionId,
					Arrays.stream(entrance.getRegionIds()).anyMatch(id -> id == regionId));
			}
		}
	}
}
