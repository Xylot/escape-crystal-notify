package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.crystal.overlays.model.Crystal3d;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.areas.AreaResult;
import com.escapecrystalnotify.location.areas.AreaSelection;
import com.escapecrystalnotify.location.areas.Places;
import com.escapecrystalnotify.location.areas.AreaType;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.entrances.EntranceKind;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.Set;
import net.runelite.api.*;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class DebugSpawnTest
{
	@Test
	public void ignoresKnownIdsSpawnedOutsideTheirEntranceArea() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(false);
		int objectId = SupportedAreas.BOSS_ARAXXOR.definition().getEntrance().getEntranceIds()[0];
		int npcId = SupportedAreas.BOSS_NIGHTMARE.definition().getEntrance().getEntranceIds()[0];
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, objectId)));
		plugin.onDecorativeObjectSpawned(event(DecorativeObjectSpawned.class, target(DecorativeObject.class, objectId)));
		plugin.onWallObjectSpawned(event(WallObjectSpawned.class, target(WallObject.class, objectId)));
		plugin.onNpcSpawned(new NpcSpawned(target(NPC.class, npcId)));
		computeEntrances(plugin, new WorldPoint(3200, 3200, 0));
		plugin.onConfigChanged(null);
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
		assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
	}

	@Test
	public void resolvesShellbaneEntranceOutsideTheUndergroundArena() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(false);
		AreaDefinition area = SupportedAreas.BOSS_SHELLBANE_GRYPHON.definition();
		int id = area.getEntrance().getEntranceIds()[0];
		WorldPoint location = new WorldPoint(3176, 2477, 0);
		assertEquals(12582, location.getRegionID());
		assertTrue(area.getRegionIdSet().contains(location.getRegionID()));
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, id, location)));
		assertEquals(1, PluginTestSupport.entrance(plugin).getPossibleEntrances().size());
		computeEntrances(plugin, location, false);
		assertFalse(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		assertTrue(PluginTestSupport.location(plugin).isAtEntranceLocation());
		assertEquals(1, PluginTestSupport.entrance(plugin).getValidEntrances().size());
		assertSame(area.getEntrance(), PluginTestSupport.entrance(plugin).getValidEntrances().get(0).getDefinition());
		assertEquals(java.util.Set.of(SupportedAreas.BOSS_SHELLBANE_GRYPHON.definition()), PluginTestSupport.entrance(plugin).getNearbyBosses());
		java.util.Set<AreaDefinition> nearby = PluginTestSupport.entrance(plugin).getNearbyBosses();
		computeEntrances(plugin, location, false);
		assertSame(nearby, PluginTestSupport.entrance(plugin).getNearbyBosses()); // Unchanged ticks don't publish another panel update.
		plugin.onConfigChanged(null);
		computeEntrances(plugin, new WorldPoint(3200, 3200, 0), false);
		assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
		assertTrue(PluginTestSupport.entrance(plugin).getNearbyBosses().isEmpty());
		computeEntrances(plugin, location, false);
		assertEquals(1, PluginTestSupport.entrance(plugin).getValidEntrances().size());
		GameStateChanged loading = new GameStateChanged();
		loading.setGameState(GameState.LOADING);
		plugin.onGameStateChanged(loading);
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
		assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
		assertTrue(PluginTestSupport.entrance(plugin).getNearbyBosses().isEmpty());
	}

	@Test
	public void chunkLookupMatchesTheEntranceIdAndType() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(false);
		EntranceDefinition definition = SupportedAreas.BOSS_ARAXXOR.definition().getEntrance();
		int chunkId = definition.getFoundInChunkIds().get(0);
		WorldPoint location = new WorldPoint((chunkId >> 11) * 8, (chunkId & 2047) * 8, 0);
		int id = definition.getEntranceIds()[0];
		int otherId = SupportedAreas.BOSS_AMOXLIATL.definition().getEntrance().getEntranceIds()[0];
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, otherId, location)));
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
		assertNull(AreaTable.supported().getEntrances().findEntrance(id, location, EntranceKind.NPC));
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, id, location)));
		computeEntrances(plugin, location);
		assertEquals(1, PluginTestSupport.entrance(plugin).getValidEntrances().size());
		assertSame(definition, PluginTestSupport.entrance(plugin).getValidEntrances().get(0).getDefinition());
	}

	private void computeEntrances(EscapeCrystalNotifyPlugin plugin, WorldPoint location) throws Exception
	{
		computeEntrances(plugin, location, true);
	}

	private void computeEntrances(EscapeCrystalNotifyPlugin plugin, WorldPoint location, boolean notify) throws Exception
	{
		PluginTestSupport.placePlayer(plugin, location);
		set(plugin, "inWarningRegion", notify);
		PluginTestSupport.entrance(plugin).update();
	}

	/** Whether the warning region rules, worked out again now, warn where the player stands. */
	private static boolean warnsHere(EscapeCrystalNotifyPlugin plugin)
	{
		LocationMonitor location = PluginTestSupport.location(plugin);
		return location.stateAt(location.getState().getWorldPoint(), 0).isInWarningRegion();
	}

	@Test
	public void shellbaneNotifiesOnlyInArenaAndHonorsEntranceExclusions() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(false);
		WorldPoint entrance = new WorldPoint(3176, 2477, 0);
		computeEntrances(plugin, entrance, false);
		assertFalse(warnsHere(plugin));
		assertTrue(PluginTestSupport.location(plugin).isAtEntranceLocation());

		computeEntrances(plugin, new WorldPoint((12682 >> 8) * 64, (12682 & 255) * 64, 0), false);
		assertTrue(warnsHere(plugin));

		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean displayBosses() { return false; }
		});
		plugin.onConfigChanged(null);
		computeEntrances(plugin, entrance, false);
		assertTrue("The area type settings do not hide entrances", PluginTestSupport.location(plugin).isAtEntranceLocation());
		assertFalse(warnsHere(plugin));

		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public String excludeRegionIds() { return "12582"; }
		});
		plugin.onConfigChanged(null);
		computeEntrances(plugin, entrance, false);
		assertFalse("An excluded region hides entrances", PluginTestSupport.location(plugin).isAtEntranceLocation());

		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public String includeRegionIds() { return "12582"; }
		});
		plugin.onConfigChanged(null);
		assertTrue(warnsHere(plugin)); // Explicit user overrides still work.
	}

	@Test
	public void entranceOnlyRegionsKeepDestinationDeathTypeFiltering()
	{
		AreaSelection bosses = new AreaSelection(Set.of(AreaType.BOSS), false,
			com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE, Set.of());
		assertEquals(AreaResult.ENTRANCE, Places.result(12582, bosses));
		assertEquals(AreaResult.DANGEROUS, Places.result(12682, bosses));
		assertTrue(AreaTable.supported().getEntrances().entranceIds(
			java.util.List.of(EntranceKind.OBJECT)).contains(58439));
	}

	@Test
	public void nearbyEncountersGroupEntrancesAndClearOnLeavingOrLoading() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(false);
		AreaDefinition area = SupportedAreas.RAIDS_TOMBS_OF_AMASCUT.definition();
		EntranceDefinition definition = area.getEntrance();
		int chunk = definition.getFoundInChunkIds().get(0);
		WorldPoint location = new WorldPoint((chunk >> 11) * 8, (chunk & 2047) * 8, 0);
		int id = definition.getEntranceIds()[0];
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, id, location)));
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, id, location)));
		computeEntrances(plugin, location);
		assertEquals(2, PluginTestSupport.entrance(plugin).getValidEntrances().size());
		assertEquals(java.util.Set.of(SupportedAreas.RAIDS_TOMBS_OF_AMASCUT.definition()), PluginTestSupport.entrance(plugin).getNearbyBosses());
		set(plugin, "inWarningRegion", false);
		set(plugin, "inEntranceRegion", false);
		PluginTestSupport.entrance(plugin).update();
		assertTrue(PluginTestSupport.entrance(plugin).getNearbyBosses().isEmpty());
		assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
		computeEntrances(plugin, location);
		GameStateChanged loading = new GameStateChanged();
		loading.setGameState(GameState.LOADING);
		plugin.onGameStateChanged(loading);
		assertTrue(PluginTestSupport.entrance(plugin).getNearbyBosses().isEmpty());
		assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
	}

	@Test
	public void indexedLookupResolvesEveryConfiguredEntranceIdAndLocation()
	{
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			EntranceDefinition definition = area.getEntrance();
			if (definition == null) continue;
			java.util.List<WorldPoint> locations = new java.util.ArrayList<>();
			if (definition.getFoundInChunkIds() != null)
			{
				for (int chunk : definition.getFoundInChunkIds())
				{
					locations.add(new WorldPoint((chunk >> 11) * 8, (chunk & 2047) * 8, 0));
				}
			}
			else
			{
				for (int regionId : area.getEntranceSearchRegionIds())
				{
					locations.add(new WorldPoint((regionId >> 8) * 64, (regionId & 255) * 64, 0));
				}
			}
			for (int id : definition.getEntranceIds())
			{
				for (WorldPoint location : locations)
				{
					assertSame(area.getKey() + " ID " + id + " at " + location, definition,
						AreaTable.supported().getEntrances().findEntrance(id, location, definition.getKind()));
				}
				// Entrances matched from any region are found wherever they are seen.
				WorldPoint elsewhere = new WorldPoint(0, 0, 0);
				if (definition.isFromAnyRegion()) assertSame(definition, AreaTable.supported().getEntrances().findEntrance(id, elsewhere, definition.getKind()));
				else assertNull(AreaTable.supported().getEntrances().findEntrance(id, elsewhere, definition.getKind()));
			}
		}
		assertNull(AreaTable.supported().getEntrances().findEntrance(-1, new WorldPoint(3200, 3200, 0), EntranceKind.OBJECT));
	}

	@Test
	public void tracksAndDespawnsEachDebugTargetTypeWithoutAChunkDefinition() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(true);
		GameObject object = target(GameObject.class, 123);
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, object));
		assertDebugEntrance(plugin, 123);
		plugin.onGameObjectDespawned(event(GameObjectDespawned.class, object));
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());

		DecorativeObject decoration = target(DecorativeObject.class, 123);
		plugin.onDecorativeObjectSpawned(event(DecorativeObjectSpawned.class, decoration));
		assertDebugEntrance(plugin, 123);
		plugin.onDecorativeObjectDespawned(event(DecorativeObjectDespawned.class, decoration));
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());

		WallObject wall = target(WallObject.class, 123);
		plugin.onWallObjectSpawned(event(WallObjectSpawned.class, wall));
		assertDebugEntrance(plugin, 123);
		plugin.onWallObjectDespawned(event(WallObjectDespawned.class, wall));
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());

		NPC npc = target(NPC.class, 456);
		plugin.onNpcSpawned(new NpcSpawned(npc));
		assertDebugEntrance(plugin, 456);
		plugin.onNpcDespawned(new NpcDespawned(npc));
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
	}

	@Test
	public void debugEntriesAreTrackedWhileDisabledAndBecomeValidWhenEnabled() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(false);
		GameObject object = target(GameObject.class, 123);
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, object));
		assertDebugEntrance(plugin, 123);
		NPC npc = target(NPC.class, 456);
		plugin.onNpcSpawned(new NpcSpawned(npc));
		set(plugin, "inWarningRegion", true);
		set(plugin, "worldPoint", new WorldPoint(3200, 3200, 0));
		PluginTestSupport.entrance(plugin).update();
		assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
		assertTrue(PluginTestSupport.entrance(plugin).getNearbyBosses().isEmpty());

		set(plugin, "config", debugConfig(true));
		plugin.onConfigChanged(null);
		PluginTestSupport.entrance(plugin).update();
		assertEquals(2, PluginTestSupport.entrance(plugin).getValidEntrances().size());
		assertTrue(PluginTestSupport.entrance(plugin).getNearbyBosses().isEmpty()); // Unmapped debug targets have no boss settings row.

		set(plugin, "config", debugConfig(false));
		plugin.onConfigChanged(null);
		assertEquals(2, PluginTestSupport.entrance(plugin).getPossibleEntrances().size());
		assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
		PluginTestSupport.entrance(plugin).update();
		assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
		plugin.onGameObjectDespawned(event(GameObjectDespawned.class, object));
		plugin.onNpcDespawned(new NpcDespawned(npc));
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
	}

	@Test
	public void ignoresIdsFromTheWrongField() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(false);
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, 456)));
		plugin.onNpcSpawned(new NpcSpawned(target(NPC.class, 123)));
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
	}

	@Test
	public void configChangesReplaceCachedDebugIds() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin(true);
		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean enableDebugMode() { return true; }
			@Override public String debugEntranceObjects() { return " 789, "; }
			@Override public String debugEntranceNpcs() { return " 987, "; }
		});
		plugin.onConfigChanged(null);
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, 123)));
		plugin.onNpcSpawned(new NpcSpawned(target(NPC.class, 456)));
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
		GameObject object = target(GameObject.class, 789);
		plugin.onGameObjectSpawned(event(GameObjectSpawned.class, object));
		assertDebugEntrance(plugin, 789);
		plugin.onGameObjectDespawned(event(GameObjectDespawned.class, object));
		plugin.onNpcSpawned(new NpcSpawned(target(NPC.class, 987)));
		assertDebugEntrance(plugin, 987);

		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean enableDebugMode() { return true; }
		});
		plugin.onConfigChanged(null);
		assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
	}

	private <T> T event(Class<T> type, Object target) throws Exception
	{
		T event = type.getDeclaredConstructor().newInstance();
		for (java.lang.reflect.Method method : type.getMethods())
		{
			if (method.getName().startsWith("set") && method.getParameterCount() == 1
				&& method.getParameterTypes()[0].isInstance(target))
				{
				method.invoke(event, target);
				return event;
			}
		}
		throw new IllegalArgumentException("Missing target setter on " + type.getName());
	}

	private void assertDebugEntrance(EscapeCrystalNotifyPlugin plugin, int id)
	{
		assertEquals(1, PluginTestSupport.entrance(plugin).getPossibleEntrances().size());
		LocatedEntrance entrance = PluginTestSupport.entrance(plugin).getPossibleEntrances().get(0);
		assertEquals(id, entrance.getInitialTargetId());
		assertTrue(entrance.getDefinition().isDebug());
		assertTrue(entrance.getDefinition().canDeprioritize());
	}

	private EscapeCrystalNotifyPlugin plugin(boolean enabled) throws Exception
	{
		return plugin(enabled, true);
	}

	private EscapeCrystalNotifyPlugin plugin(boolean enabled, boolean developerMode) throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		EscapeCrystalNotifyConfig config = debugConfig(enabled);
		Client client = PluginTestSupport.fakeClient((proxy, method, args) -> method.getName().equals("isInInstancedRegion") ? false : null);
		CrystalTestSupport.installDefault(plugin);
		set(plugin, "config", config);
		set(plugin, "developerMode", developerMode);
		set(plugin, "client", client);
		set(plugin, "crystal3d", new Crystal3d(client, config, PluginTestSupport.visibility(plugin)));
		set(plugin, "teleportNpc", new com.escapecrystalnotify.crystal.teleport.TeleportNpc(client, config));
		set(plugin, "accountType", HardcoreType.NON_HARDCORE);
		plugin.onConfigChanged(null);
		return plugin;
	}

	private EscapeCrystalNotifyConfig debugConfig(boolean enabled)
	{
		return new EscapeCrystalNotifyConfig()
		{
			@Override public boolean enableDebugMode() { return enabled; }
			@Override public String debugEntranceObjects() { return " 123, "; }
			@Override public String debugEntranceNpcs() { return " 456, "; }
		};
	}

	private void set(EscapeCrystalNotifyPlugin plugin, String name, Object value) throws Exception
	{
		PluginTestSupport.set(plugin, name, value);
	}

	private <T> T target(Class<T> type, int id)
	{
		return target(type, id, new WorldPoint(3200, 3200, 0));
	}

	private <T> T target(Class<T> type, int id, WorldPoint location)
	{
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
			(proxy, method, args) ->
		{
				switch (method.getName())
				{
					case "getId": return id;
					case "getWorldLocation": return location;
					default: return null;
				}
			}));
	}
}
