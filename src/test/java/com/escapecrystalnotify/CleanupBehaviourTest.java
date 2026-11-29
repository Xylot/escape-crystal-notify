package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.RegionTargets;
import java.lang.reflect.Proxy;
import java.util.EnumSet;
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
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		RegionTargets targets = PluginTestSupport.component(plugin, RegionTargets.class);
		targets.refreshRegions(HardcoreType.STANDARD_HARDCORE);
		targets.refreshEntranceIds(HardcoreType.STANDARD_HARDCORE);
		assertThrows(UnsupportedOperationException.class, () -> targets.getTargetRegionIds().add(1));
		assertThrows(UnsupportedOperationException.class, () -> targets.getEntranceOnlyRegionIds().clear());
		assertThrows(UnsupportedOperationException.class, () -> targets.getGameObjectEntranceIds().add(1));
		assertFalse(targets.getTargetRegionIds().isEmpty());
	}

	@Test
	public void theFloorRulesMatchTheOldPerilousMoonsList()
	{
		java.util.Map<Integer, Integer> expected = new java.util.HashMap<>();
		for (int region : new int[]{5525, 5526, 5527, 5528, 5783, 6037, 6038, 6039}) expected.put(region, 0);
		assertEquals(expected, com.escapecrystalnotify.location.regions.RegionDefinition.getRegionPlaneMap());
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
		PluginTestSupport.set(plugin, "client", Proxy.newProxyInstance(Client.class.getClassLoader(), new Class[]{Client.class},
			(proxy, method, args) -> {
				switch (method.getName())
				{
					case "getWorldType": return EnumSet.noneOf(WorldType.class);
					case "getVarbitValue": return 0;
					case "getLocalPlayer": return null;
					default: throw new AssertionError("Not expected without a local player: " + method.getName());
				}
			}));
		WorldPoint before = new WorldPoint(3200, 3200, 0);
		PluginTestSupport.set(plugin, "currentWorldPoint", before);
		int ticks = PluginTestSupport.component(plugin, com.escapecrystalnotify.account.monitors.SessionMonitor.class).getTicksSinceLogin();

		plugin.onGameTick(null);

		assertSame("The last known location is kept", before, PluginTestSupport.location(plugin).getCurrentWorldPoint());
		assertEquals("The login timer still counts the tick", ticks + 1,
			PluginTestSupport.component(plugin, com.escapecrystalnotify.account.monitors.SessionMonitor.class).getTicksSinceLogin());
	}
}
