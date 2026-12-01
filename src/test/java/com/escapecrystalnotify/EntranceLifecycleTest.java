package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.RegionTargets;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.WallObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.NpcChanged;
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

	@Test
	public void theTableRulesCoverTheSameIdsTheMonitorUsedToList() throws Exception
	{
		assertEquals(Set.of(ObjectID.INFERNO_ENTRANCE, ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE), rule("RESPAWN_IDS"));
		Set<Integer> nightmare = Set.of(NpcID.NIGHTMARE_ENTRY_READY, NpcID.NIGHTMARE_ENTRY_OPEN,
			NpcID.NIGHTMARE_ENTRY_CLOSED_01, NpcID.NIGHTMARE_ENTRY_CLOSED_02, NpcID.NIGHTMARE_ENTRY_CLOSED_03);
		assertEquals(union(nightmare, Set.of(NpcID.VOICE_OF_YAMA_3OP)), rule("DESPAWN_CLEAR_IDS"));
		assertEquals(union(nightmare, Set.of(NpcID.YAMA_THRONE_OCCUPIED)), rule("RECHECK_IDS"));
		// Both Yama regions now recheck, where only the throne's region did before.
		assertEquals(Set.of(15256, 5789, 6045), rule("RECHECK_REGION_IDS"));
	}

	@Test
	public void aRespawnReplacesTheOldCopyAndANpcChangeEndsTheWhisperer()
	{
		int fightCaves = ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE;
		WorldPoint entrance = inChunk(RegionDefinition.BOSS_TZHAAR_FIGHT_CAVES.getRegionEntrance().getChunkIds().get(0));
		PluginTestSupport.component(plugin, RegionTargets.class).refreshEntranceIds(HardcoreType.GROUP_HARDCORE);
		for (int i = 0; i < 2; i++)
		{
			GameObjectSpawned spawned = new GameObjectSpawned();
			spawned.setGameObject(target(GameObject.class, fightCaves, entrance));
			plugin.onGameObjectSpawned(spawned);
		}
		assertEquals(1, count(possible()));

		int[] id = {NpcID.WHISPERER_SPAWN};
		NPC whisperer = (NPC) java.lang.reflect.Proxy.newProxyInstance(NPC.class.getClassLoader(), new Class<?>[]{NPC.class},
			(proxy, method, args) -> method.getName().equals("getId") ? id[0]
				: method.getName().equals("getWorldLocation") ? inRegion(10595) : null);
		plugin.onNpcSpawned(new NpcSpawned(whisperer));
		assertEquals(2, count(possible()));
		id[0] = NpcID.WHISPERER;
		plugin.onNpcChanged(new NpcChanged(whisperer, null));
		assertEquals(1, count(possible()));
	}

	/**
	 * A fresh client loads the login scene before the account type is known. A group-hardcore-only entrance
	 * spawned then is still recorded, and counts once the account type turns out to be group hardcore.
	 */
	@Test
	public void anEntranceSpawnedBeforeTheAccountTypeIsKnownStillCounts()
	{
		RegionTargets targets = PluginTestSupport.component(plugin, RegionTargets.class);
		targets.refreshEntranceIds(HardcoreType.NON_HARDCORE);
		WorldPoint point = inChunk(RegionDefinition.BOSS_TZHAAR_FIGHT_CAVES.getRegionEntrance().getChunkIds().get(0));
		GameObject caves = target(GameObject.class, ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE, point);
		GameObjectSpawned spawned = new GameObjectSpawned();
		spawned.setGameObject(caves);
		plugin.onGameObjectSpawned(spawned);
		assertEquals(1, count(possible()));
		LocatedEntrance entrance = possible().values().iterator().next().get(0);
		assertFalse(targets.countsForAccount(entrance.getDefinition()));

		targets.refreshEntranceIds(HardcoreType.GROUP_HARDCORE);
		assertTrue(targets.countsForAccount(entrance.getDefinition()));
		targets.refreshEntranceIds(HardcoreType.STANDARD_HARDCORE);
		assertFalse(targets.countsForAccount(entrance.getDefinition()));

		// Recorded for every account type, so it is also removed for every account type.
		GameObjectDespawned despawned = new GameObjectDespawned();
		despawned.setGameObject(caves);
		plugin.onGameObjectDespawned(despawned);
		assertTrue(String.valueOf(possible()), possible().isEmpty());
	}

	/** The reload recheck hands back NPCs that already sent a spawn event; each is still recorded once. */
	@Test
	public void anNpcSeenAgainAfterALoadIsRecordedOnce()
	{
		for (int chunkId : RegionDefinition.BOSS_YAMA.getRegionEntrance().getChunkIds())
		{
			NPC throne = target(NPC.class, NpcID.YAMA_THRONE_OCCUPIED, inChunk(chunkId));
			plugin.onNpcSpawned(new NpcSpawned(throne));
			plugin.onNpcSpawned(new NpcSpawned(throne));
			assertEquals("chunk " + chunkId, 1, count(possible()));
			plugin.onNpcDespawned(new NpcDespawned(throne));
			PluginTestSupport.entrance(plugin).reset();
		}
	}

	@Test
	public void theLeviathanBoatIsRemovedWhenItDespawnsUnderItsOtherId()
	{
		WorldPoint boat = inChunk(RegionDefinition.BOSS_THE_LEVIATHAN.getRegionEntrance().getChunkIds().get(0));
		GameObjectSpawned spawned = new GameObjectSpawned();
		spawned.setGameObject(target(GameObject.class, ObjectID.DT2_SCAR_BOAT_CAMP, boat));
		plugin.onGameObjectSpawned(spawned);
		assertEquals(1, count(possible()));
		GameObjectDespawned despawned = new GameObjectDespawned();
		despawned.setGameObject(target(GameObject.class, ObjectID.DT2_SCAR_BOAT_ISLAND, boat));
		plugin.onGameObjectDespawned(despawned);
		assertEquals(0, count(possible()));
	}

	@SuppressWarnings("unchecked")
	private static Set<Integer> rule(String name) throws Exception
	{
		java.lang.reflect.Field field = EntranceMonitor.class.getDeclaredField(name);
		field.setAccessible(true);
		return (Set<Integer>) field.get(null);
	}

	private static Set<Integer> union(Set<Integer> a, Set<Integer> b)
	{
		Set<Integer> all = new java.util.HashSet<>(a);
		all.addAll(b);
		return all;
	}

	static WorldPoint inChunk(int chunkId)
	{
		return new WorldPoint((chunkId >> 11) * 8 + 2, (chunkId & 2047) * 8 + 2, 0);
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
