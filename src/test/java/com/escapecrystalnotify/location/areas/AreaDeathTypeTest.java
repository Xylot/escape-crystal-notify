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
		for (HardcoreType type : HardcoreType.values()) assertTrue(type.name(), AreaDeathType.ALL_HARDCORE.countsFor(type));
	}

	@Test
	public void aGroupHardcoreRegionCountsOnlyForGroupHardcoreAndHardcoreMain()
	{
		assertTrue(AreaDeathType.GROUP_HARDCORE_ONLY.countsFor(HardcoreType.GROUP_HARDCORE));
		assertTrue(AreaDeathType.GROUP_HARDCORE_ONLY.countsFor(HardcoreType.HARDCORE_MAIN));
		assertFalse(AreaDeathType.GROUP_HARDCORE_ONLY.countsFor(HardcoreType.STANDARD_HARDCORE));
		assertFalse(AreaDeathType.GROUP_HARDCORE_ONLY.countsFor(HardcoreType.NON_HARDCORE));
	}
}
