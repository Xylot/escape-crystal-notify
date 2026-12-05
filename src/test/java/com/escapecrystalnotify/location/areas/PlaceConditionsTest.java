package com.escapecrystalnotify.location.areas;

import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** The floor, scene floor and varbit rules areas and entrances share, each checked on both sides of its boundary. */
public class PlaceConditionsTest
{
	private static Place at(int regionId, int plane, int instancePlane)
	{
		return new Place(regionId, 0, plane, instancePlane, instancePlane != plane);
	}

	@Test
	public void noRulesHoldEverywhere()
	{
		assertTrue(PlaceConditions.NONE.holdAt(at(1, 3, 1), id -> 7));
	}

	@Test
	public void aFloorRuleForRegionsOnlyAppliesInThem()
	{
		PlaceConditions.Builder builder = new PlaceConditions.Builder();
		builder.onPlane(0, 1);
		builder.onPlane(2, 2);
		PlaceConditions conditions = builder.build(null);
		assertTrue(conditions.holdAt(at(1, 0, 0), id -> 0));
		assertFalse(conditions.holdAt(at(1, 2, 2), id -> 0));
		assertTrue(conditions.holdAt(at(2, 2, 2), id -> 0));
		assertFalse(conditions.holdAt(at(2, 0, 0), id -> 0));
		assertTrue("A region with no rule takes any floor", conditions.holdAt(at(3, 1, 1), id -> 0));
	}

	@Test
	public void aFloorRuleWithoutRegionsCoversWhatItIsWrittenOn()
	{
		PlaceConditions.Builder builder = new PlaceConditions.Builder();
		builder.onPlane(1);
		PlaceConditions everywhere = builder.build(null);
		assertEquals(Integer.valueOf(1), everywhere.getPlane());
		assertFalse(everywhere.holdAt(at(9, 0, 0), id -> 0));
		assertTrue(everywhere.holdAt(at(9, 1, 1), id -> 0));

		PlaceConditions wholeArea = builder.build(new int[]{4, 5});
		assertNull(wholeArea.getPlane());
		assertEquals(Map.of(4, 1, 5, 1), wholeArea.getPlaneByRegion());
		assertTrue("Outside the area's regions", wholeArea.holdAt(at(9, 0, 0), id -> 0));
	}

	@Test
	public void sceneFloorsAreTheFloorTheInstanceWasBuiltOn()
	{
		PlaceConditions.Builder builder = new PlaceConditions.Builder();
		builder.onInstancePlanes(0);
		builder.onInstancePlanes(1);
		PlaceConditions conditions = builder.build(null);
		assertTrue(conditions.holdAt(at(1, 0, 1), id -> 0));
		assertFalse(conditions.holdAt(at(1, 0, 2), id -> 0));
	}

	@Test
	public void everyVarbitMustHaveItsValue()
	{
		PlaceConditions.Builder builder = new PlaceConditions.Builder();
		builder.whenVarbit(10, 0);
		builder.whenVarbit(11, 2);
		PlaceConditions conditions = builder.build(null);
		assertTrue(conditions.holdAt(at(1, 0, 0), id -> id == 11 ? 2 : 0));
		assertFalse(conditions.holdAt(at(1, 0, 0), id -> 0));
		assertFalse(conditions.holdAt(at(1, 0, 0), id -> id == 11 ? 2 : 1));
	}
}
