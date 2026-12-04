package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.location.SupportedAreas;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** Checks of the area table that the region-wide lookups in {@link AreaIndex} rely on. */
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
			if (area.getPlane() == null) continue;
			for (int regionId : area.getPlaneRegionIds())
			{
				AreaDefinition other = ruled.putIfAbsent(regionId, area);
				assertTrue(area.getName() + " and " + (other == null ? "" : other.getName()) + " give region " + regionId
					+ " different floors", other == null || other.getPlane().equals(area.getPlane()));
			}
		}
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
}
