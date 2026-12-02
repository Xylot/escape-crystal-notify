package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.account.HardcoreType;
import org.junit.Test;
import static org.junit.Assert.*;

/** Which account types each kind of region is dangerous for. */
public class AreaDeathTypeTest
{
	@Test
	public void anUnsafeRegionCountsForEveryAccount()
	{
		for (HardcoreType type : HardcoreType.values()) assertTrue(type.name(), AreaDeathType.UNSAFE.countsFor(type));
	}

	@Test
	public void aGroupHardcoreRegionCountsOnlyForGroupHardcoreAndHardcoreMain()
	{
		assertTrue(AreaDeathType.UNSAFE_HCGIM.countsFor(HardcoreType.GROUP_HARDCORE));
		assertTrue(AreaDeathType.UNSAFE_HCGIM.countsFor(HardcoreType.HARDCORE_MAIN));
		assertFalse(AreaDeathType.UNSAFE_HCGIM.countsFor(HardcoreType.STANDARD_HARDCORE));
		assertFalse(AreaDeathType.UNSAFE_HCGIM.countsFor(HardcoreType.NON_HARDCORE));
	}
}
