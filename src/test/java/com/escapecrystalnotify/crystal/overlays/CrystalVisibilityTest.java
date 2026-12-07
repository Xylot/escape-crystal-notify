package com.escapecrystalnotify.crystal.overlays;

import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility.Category;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.monitors.LocationState;
import org.junit.Test;
import static org.junit.Assert.*;

public class CrystalVisibilityTest
{
	@Test
	public void eachCategoryFollowsItsRulesInEveryState()
	{
		for (int state = 0; state < 32; state++)
		{
			boolean enabled = (state & 1) != 0;
			boolean everywhere = (state & 2) != 0;
			boolean accountAllowed = (state & 4) != 0;
			boolean atSafe = (state & 16) != 0;
			// Warning regions are never safe: LocationMonitor rules them out first.
			boolean atNotify = (state & 8) != 0 && !atSafe;
			CrystalVisibility visibility = visibility(accountAllowed, atNotify, atSafe);
			String label = "state " + state;

			boolean standardArea = atNotify || (everywhere && !atSafe);
			boolean inventoryArea = atNotify || everywhere;
			assertEquals(label, standardArea, visibility.isInDisplayArea(Category.STANDARD, everywhere));
			assertEquals(label, inventoryArea, visibility.isInDisplayArea(Category.ALWAYS_WHEN_EVERYWHERE, everywhere));
			assertEquals(label, enabled && accountAllowed && standardArea, visibility.isShown(Category.STANDARD, enabled, everywhere));
			assertEquals(label, enabled && accountAllowed && inventoryArea,
				visibility.isShown(Category.ALWAYS_WHEN_EVERYWHERE, enabled, everywhere));
		}
	}

	@Test
	public void onlyTheInventoryShowsInSafeRegionsWhenSetToShowEverywhere()
	{
		CrystalVisibility safeRegion = visibility(true, false, true);
		assertFalse(safeRegion.isShown(Category.STANDARD, true, true));
		assertTrue(safeRegion.isShown(Category.ALWAYS_WHEN_EVERYWHERE, true, true));
		assertFalse("Without show everywhere, neither shows", safeRegion.isShown(Category.ALWAYS_WHEN_EVERYWHERE, true, false));
	}

	private static CrystalVisibility visibility(boolean accountAllowed, boolean atNotify, boolean atSafe)
	{
		return com.escapecrystalnotify.CrystalTestSupport.visibility(
			new AccountMonitor() { @Override public boolean isAccountTypeEnabled() { return accountAllowed; } },
			new LocationMonitor()
			{
				@Override public LocationState getState()
				{
					return LocationState.builder().inWarningRegion(atNotify).inSafeRegion(atSafe).build();
				}
			});
	}
}
