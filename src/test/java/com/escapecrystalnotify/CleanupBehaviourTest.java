package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.monitors.SelectedRegions;
import java.lang.reflect.Proxy;
import java.util.EnumSet;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.*;

public class CleanupBehaviourTest
{
	@Test
	public void regionSetsCanOnlyBeReplacedByARefresh() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public String excludeRegionIds() { return "1"; }
		});
		SelectedRegions selectedRegions = PluginTestSupport.component(plugin, SelectedRegions.class);
		selectedRegions.refresh(HardcoreType.STANDARD_HARDCORE, Set.of());
		assertThrows(UnsupportedOperationException.class, () -> selectedRegions.getIncludedRegionIds().add(1));
		assertThrows(UnsupportedOperationException.class, () -> selectedRegions.getExcludedRegionIds().clear());
		assertThrows(UnsupportedOperationException.class, () -> selectedRegions.getSelection().getTypes().clear());
		assertThrows(UnsupportedOperationException.class, () -> com.escapecrystalnotify.location.AreaTable.supported().getEntrances().getObjectEntranceIds().add(1));
		assertFalse(selectedRegions.getSelection().getTypes().isEmpty());
	}

	@Test
	public void theFloorRulesMatchTheOldPerilousMoonsList()
	{
		java.util.Map<Integer, Integer> expected = new java.util.HashMap<>();
		for (int region : new int[]{5525, 5526, 5527, 5528, 5783, 6037, 6038, 6039}) expected.put(region, 0);
		java.util.Map<Integer, Integer> actual = new java.util.HashMap<>();
		com.escapecrystalnotify.location.AreaTable.supported().getDefinitions()
			.forEach(area -> actual.putAll(area.getConditions().getPlaneByRegion()));
		assertEquals(expected, actual);
	}

	/** JUnit 4.12 has no assertThrows. */
	private static void assertThrows(Class<? extends Throwable> expected, Runnable action)
	{
		try
		{
			action.run();
		}
		catch (Throwable thrown)
		{
			assertTrue("Threw " + thrown, expected.isInstance(thrown));
			return;
		}
		fail("Expected " + expected.getSimpleName());
	}

	@Test
	public void aTickWithoutALocalPlayerSkipsEverythingThatNeedsALocation() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		PluginTestSupport.set(plugin, "client", PluginTestSupport.fakeClient((proxy, method, args) -> {
				switch (method.getName())
				{
					case "getWorldType": return EnumSet.noneOf(WorldType.class);
					case "getVarbitValue": return 0;
					case "getLocalPlayer": return null;
					default: throw new AssertionError("Not expected without a local player: " + method.getName());
				}
			}));
		WorldPoint before = new WorldPoint(3200, 3200, 0);
		PluginTestSupport.set(plugin, "worldPoint", before);
		plugin.onGameTick(null);

		assertSame("The last known location is kept", before, PluginTestSupport.location(plugin).getState().getWorldPoint());
	}
}
