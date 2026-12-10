package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.escapecrystalnotify.testing.Reads;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

/** Each list rule of an area, entrance or safeguard can be given in several calls, each adding to the last. */
public class AreaBuilderTest
{
	@Test
	public void anAreasListRulesAddUp()
	{
		AreaDefinition area = AreaBuilder.dungeon("Split").regions(12441).regions(12442)
			.warnsInChunks(787600).warnsInChunks(787601)
			.excludeChunks(787666).excludeChunks(787667)
			.build("SPLIT", null, null);
		assertArrayEquals(new int[]{12441, 12442}, area.getRegionIds());
		assertEquals(Set.of(787600, 787601), area.chunkRule(12441));
		assertEquals(Set.of(787666, 787667), area.getExcludedChunkIds());
	}

	@Test
	public void floorRulesAddUpAndCanDifferByRegion()
	{
		AreaDefinition area = AreaBuilder.boss("Floors").regions(1, 2, 3).onPlane(0, 1).onPlane(2, 2)
			.build("FLOORS", null, null);
		assertEquals(Map.of(1, 0, 2, 2), area.getPlaneRules());

		AreaDefinition whole = AreaBuilder.boss("Whole").onPlane(1).regions(4).regions(5).build("WHOLE", null, null);
		assertEquals("A rule for the whole area covers regions given after it", Map.of(4, 1, 5, 1), whole.getPlaneRules());
	}

	@Test
	public void instanceFloorsAddUp()
	{
		AreaDefinition area = AreaBuilder.minigame("Dreams").regions(1).onInstancePlanes(1)
			.onInstancePlanes(2, 3).build("DREAMS", null, null);
		assertEquals(Set.of(1, 2, 3), area.getInstancePlanes());
	}

	@Test
	public void itemRulesAddUpOnAreasAndEntrances()
	{
		AreaDefinition area = AreaBuilder.boss("Altar").regions(1).whenCarrying(100).whenCarrying(101).build("ALTAR", null, null);
		assertEquals(Set.of(100, 101), area.getConditions().getCarriedItems());
		Place inside = new Place(1, 0, 0, 0, false);
		assertNull("Without the items", area.partAt(inside, id -> 0));
		assertEquals(AreaDefinition.Part.OWN, area.partAt(inside, Reads.carrying(item -> true)));

		EntranceDefinition entrance = EntranceDefinition.object(10).whenCarrying(100).whenCarrying(101);
		assertEquals(Set.of(100, 101), entrance.getConditions().getCarriedItems());
		assertEquals(Set.of(), EntranceDefinition.object(10).getConditions().getCarriedItems());
	}

	@Test
	public void anEntrancesListRulesAddUp()
	{
		EntranceDefinition entrance = EntranceDefinition.object(10, 11).regions(7).regions(8)
			.warnsInChunks(1).warnsInChunks(2).foundInChunks(3).foundInChunks(4)
			.respawnsInPlace(10).respawnsInPlace(11).clearedOnDespawn(10).clearedOnDespawn(11)
			.goneWhenChanged(10).goneWhenChanged(11);
		assertArrayEquals(new int[]{7, 8}, entrance.getRegionIds());
		assertEquals(List.of(1, 2), entrance.getWarnChunkIds());
		assertEquals(List.of(3, 4), entrance.getFoundInChunkIds());
		assertEquals(Set.of(10, 11), entrance.getRespawnIds());
		assertEquals(Set.of(10, 11), entrance.getDespawnClearIds());
		assertEquals(Set.of(10, 11), entrance.getGoneWhenChangedIds());
	}

	@Test
	public void aSafeguardsListRulesAddUp()
	{
		SafeguardDefinition boss = SafeguardDefinition.safeguard("Split").lobby(1).lobby(2)
			.enableOnSpawn(5).disableOnSpawn(6).enableOnSpawn(7).disableOnSpawn(8);
		assertEquals(Set.of(1, 2), boss.getLobbyChunkIds());
		assertEquals(Set.of(5, 7), boss.getEnableSpawnIds());
		assertEquals(Set.of(6, 8), boss.getDisableSpawnIds());
	}
}
