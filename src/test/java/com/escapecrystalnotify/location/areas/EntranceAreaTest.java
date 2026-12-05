package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.testing.Tiles;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import java.util.Arrays;

import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.*;

/** An encounter and its entrance share one table entry, each with its own regions and chunk rule. */
public class EntranceAreaTest
{
	/** Bosses on a regular hardcore account, for which only the regions dangerous to every hardcore account count. */
	private static final AreaSelection BOSSES = new AreaSelection(Set.of(AreaType.BOSS), false,
		HardcoreType.STANDARD_HARDCORE, Set.of());

	@Test
	public void aChunkRuleCoversOnlyItsOwnArea()
	{
		AreaDefinition zulrah = SupportedAreas.BOSS_ZULRAH.definition();
		assertEquals(Set.of(561533, 561534, 563581, 563582, 565630, 567678), zulrah.chunkRule(8751));
		assertNull(zulrah.chunkRule(9007));
		assertNull(zulrah.chunkRule(9008));
		assertEquals(AreaResult.DANGEROUS, Places.result(9007, BOSSES));
		assertEquals(AreaResult.DANGEROUS, Places.result(9008, BOSSES));
		assertEquals("Outside the boat's chunks", AreaResult.NONE, Places.result(8751, BOSSES));
		Place boat = Places.at(new WorldPoint(274 * 8 + 4, 381 * 8 + 4, 0));
		assertEquals(AreaResult.DANGEROUS, AreaTable.supported().getAreas().match(boat, id -> 0, BOSSES, rule -> false).getResult());
	}

	@Test
	public void anEntranceWhereOnlyItWarnsOnlyWarnsAtTheEntrance()
	{
		assertEquals(AreaResult.DANGEROUS, Places.result(12682, BOSSES));
		assertEquals(AreaResult.ENTRANCE, Places.result(12582, BOSSES));
	}

	@Test
	public void theEncounterRegionsLeaveOutTheEntrance()
	{
		assertEquals(Set.of(8291), SupportedAreas.BOSS_THE_LEVIATHAN.definition().getOwnRegionIdSet());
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
				int regionId = Tiles.regionOfChunk(chunk);
				assertTrue(area.getKey() + " chunk " + chunk + " is in region " + regionId,
					Arrays.stream(entrance.getRegionIds()).anyMatch(id -> id == regionId));
			}
		}
	}
}
