package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.location.RegionTargets;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.WallObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import org.junit.Test;
import static org.junit.Assert.*;

/** How spawns and despawns add and remove possible entrances, using the real entrance ID lists. */
public class EntranceLifecycleTest
{
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();

	public EntranceLifecycleTest() throws Exception
	{
		CrystalTestSupport.installDefault(plugin);
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		PluginTestSupport.set(plugin, "developerMode", false);
		RegionTargets targets = PluginTestSupport.component(plugin, RegionTargets.class);
		targets.refreshRegions(HardcoreType.STANDARD_HARDCORE);
		targets.refreshEntranceIds(HardcoreType.STANDARD_HARDCORE);
	}

	@Test
	public void theMysteriousFigureFightClearsItsAltar()
	{
		WorldPoint altar = inRegion(RegionDefinition.BOSS_MYSTERIOUS_FIGURE.getRegionIds()[0]);
		GameObjectSpawned spawned = new GameObjectSpawned();
		spawned.setGameObject(target(GameObject.class, ObjectID.DT2_HIDEOUT_ALTAR_OP, altar));
		plugin.onGameObjectSpawned(spawned);
		assertEquals(1, count(possible()));

		plugin.onNpcSpawned(new NpcSpawned(target(NPC.class, NpcID.DT2_PURSUER_HIDEOUT_COMBAT, altar)));
		assertEquals(0, count(possible()));
	}

	@Test
	public void aDespawnRemovesTheCopiesKeptInOtherRegions()
	{
		// The Hydra door is recorded in the Hydra region even when seen from a neighbouring one.
		WallObject door = target(WallObject.class, ObjectID.KARUULM_HYDRA_ROOM_DOOR, inRegion(5535));
		WallObjectSpawned spawned = new WallObjectSpawned();
		spawned.setWallObject(door);
		plugin.onWallObjectSpawned(spawned);
		assertEquals(List.of(5536), List.copyOf(possible().keySet()));

		WallObjectDespawned despawned = new WallObjectDespawned();
		despawned.setWallObject(door);
		plugin.onWallObjectDespawned(despawned);
		assertTrue(String.valueOf(possible()), possible().isEmpty());

		NPC whisperer = target(NPC.class, NpcID.WHISPERER_SPAWN, inRegion(10594));
		plugin.onNpcSpawned(new NpcSpawned(whisperer));
		assertEquals(String.valueOf(possible()), List.of(10595), List.copyOf(possible().keySet()));
		plugin.onNpcDespawned(new NpcDespawned(whisperer));
		assertTrue(String.valueOf(possible()), possible().isEmpty());
	}

	static WorldPoint inRegion(int regionId)
	{
		return new WorldPoint((regionId >> 8) * 64 + 8, (regionId & 255) * 64 + 8, 0);
	}

	Map<Integer, List<LocatedEntrance>> possible()
	{
		return PluginTestSupport.entrance(plugin).getPossibleEntrances();
	}

	static int count(Map<Integer, List<LocatedEntrance>> entrances)
	{
		return entrances.values().stream().mapToInt(List::size).sum();
	}

	static <T> T target(Class<T> type, int id, WorldPoint location)
	{
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
			(proxy, method, args) -> {
				switch (method.getName())
				{
					case "getId": return id;
					case "getWorldLocation": return location;
					default: return null;
				}
			}));
	}
}
