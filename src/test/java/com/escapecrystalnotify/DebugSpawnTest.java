package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.crystal.overlays.model.Crystal3d;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.RegionDeathType;
import com.escapecrystalnotify.entrance.EntranceDefinition;
import com.escapecrystalnotify.entrance.EntranceTargetType;
import com.escapecrystalnotify.location.regions.RegionType;
import java.lang.reflect.Proxy;
import java.util.HashSet;
import net.runelite.api.*;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class DebugSpawnTest {
    @Test
    public void ignoresKnownIdsSpawnedOutsideTheirEntranceArea() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin(false);
        int objectId = RegionDefinition.BOSS_ARAXXOR.getRegionEntrance().getEntranceIds()[0];
        int npcId = RegionDefinition.BOSS_NIGHTMARE_ENTRANCE.getRegionEntrance().getEntranceIds()[0];
        set(plugin, "gameObjectEntranceIds", java.util.Set.of(objectId));
        set(plugin, "npcEntranceIds", java.util.Set.of(npcId));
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
    public void resolvesShellbaneEntranceOutsideTheUndergroundArena() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin(false);
        RegionDefinition region = RegionDefinition.BOSS_SHELLBANE_GRYPHON_ENTRANCE;
        int id = region.getRegionEntrance().getEntranceIds()[0];
        WorldPoint location = new WorldPoint(3176, 2477, 0);
        assertEquals(12582, location.getRegionID());
        assertTrue(RegionDefinition.getRegionIdsFromRegions(java.util.List.of(region)).contains(location.getRegionID()));
        set(plugin, "gameObjectEntranceIds", java.util.Set.of(id));
        plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, id, location)));
        assertEquals(1, PluginTestSupport.entrance(plugin).getPossibleEntrances().get(12582).size());
        computeEntrances(plugin, location, false);
        assertFalse(PluginTestSupport.location(plugin).isAtNotifyRegionId());
        assertTrue(PluginTestSupport.entrance(plugin).isAtEntranceLocation());
        assertEquals(1, PluginTestSupport.entrance(plugin).getValidEntrances().size());
        assertSame(region.getRegionEntrance(), PluginTestSupport.entrance(plugin).getValidEntrances().get(0).getDefinition());
        assertEquals(java.util.Set.of(RegionDefinition.BOSS_SHELLBANE_GRYPHON), PluginTestSupport.entrance(plugin).getNearbyBosses());
        java.util.Set<RegionDefinition> nearby = PluginTestSupport.entrance(plugin).getNearbyBosses();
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
    public void chunkLookupMatchesTheEntranceIdAndType() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin(false);
        EntranceDefinition definition = RegionDefinition.BOSS_ARAXXOR.getRegionEntrance();
        int chunkId = definition.getChunkIds().get(0);
        WorldPoint location = new WorldPoint((chunkId >> 11) * 8, (chunkId & 2047) * 8, 0);
        int id = definition.getEntranceIds()[0];
        int otherId = RegionDefinition.BOSS_AMOXLIATL.getRegionEntrance().getEntranceIds()[0];
        set(plugin, "gameObjectEntranceIds", java.util.Set.of(id, otherId));
        plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, otherId, location)));
        assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
        assertNull(RegionDefinition.findEntrance(id, location, EntranceTargetType.NPC));
        plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, id, location)));
        computeEntrances(plugin, location);
        assertEquals(1, PluginTestSupport.entrance(plugin).getValidEntrances().size());
        assertSame(definition, PluginTestSupport.entrance(plugin).getValidEntrances().get(0).getDefinition());
    }

    private void computeEntrances(EscapeCrystalNotifyPlugin plugin, WorldPoint location) throws Exception {
        computeEntrances(plugin, location, true);
    }

    private void computeEntrances(EscapeCrystalNotifyPlugin plugin, WorldPoint location, boolean notify) throws Exception {
        set(plugin, "atNotifyRegionId", notify);
        set(plugin, "currentRegionId", location.getRegionID());
        set(plugin, "currentPlaneId", location.getPlane());
        set(plugin, "currentChunkId", LocatedEntrance.computeChunkIdFromWorldPoint(location));
        set(plugin, "currentWorldPoint", location);
        set(plugin, "regionLocationRequirementsMet", PluginTestSupport.invoke(plugin, "meetsRegionLocationRequirements"));
        PluginTestSupport.invoke(plugin, "computeEntranceObjectMetrics");
    }

    @Test
    public void shellbaneNotifiesOnlyInArenaAndHonorsEntranceExclusions() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin(false);
        WorldPoint entrance = new WorldPoint(3176, 2477, 0);
        computeEntrances(plugin, entrance, false);
        assertFalse((boolean) PluginTestSupport.invoke(plugin, "checkAtNotifyLocation"));
        assertTrue(PluginTestSupport.entrance(plugin).isAtEntranceLocation());

        computeEntrances(plugin, new WorldPoint((12682 >> 8) * 64, (12682 & 255) * 64, 0), false);
        assertTrue((boolean) PluginTestSupport.invoke(plugin, "checkAtNotifyLocation"));

        set(plugin, "config", new EscapeCrystalNotifyConfig() {
            @Override public boolean displayBosses() { return false; }
        });
        plugin.onConfigChanged(null);
        computeEntrances(plugin, entrance, false);
        assertFalse(PluginTestSupport.entrance(plugin).isAtEntranceLocation());

        set(plugin, "config", new EscapeCrystalNotifyConfig() {
            @Override public String excludeRegionIds() { return "12582"; }
        });
        plugin.onConfigChanged(null);
        assertFalse(PluginTestSupport.entrance(plugin).isAtEntranceLocation());

        set(plugin, "config", new EscapeCrystalNotifyConfig() {
            @Override public String includeRegionIds() { return "12582"; }
        });
        plugin.onConfigChanged(null);
        assertTrue((boolean) PluginTestSupport.invoke(plugin, "checkAtNotifyLocation")); // Explicit user overrides still work.
    }

    @Test
    public void entranceOnlyRegionsKeepDestinationDeathTypeFiltering() {
        java.util.List<RegionType> bosses = java.util.List.of(RegionType.BOSSES);
        java.util.List<RegionDeathType> unsafe = java.util.List.of(RegionDeathType.UNSAFE);
        assertFalse(RegionDefinition.getRegionIdsFromTypes(bosses, unsafe).contains(12582));
        assertTrue(RegionDefinition.getRegionIdsFromTypes(bosses, unsafe).contains(12682));
        assertTrue(RegionDefinition.getEntranceOnlyRegionIdsFromTypes(bosses, unsafe).contains(12582));
        assertTrue(RegionDefinition.getEntranceOnlyRegionIdsFromTypes(bosses, java.util.List.of()).isEmpty());
        assertTrue(RegionDefinition.getEntranceIdsFromTypes(
            java.util.List.of(EntranceTargetType.GAME_OBJECT), unsafe).contains(58439));
        assertFalse(RegionDefinition.getEntranceIdsFromTypes(
            java.util.List.of(EntranceTargetType.GAME_OBJECT), java.util.List.of()).contains(58439));
    }

    @Test
    public void nearbyEncountersGroupEntrancesAndClearOnLeavingOrLoading() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin(false);
        RegionDefinition region = RegionDefinition.RAIDS_TOMBS_OF_AMASCUT_ENTRANCE;
        EntranceDefinition definition = region.getRegionEntrance();
        int chunk = definition.getChunkIds().get(0);
        WorldPoint location = new WorldPoint((chunk >> 11) * 8, (chunk & 2047) * 8, 0);
        int id = definition.getEntranceIds()[0];
        set(plugin, "gameObjectEntranceIds", java.util.Set.of(id));
        plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, id, location)));
        plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, id, location)));
        computeEntrances(plugin, location);
        assertEquals(2, PluginTestSupport.entrance(plugin).getValidEntrances().size());
        assertEquals(java.util.Set.of(RegionDefinition.RAIDS_TOMBS_OF_AMASCUT), PluginTestSupport.entrance(plugin).getNearbyBosses());
        set(plugin, "atNotifyRegionId", false);
        PluginTestSupport.invoke(plugin, "computeEntranceObjectMetrics");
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
    public void indexedLookupResolvesEveryConfiguredEntranceIdAndLocation() {
        for (RegionDefinition region : RegionDefinition.values()) {
            EntranceDefinition definition = region.getRegionEntrance();
            if (definition == null) continue;
            java.util.List<WorldPoint> locations = new java.util.ArrayList<>();
            if (definition.getChunkIds() != null) {
                for (int chunk : definition.getChunkIds()) {
                    locations.add(new WorldPoint((chunk >> 11) * 8, (chunk & 2047) * 8, 0));
                }
            } else {
                for (int regionId : region.getRegionIds()) {
                    locations.add(new WorldPoint((regionId >> 8) * 64, (regionId & 255) * 64, 0));
                }
            }
            for (int id : definition.getEntranceIds()) {
                for (WorldPoint location : locations) {
                    assertSame(region.name() + " ID " + id + " at " + location, definition,
                        RegionDefinition.findEntrance(id, location, definition.getObjectType()));
                }
                // Entrances matched from any region are found wherever they are seen.
                WorldPoint elsewhere = new WorldPoint(0, 0, 0);
                if (definition.isFromAnyRegion()) assertSame(definition, RegionDefinition.findEntrance(id, elsewhere, definition.getObjectType()));
                else assertNull(RegionDefinition.findEntrance(id, elsewhere, definition.getObjectType()));
            }
        }
        assertNull(RegionDefinition.findEntrance(-1, new WorldPoint(3200, 3200, 0), EntranceTargetType.GAME_OBJECT));
    }

    @Test
    public void tracksAndDespawnsEachDebugTargetTypeWithoutAChunkDefinition() throws Exception {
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
    public void debugEntriesAreTrackedWhileDisabledAndBecomeValidWhenEnabled() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin(false);
        GameObject object = target(GameObject.class, 123);
        plugin.onGameObjectSpawned(event(GameObjectSpawned.class, object));
        assertDebugEntrance(plugin, 123);
        NPC npc = target(NPC.class, 456);
        plugin.onNpcSpawned(new NpcSpawned(npc));
        set(plugin, "atNotifyRegionId", true);
        set(plugin, "currentWorldPoint", new WorldPoint(3200, 3200, 0));
        PluginTestSupport.invoke(plugin, "computeEntranceObjectMetrics");
        assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
        assertTrue(PluginTestSupport.entrance(plugin).getNearbyBosses().isEmpty());

        set(plugin, "config", debugConfig(true));
        plugin.onConfigChanged(null);
        PluginTestSupport.invoke(plugin, "computeEntranceObjectMetrics");
        assertEquals(2, PluginTestSupport.entrance(plugin).getValidEntrances().size());
        assertTrue(PluginTestSupport.entrance(plugin).getNearbyBosses().isEmpty()); // Unmapped debug targets have no boss settings row.

        set(plugin, "config", debugConfig(false));
        plugin.onConfigChanged(null);
        assertEquals(2, PluginTestSupport.entrance(plugin).getPossibleEntrances().values().iterator().next().size());
        assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
        PluginTestSupport.invoke(plugin, "computeEntranceObjectMetrics");
        assertTrue(PluginTestSupport.entrance(plugin).getValidEntrances().isEmpty());
        plugin.onGameObjectDespawned(event(GameObjectDespawned.class, object));
        plugin.onNpcDespawned(new NpcDespawned(npc));
        assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
    }

    @Test
    public void ignoresIdsFromTheWrongField() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin(false);
        plugin.onGameObjectSpawned(event(GameObjectSpawned.class, target(GameObject.class, 456)));
        plugin.onNpcSpawned(new NpcSpawned(target(NPC.class, 123)));
        assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().isEmpty());
    }

    @Test
    public void configChangesReplaceCachedDebugIds() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin(true);
        set(plugin, "config", new EscapeCrystalNotifyConfig() {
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

        set(plugin, "config", new EscapeCrystalNotifyConfig() {
            @Override public boolean enableDebugMode() { return true; }
        });
        plugin.onConfigChanged(null);
        assertTrue(PluginTestSupport.entrance(plugin).getPossibleEntrances().values().stream().allMatch(java.util.List::isEmpty));
    }

    private <T> T event(Class<T> type, Object target) throws Exception {
        T event = type.getDeclaredConstructor().newInstance();
        for (java.lang.reflect.Method method : type.getMethods()) {
            if (method.getName().startsWith("set") && method.getParameterCount() == 1
                && method.getParameterTypes()[0].isInstance(target)) {
                method.invoke(event, target);
                return event;
            }
        }
        throw new IllegalArgumentException("Missing target setter on " + type.getName());
    }

    private void assertDebugEntrance(EscapeCrystalNotifyPlugin plugin, int id) {
        assertEquals(1, PluginTestSupport.entrance(plugin).getPossibleEntrances().size());
        assertEquals(1, PluginTestSupport.entrance(plugin).getPossibleEntrances().values().iterator().next().size());
        LocatedEntrance entrance = PluginTestSupport.entrance(plugin).getPossibleEntrances().values().iterator().next().get(0);
        assertEquals(id, entrance.getInitialTargetId());
        assertTrue(entrance.getDefinition().isDebug());
        assertTrue(entrance.canHighlight());
        assertTrue(entrance.canDeprioritize());
    }

    private EscapeCrystalNotifyPlugin plugin(boolean enabled) throws Exception {
        return plugin(enabled, true);
    }

    private EscapeCrystalNotifyPlugin plugin(boolean enabled, boolean developerMode) throws Exception {
        EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
        EscapeCrystalNotifyConfig config = debugConfig(enabled);
        Client client = (Client) Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class},
            (proxy, method, args) -> method.getName().equals("isInInstancedRegion") ? false : null);
        CrystalTestSupport.installDefault(plugin);
        set(plugin, "config", config);
        set(plugin, "developerMode", developerMode);
        set(plugin, "client", client);
        set(plugin, "crystal3d", new Crystal3d(client, config, PluginTestSupport.visibility(plugin)));
        set(plugin, "teleportNpc", new com.escapecrystalnotify.crystal.teleport.TeleportNpc(client, config));
        set(plugin, "gameObjectEntranceIds", new HashSet<Integer>());
        set(plugin, "npcEntranceIds", new HashSet<Integer>());
        set(plugin, "accountType", HardcoreType.NON_HARDCORE);
        plugin.onConfigChanged(null);
        return plugin;
    }

    private EscapeCrystalNotifyConfig debugConfig(boolean enabled) {
        return new EscapeCrystalNotifyConfig() {
            @Override public boolean enableDebugMode() { return enabled; }
            @Override public String debugEntranceObjects() { return " 123, "; }
            @Override public String debugEntranceNpcs() { return " 456, "; }
        };
    }

    private void set(EscapeCrystalNotifyPlugin plugin, String name, Object value) throws Exception {
        PluginTestSupport.set(plugin, name, value);
    }

    private <T> T target(Class<T> type, int id) {
        return target(type, id, new WorldPoint(3200, 3200, 0));
    }

    private <T> T target(Class<T> type, int id, WorldPoint location) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (proxy, method, args) -> {
                switch (method.getName()) {
                    case "getId": return id;
                    case "getWorldLocation": return location;
                    default: return null;
                }
            }));
    }
}
