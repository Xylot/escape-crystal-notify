package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import com.escapecrystalnotify.crystal.overlays.model.Crystal3d;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.monitors.LocationState;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.*;

public class RegionPolicyTest
{
	private static final WorldPoint SHELLBANE_ENTRANCE = new WorldPoint(3176, 2477, 0);
	private static final WorldPoint SHELLBANE_ARENA = region(12682, 0);

	@Test
	public void instancedBossOnlyNotifiesAfterEnteringInstanceInSameRegion() throws Exception
	{
		EntranceDefinition entrance = SupportedAreas.BOSS_BRUTUS.definition().getEntrance();
		Field requirement = EntranceDefinition.class.getDeclaredField("bossInstanced");
		requirement.setAccessible(true);
		boolean original = entrance.isBossInstanced();
		try
		{
			assertSame(entrance, entrance.instancedBoss());
			for (HardcoreType account : HardcoreType.values())
			{
				EscapeCrystalNotifyPlugin plugin = plugin(account);
				CrystalTestSupport.set(plugin, "escapeCrystalWithPlayer", false);
				boolean[] instanced = {false};
				Player player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
					(p, m, a) -> m.getName().equals("getHealthScale") ? -1 : null);
				set(plugin, "client", Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class},
					(p, m, a) -> m.getName().equals("isInInstancedRegion") ? instanced[0]
						: m.getName().equals("getLocalPlayer") ? player : null));
				WorldPoint point = region(13107, 0);
				at(plugin, point);
				PluginTestSupport.component(plugin, com.escapecrystalnotify.notification.NotificationMonitor.class).update();
				assertFalse(PluginTestSupport.location(plugin).getState().isInWarningRegion());
				assertFalse(flag(plugin, "notifyMissing"));
				assertTrue(PluginTestSupport.location(plugin).isAtEntranceLocation());

				instanced[0] = true;
				at(plugin, point);
				PluginTestSupport.component(plugin, com.escapecrystalnotify.notification.NotificationMonitor.class).update();
				assertTrue(PluginTestSupport.location(plugin).getState().isInWarningRegion());
				assertEquals(account != HardcoreType.NON_HARDCORE, flag(plugin, "notifyMissing"));
				set(plugin, "notifyMissing", false);
				at(plugin, point);
				PluginTestSupport.component(plugin, com.escapecrystalnotify.notification.NotificationMonitor.class).update();
				assertFalse("Staying is not entering again", flag(plugin, "notifyMissing"));

				instanced[0] = false;
				at(plugin, point);
				PluginTestSupport.component(plugin, com.escapecrystalnotify.notification.NotificationMonitor.class).update();
				assertFalse(PluginTestSupport.location(plugin).getState().isInWarningRegion());
				assertFalse(flag(plugin, "notifyMissing"));
				assertTrue(PluginTestSupport.location(plugin).isAtEntranceLocation());

				set(plugin, "config", new EscapeCrystalNotifyConfig()
				{
					@Override public String includeRegionIds() { return "13107"; }
				});
				plugin.onConfigChanged(null);
				at(plugin, point);
				assertTrue(PluginTestSupport.location(plugin).getState().isInWarningRegion());

				set(plugin, "config", new EscapeCrystalNotifyConfig()
				{
					@Override public boolean displayEverywhere() { return true; }
					@Override public String excludeRegionIds() { return "13107"; }
				});
				plugin.onConfigChanged(null);
				at(plugin, point);
				assertFalse(PluginTestSupport.location(plugin).getState().isInWarningRegion());
				assertFalse(PluginTestSupport.location(plugin).isAtEntranceLocation());
			}
		}
		finally
		{
			requirement.setBoolean(entrance, original);
		}
	}

	@Test
	public void safeApproachDoesNotConsumeArenaEntryNotificationAndClearsWarningsOnReturn() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(HardcoreType.STANDARD_HARDCORE);
		CrystalTestSupport.set(plugin, "escapeCrystalWithPlayer", false);
		CrystalTestSupport.set(plugin, "escapeCrystalActive", false);
		at(plugin, SHELLBANE_ENTRANCE);
		PluginTestSupport.component(plugin, com.escapecrystalnotify.notification.NotificationMonitor.class).update();
		assertFalse(flag(plugin, "notifyMissing"));
		assertFalse(flag(plugin, "notifyInactive"));
		assertTrue(PluginTestSupport.location(plugin).isAtEntranceLocation());

		at(plugin, SHELLBANE_ARENA);
		PluginTestSupport.component(plugin, com.escapecrystalnotify.notification.NotificationMonitor.class).update();
		assertTrue(flag(plugin, "notifyMissing"));
		assertTrue(flag(plugin, "notifyInactive"));

		set(plugin, "notifyMissing", false);
		at(plugin, SHELLBANE_ARENA);
		PluginTestSupport.component(plugin, com.escapecrystalnotify.notification.NotificationMonitor.class).update();
		assertFalse("Staying is not entering again", flag(plugin, "notifyMissing"));
		at(plugin, SHELLBANE_ENTRANCE);
		set(plugin, "notifyTimeRemainingThreshold", true);
		set(plugin, "notifyNonLeftClickTeleport", true);
		PluginTestSupport.component(plugin, com.escapecrystalnotify.notification.NotificationMonitor.class).update();
		assertFalse(flag(plugin, "notifyMissing"));
		assertFalse(flag(plugin, "notifyInactive"));
		assertFalse(flag(plugin, "notifyTimeRemainingThreshold"));
		assertFalse(flag(plugin, "notifyNonLeftClickTeleport"));
	}

	@Test
	public void existingChunkAndPlaneRestrictionsStillGateNotificationsAndEntrances() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(HardcoreType.STANDARD_HARDCORE);
		at(plugin, chunk(785665)); // King Black Dragon entrance: restricted to two chunks.
		assertTrue(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		assertTrue(PluginTestSupport.location(plugin).isAtEntranceLocation());
		at(plugin, region(12192, 0));
		assertFalse(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		assertFalse(PluginTestSupport.location(plugin).isAtEntranceLocation());

		at(plugin, region(5525, 0)); // Perilous Moons: ground floor only.
		assertTrue(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		at(plugin, region(5525, 1));
		assertFalse(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		assertFalse(PluginTestSupport.location(plugin).isAtEntranceLocation());

		at(plugin, chunk(822449)); // Excluded safe chunk in Lumbridge basement.
		assertFalse(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		assertFalse(PluginTestSupport.location(plugin).isAtEntranceLocation());
	}

	@Test
	public void chunkRuleOnlyAppliesWhenNoOtherSelectedEntryCoversTheWholeRegion() throws Exception
	{
		// Region 12698 holds the Bryophyta entrance, limited to chunk 812245, and part of Edgeville Dungeon.
		EscapeCrystalNotifyPlugin plugin = plugin(HardcoreType.STANDARD_HARDCORE);
		at(plugin, region(12698, 0));
		assertTrue("Edgeville Dungeon warns across the region", PluginTestSupport.location(plugin).getState().isInWarningRegion());

		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override
			public boolean displayDungeons() { return false; }
		});
		plugin.onConfigChanged(null);
		at(plugin, region(12698, 0));
		assertFalse("Only the Bryophyta chunk warns without dungeons", PluginTestSupport.location(plugin).getState().isInWarningRegion());
		at(plugin, chunk(812245));
		assertTrue(PluginTestSupport.location(plugin).getState().isInWarningRegion());
	}

	@Test
	public void allAccountTypesKeepSafeEntranceSeparateAndInfernoRequiresGroupHardcoreOrHardcoreMain() throws Exception
	{
		for (HardcoreType account : HardcoreType.values())
		{
			EscapeCrystalNotifyPlugin plugin = plugin(account);
			at(plugin, SHELLBANE_ENTRANCE);
			assertFalse(account.name(), PluginTestSupport.location(plugin).getState().isInWarningRegion());
			assertTrue(account.name(), PluginTestSupport.location(plugin).isAtEntranceLocation());
			at(plugin, SHELLBANE_ARENA);
			assertTrue(account.name(), PluginTestSupport.location(plugin).getState().isInWarningRegion());
			at(plugin, region(9043, 0));
			assertEquals(account.name(), account == HardcoreType.GROUP_HARDCORE
				|| account == HardcoreType.HARDCORE_MAIN,
				PluginTestSupport.location(plugin).getState().isInWarningRegion());
		}
	}

	@Test
	public void explicitOverridesAndExclusionsRetainTheirPrecedence() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(HardcoreType.STANDARD_HARDCORE);
		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean displayEverywhere() { return true; }
			@Override public boolean displayBosses() { return false; }
		});
		plugin.onConfigChanged(null);
		at(plugin, SHELLBANE_ENTRANCE);
		assertTrue(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		assertTrue(PluginTestSupport.location(plugin).isAtEntranceLocation());

		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean displayEverywhere() { return true; }
			@Override public String includeRegionIds() { return "12582"; }
			@Override public String excludeRegionIds() { return "12582"; }
		});
		plugin.onConfigChanged(null);
		at(plugin, SHELLBANE_ENTRANCE);
		assertFalse(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		assertFalse(PluginTestSupport.location(plugin).isAtEntranceLocation());

		set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		plugin.onConfigChanged(null);
		at(plugin, SHELLBANE_ENTRANCE);
		assertFalse(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		assertTrue(PluginTestSupport.location(plugin).isAtEntranceLocation());
	}

	@Test
	public void crystalUsesNotifyRegionsIncludingGlobalOverrideButNotEntranceOnlyAreas() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(HardcoreType.STANDARD_HARDCORE);
		at(plugin, SHELLBANE_ENTRANCE);
		assertFalse(crystalNotifyLocation(plugin));
		at(plugin, SHELLBANE_ARENA);
		assertTrue(crystalNotifyLocation(plugin));
		at(plugin, chunk(785665));
		assertTrue(crystalNotifyLocation(plugin));
		at(plugin, region(12192, 0));
		assertFalse(crystalNotifyLocation(plugin));
		at(plugin, region(5525, 1));
		assertFalse(crystalNotifyLocation(plugin));

		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean displayEverywhere() { return true; }
			@Override public boolean displayBosses() { return false; }
		});
		plugin.onConfigChanged(null);
		at(plugin, SHELLBANE_ENTRANCE);
		assertTrue(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		assertTrue(crystalNotifyLocation(plugin));
		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean displayEverywhere() { return true; }
			@Override public String excludeRegionIds() { return "12582"; }
		});
		plugin.onConfigChanged(null);
		at(plugin, SHELLBANE_ENTRANCE);
		assertFalse(crystalNotifyLocation(plugin));
	}

	@Test
	public void crystalReceivesExistingTickMetricsAndFramesOnlyRender() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(HardcoreType.STANDARD_HARDCORE);
		int[] calls = {0, 0};
		set(plugin, "crystal3d", new Crystal3d(null, null, null)
		{
			@Override public void updateState(boolean carried, boolean active, int remaining, int total)
			{
				calls[0]++;
				assertTrue(carried);
				assertTrue(active);
				assertEquals(25, remaining);
				assertEquals(100, total);
			}
			@Override public void update() { calls[1]++; }
		});
		CrystalTestSupport.set(plugin, "escapeCrystalWithPlayer", true);
		CrystalTestSupport.set(plugin, "escapeCrystalActive", true);
		set(plugin, "inWarningRegion", true);
		CrystalTestSupport.set(plugin, "escapeCrystalInactivityTicks", 100);
		CrystalTestSupport.set(plugin, "expectedTicksUntilTeleport", 25);
		plugin.updateCrystal3dState();
		for (int i = 0; i < 100; i++) plugin.onBeforeRender(null);
		assertEquals(1, calls[0]);
		assertEquals(100, calls[1]);
	}

	/** Where the 3D crystal shows when it is not set to show everywhere. */
	private static boolean crystalNotifyLocation(EscapeCrystalNotifyPlugin plugin) throws Exception
	{
		return PluginTestSupport.visibility(plugin).isShown(CrystalVisibility.Category.STANDARD, true, false);
	}

	@Test
	public void kingBlackDragonLairStaysDangerousWhereNightmareZoneDreamsAreSafe() throws Exception
	{
		// Both are region 9033, floor 0 of the real map; the dreams are built on floors 1 to 3 of the scene.
		WorldPoint point = region(9033, 0);
		for (HardcoreType account : HardcoreType.values())
		{
			LocationMonitor location = PluginTestSupport.location(plugin(account));
			LocationState lair = location.stateAt(point, 0, 0);
			assertFalse(account + " in the lair", lair.isInSafeRegion());
			assertEquals(0, lair.getInstancePlaneId());
			if (account == HardcoreType.STANDARD_HARDCORE) assertTrue("The lair warns", lair.isInWarningRegion());
			for (int plane = 1; plane < 4; plane++)
			{
				LocationState dream = location.stateAt(point, plane, 0);
				assertEquals(account + " in a dream on floor " + plane,
					!account.isAtRiskInGroupHardcoreRegions(), dream.isInSafeRegion());
				assertEquals(plane, dream.getInstancePlaneId());
				assertEquals("The real-map floor is unchanged", 0, dream.getPlaneId());
			}
		}
	}

	private static EscapeCrystalNotifyPlugin plugin(HardcoreType account) throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		set(plugin, "accountType", account);
		Player player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
			(p, m, a) -> m.getName().equals("getHealthScale") ? -1 : null);
		set(plugin, "client", Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class},
			(p, m, a) -> m.getName().equals("getLocalPlayer") ? player : null));
		plugin.onConfigChanged(null);
		return plugin;
	}

	// Supply world coordinates directly, then exercise the production location and notification policies.
	private static void at(EscapeCrystalNotifyPlugin plugin, WorldPoint point) throws Exception
	{
		PluginTestSupport.placePlayer(plugin, point);
		PluginTestSupport.entrance(plugin).update();
	}

	private static WorldPoint region(int id, int plane)
	{
		return new WorldPoint((id >> 8) * 64, (id & 255) * 64, plane);
	}

	private static WorldPoint chunk(int id)
	{
		return new WorldPoint((id >> 11) * 8, (id & 2047) * 8, 0);
	}

	private static boolean flag(EscapeCrystalNotifyPlugin plugin, String name) throws Exception
	{
		return (boolean) PluginTestSupport.get(plugin, name);
	}

	private static void set(EscapeCrystalNotifyPlugin plugin, String name, Object value) throws Exception
	{
		PluginTestSupport.set(plugin, name, value);
	}
}
