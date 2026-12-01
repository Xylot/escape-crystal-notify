package com.escapecrystalnotify.location.regions;

import com.escapecrystalnotify.account.HardcoreType;
import org.junit.Test;
import static org.junit.Assert.*;

/** Which account types each kind of region is dangerous for. */
public class RegionDeathTypeTest
{
	@Test
	public void anUnsafeRegionCountsForEveryAccount()
	{
		for (HardcoreType type : HardcoreType.values()) assertTrue(type.name(), RegionDeathType.UNSAFE.countsFor(type));
	}

	@Test
	public void aGroupHardcoreRegionCountsOnlyForGroupHardcoreAndHardcoreMain()
	{
		assertTrue(RegionDeathType.UNSAFE_HCGIM.countsFor(HardcoreType.GROUP_HARDCORE));
		assertTrue(RegionDeathType.UNSAFE_HCGIM.countsFor(HardcoreType.HARDCORE_MAIN));
		assertFalse(RegionDeathType.UNSAFE_HCGIM.countsFor(HardcoreType.STANDARD_HARDCORE));
		assertFalse(RegionDeathType.UNSAFE_HCGIM.countsFor(HardcoreType.NON_HARDCORE));
	}
}
