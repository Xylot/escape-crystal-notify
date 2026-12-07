package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import java.util.Set;
import net.runelite.api.Quest;
import org.junit.Test;
import static org.junit.Assert.*;

/** How one area answers for a place, and how the answers of several areas combine. */
public class AreaResultTest
{
	private static final AreaSelection EVERYTHING = new AreaSelection(Set.of(AreaType.values()), false,
		HardcoreType.STANDARD_HARDCORE, Set.of());
	private static final Place REGION_1 = new Place(1, 0, 0, 0, false);

	@Test
	public void dangerousOutranksSafeWhichOutranksAnEntrance()
	{
		assertEquals(AreaResult.DANGEROUS, AreaResult.SAFE.and(AreaResult.DANGEROUS));
		assertEquals(AreaResult.DANGEROUS, AreaResult.DANGEROUS.and(AreaResult.SAFE));
		assertEquals(AreaResult.SAFE, AreaResult.ENTRANCE.and(AreaResult.SAFE));
		assertEquals(AreaResult.ENTRANCE, AreaResult.NONE.and(AreaResult.ENTRANCE));
	}

	@Test
	public void aSafeAreaNeedsNoVarbitAndIgnoresTheSelection()
	{
		AreaDefinition area = AreaBuilder.dungeon("Safe").regions(1).safe().build("SAFE", null, null);
		assertEquals(AreaResult.SAFE, area.resultAt(REGION_1, id -> 0, EVERYTHING, rule -> rule.isSafe(null, false, id -> 0)));
		AreaSelection nothing = new AreaSelection(Set.of(), false, HardcoreType.STANDARD_HARDCORE, Set.of());
		assertEquals(AreaResult.SAFE, area.resultAt(REGION_1, id -> 0, nothing, rule -> true));
	}

	@Test
	public void anAreaSafeWhileItsVarbitsHoldIsDangerousOtherwise()
	{
		AreaDefinition area = AreaBuilder.boss("Snake").regions(1).safeWhileVarbits(java.util.Map.of(5, 1))
			.build("SNAKE", null, null);
		assertEquals(AreaResult.SAFE, area.resultAt(REGION_1, id -> 0, EVERYTHING, rule -> rule.isSafe(null, false, id -> 1)));
		assertEquals(AreaResult.DANGEROUS, area.resultAt(REGION_1, id -> 0, EVERYTHING, rule -> rule.isSafe(null, false, id -> 0)));
	}

	@Test
	public void anyAreaCanHaveAnInstanceFloorRule()
	{
		AreaDefinition area = AreaBuilder.boss("Upstairs").regions(1).onInstancePlanes(2).build("UPSTAIRS", null, null);
		assertEquals(AreaResult.NONE, area.resultAt(REGION_1, id -> 0, EVERYTHING, rule -> false));
		assertEquals(AreaResult.DANGEROUS, area.resultAt(new Place(1, 0, 0, 2, true), id -> 0, EVERYTHING, rule -> false));
	}

	@Test
	public void aCompletedQuestRemovesEveryOneOfTheAreasRules()
	{
		EntranceDefinition entrance = EntranceDefinition.object(1).regions(2).onlyEntranceWarns();
		AreaDefinition area = AreaBuilder.dungeon("Quest").regions(1).untilQuestCompleted(Quest.THE_FINAL_DAWN)
			.excludeChunks(5).onPlane(0).onInstancePlanes(0).safeWhileVarbits(java.util.Map.of(5, 1))
			.build("QUEST", entrance, null);
		AreaSelection done = new AreaSelection(Set.of(AreaType.values()), false, HardcoreType.STANDARD_HARDCORE,
			Set.of(Quest.THE_FINAL_DAWN));
		assertEquals(AreaResult.DANGEROUS, area.resultAt(REGION_1, id -> 0, EVERYTHING, rule -> false));
		assertEquals(AreaResult.ENTRANCE, area.resultAt(new Place(2, 0, 0, 0, false), id -> 0, EVERYTHING, rule -> false));
		assertEquals(AreaResult.NONE, area.resultAt(REGION_1, id -> 0, done, rule -> true));
		assertEquals(AreaResult.NONE, area.resultAt(new Place(2, 0, 0, 0, false), id -> 0, done, rule -> true));
	}

	@Test
	public void aGroupHardcoreOnlyAreaIsSafeForOtherAccountsOnlyWithTheSettingOn()
	{
		AreaDefinition area = AreaBuilder.minigame("Group").regions(1).groupHardcoreOnly().build("GROUP", null, null);
		assertEquals(AreaResult.NONE, area.resultAt(REGION_1, id -> 0, EVERYTHING, rule -> false));
		AreaSelection safe = new AreaSelection(Set.of(), false, HardcoreType.STANDARD_HARDCORE, Set.of(), true);
		assertEquals(AreaResult.SAFE, area.resultAt(REGION_1, id -> 0, safe, rule -> false));
		AreaSelection group = new AreaSelection(Set.of(AreaType.values()), false, HardcoreType.GROUP_HARDCORE, Set.of(), true);
		assertEquals(AreaResult.DANGEROUS, area.resultAt(REGION_1, id -> 0, group, rule -> false));
	}

	@Test
	public void anInstancedBossOnlyWarnsAtItsEntranceOutsideTheInstance()
	{
		AreaDefinition area = AreaBuilder.boss("Instanced").regions(1).onlyInInstance().build("INSTANCED", EntranceDefinition.object(1), null);
		assertEquals(AreaResult.ENTRANCE, area.resultAt(REGION_1, id -> 0, EVERYTHING, rule -> false));
		assertEquals(AreaResult.DANGEROUS, area.resultAt(new Place(1, 0, 0, 0, true), id -> 0, EVERYTHING, rule -> false));
		AreaDefinition noEntrance = AreaBuilder.boss("Bare").regions(1).onlyInInstance().build("BARE", null, null);
		assertEquals("Without an entrance nothing warns outside", AreaResult.NONE, noEntrance.resultAt(REGION_1, id -> 0, EVERYTHING, rule -> false));
	}
}
