package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.entrances.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.monitors.SelectedRegions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.IndexedObjectSet;
import net.runelite.api.NPC;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import org.junit.Test;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static com.escapecrystalnotify.EntranceLifecycleTest.count;
import static com.escapecrystalnotify.EntranceLifecycleTest.inChunk;
import static com.escapecrystalnotify.EntranceLifecycleTest.inRegion;
import static com.escapecrystalnotify.testing.Stubs.located;
import static org.junit.Assert.*;

/**
 * How entrances leave the possible list: each removal rule takes exactly the entrances it is meant to and
 * leaves every other one alone. Uses the real area table and entrance rules.
 */
public class EntranceRemovalTest
{
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final List<NPC> sceneNpcs = new ArrayList<>();
	private GameState gameState = GameState.LOGGED_IN;

	public EntranceRemovalTest() throws Exception
	{
		CrystalTestSupport.installDefault(plugin);
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		PluginTestSupport.set(plugin, "developerMode", false);
		PluginTestSupport.set(plugin, "client", client());
		SelectedRegions selectedRegions = PluginTestSupport.component(plugin, SelectedRegions.class);
		selectedRegions.refresh(HardcoreType.GROUP_HARDCORE, Set.of());
		PluginTestSupport.set(plugin, "accountType", HardcoreType.GROUP_HARDCORE);
	}

	@Test
	public void anNpcDespawnRemovesOnlyThatNpcsEntrance()
	{
		NPC whisperer = npc(NpcID.WHISPERER_SPAWN, inRegion(10595));
		NPC throne = npc(NpcID.YAMA_THRONE_OCCUPIED, inChunk(first(SupportedAreas.BOSS_YAMA.definition())));
		plugin.onNpcSpawned(new NpcSpawned(whisperer));
		plugin.onNpcSpawned(new NpcSpawned(throne));
		assertEquals(2, count(possible()));

		plugin.onNpcDespawned(new NpcDespawned(throne));
		assertEquals(List.of(NpcID.WHISPERER_SPAWN), ids());
		plugin.onNpcDespawned(new NpcDespawned(npc(NpcID.WHISPERER, inRegion(10595))));
		assertEquals("A despawn of an ID that is no entrance", List.of(NpcID.WHISPERER_SPAWN), ids());
	}

	@Test
	public void anObjectDespawnRemovesOnlyThatObjectsEntrance()
	{
		GameObject inferno = object(ObjectID.INFERNO_ENTRANCE, inChunk(first(SupportedAreas.BOSS_INFERNO.definition())));
		GameObject caves = object(ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE, inChunk(first(SupportedAreas.BOSS_TZHAAR_FIGHT_CAVES.definition())));
		spawn(inferno);
		spawn(caves);
		assertEquals(2, count(possible()));

		despawn(object(ObjectID.INFERNO_ENTRANCE + 7, inChunk(first(SupportedAreas.BOSS_INFERNO.definition()))));
		assertEquals("A despawn of an ID that is no entrance", 2, count(possible()));
		despawn(caves);
		assertEquals(List.of(ObjectID.INFERNO_ENTRANCE), ids());
	}

	/** Two raid doorways share an ID and a region; only the one that despawned is removed. */
	@Test
	public void aDespawnRemovesOnlyThatObjectNotOthersWithItsId()
	{
		WorldPoint lobby = inRegion(12889);
		GameObject near = object(ObjectID.RAIDS_DOORWAY, lobby);
		GameObject far = object(ObjectID.RAIDS_DOORWAY, lobby.dx(9));
		spawn(near);
		spawn(far);
		assertEquals(2, count(possible()));
		despawn(far);
		assertEquals(1, count(possible()));
		assertTrue(possible().get(0).getTarget().refersTo(near));
	}

	/**
	 * The Inferno entrance respawns in place, and the game may send the old copy's despawn after the new spawn: a
	 * despawn of its ID removes every copy in its region, but not one in another region.
	 */
	@Test
	public void aRespawningIdIsRemovedFromItsWholeRegion()
	{
		WorldPoint inferno = inChunk(first(SupportedAreas.BOSS_INFERNO.definition()));
		GameObject old = object(ObjectID.INFERNO_ENTRANCE, inferno);
		spawn(old);
		spawn(object(ObjectID.INFERNO_ENTRANCE, inferno));
		assertEquals("The new copy replaced the old one", 1, count(possible()));
		despawn(old);
		assertEquals(0, count(possible()));

		spawn(object(ObjectID.INFERNO_ENTRANCE, inferno));
		despawn(object(ObjectID.INFERNO_ENTRANCE, inRegion(1234)));
		assertEquals("A despawn in another region", 1, count(possible()));
	}

	/** A copy of a respawning ID that is no entrance, or is in another region, leaves the recorded one alone. */
	@Test
	public void aRespawningIdSeenElsewhereKeepsTheRecordedCopy()
	{
		spawn(object(ObjectID.INFERNO_ENTRANCE, inChunk(first(SupportedAreas.BOSS_INFERNO.definition()))));
		spawn(object(ObjectID.INFERNO_ENTRANCE, inRegion(12850)));
		assertEquals(List.of(ObjectID.INFERNO_ENTRANCE), ids());
	}

	/**
	 * The overlay and menu read the valid list every frame, so whatever removes an entrance from the possible list
	 * removes it from the valid list at once, not at the next tick.
	 */
	@Test
	public void everyRemovalAlsoLeavesTheValidList() throws Exception
	{
		PluginTestSupport.set(plugin, "inWarningRegion", true);
		WorldPoint infernoAt = inChunk(first(SupportedAreas.BOSS_INFERNO.definition()));
		PluginTestSupport.set(plugin, "worldPoint", infernoAt.dx(1));

		GameObject inferno = object(ObjectID.INFERNO_ENTRANCE, infernoAt);
		spawn(inferno);
		monitor().update();
		assertEquals(1, monitor().getValidEntrances().size());
		despawn(inferno);
		assertTrue("Despawned", monitor().getValidEntrances().isEmpty());

		WorldPoint altar = inRegion(SupportedAreas.BOSS_MYSTERIOUS_FIGURE.definition().getRegionIds()[0]);
		PluginTestSupport.set(plugin, "worldPoint", altar.dx(1));
		spawn(object(ObjectID.DT2_HIDEOUT_ALTAR_OP, altar));
		monitor().update();
		assertEquals(1, monitor().getValidEntrances().size());
		plugin.onNpcSpawned(new NpcSpawned(npc(NpcID.DT2_PURSUER_HIDEOUT_COMBAT, altar.dx(3))));
		assertTrue("Ended by a fight", monitor().getValidEntrances().isEmpty());

		WorldPoint boat = inChunk(first(SupportedAreas.BOSS_THE_LEVIATHAN.definition()));
		PluginTestSupport.set(plugin, "worldPoint", boat.dx(1));
		spawn(object(ObjectID.DT2_SCAR_BOAT_CAMP, boat));
		monitor().update();
		assertEquals(1, monitor().getValidEntrances().size());
		despawn(object(ObjectID.DT2_SCAR_BOAT_ISLAND, boat));
		assertTrue("Despawned under another ID", monitor().getValidEntrances().isEmpty());
	}

	/**
	 * The Abyssal Nexus eyes swap between objects every few ticks. The new eye is valid as soon as it spawns, so the
	 * overlay never goes a frame without it; while a scene loads, it waits for the tick.
	 */
	@Test
	public void aSwappedEntranceObjectStaysValidWithoutATick() throws Exception
	{
		WorldPoint eyes = inChunk(first(SupportedAreas.BOSS_ABYSSAL_SIRE.definition()));
		PluginTestSupport.set(plugin, "inWarningRegion", true);
		PluginTestSupport.set(plugin, "worldPoint", eyes);
		// Sets the region too: the eyes only count while the player is in theirs.
		PluginTestSupport.set(plugin, "chunkId", first(SupportedAreas.BOSS_ABYSSAL_SIRE.definition()));

		GameObject yellow = object(ObjectID.NEXUS_EYE_YELLOW_MIDDLE, eyes);
		spawn(yellow);
		assertEquals("Valid on spawn", 1, monitor().getValidEntrances().size());
		despawn(yellow);
		spawn(object(ObjectID.NEXUS_EYE_GREEN_MIDDLE, eyes));
		assertEquals(1, monitor().getValidEntrances().size());
		assertEquals(ObjectID.NEXUS_EYE_GREEN_MIDDLE, monitor().getValidEntrances().get(0).getTarget().getId());

		gameState = GameState.LOADING;
		monitor().onGameStateChanged(GameState.LOADING);
		spawn(yellow);
		assertTrue("Not while loading", monitor().getValidEntrances().isEmpty());
		monitor().update();
		assertEquals(1, monitor().getValidEntrances().size());
	}

	/** The Leviathan boat despawns under another ID; that removes the boat and nothing else. */
	@Test
	public void aDespawnUnderAnotherIdRemovesOnlyItsOwnEntrance()
	{
		spawn(object(ObjectID.DT2_SCAR_BOAT_CAMP, inChunk(first(SupportedAreas.BOSS_THE_LEVIATHAN.definition()))));
		spawn(object(ObjectID.INFERNO_ENTRANCE, inChunk(first(SupportedAreas.BOSS_INFERNO.definition()))));
		despawn(object(ObjectID.DT2_SCAR_BOAT_ISLAND, inChunk(first(SupportedAreas.BOSS_THE_LEVIATHAN.definition()))));
		assertEquals(List.of(ObjectID.INFERNO_ENTRANCE), ids());
	}

	/** The Mysterious Figure's fight starting ends its altar's entrance, and nothing else. */
	@Test
	public void anEndingNpcRemovesOnlyItsOwnEntrance()
	{
		WorldPoint altar = inRegion(SupportedAreas.BOSS_MYSTERIOUS_FIGURE.definition().getRegionIds()[0]);
		spawn(object(ObjectID.DT2_HIDEOUT_ALTAR_OP, altar));
		spawn(object(ObjectID.INFERNO_ENTRANCE, inChunk(first(SupportedAreas.BOSS_INFERNO.definition()))));
		plugin.onNpcSpawned(new NpcSpawned(npc(NpcID.DT2_PURSUER_HIDEOUT_COMBAT, altar)));
		assertEquals(List.of(ObjectID.INFERNO_ENTRANCE), ids());
	}

	/** Nightmare's entry NPCs are cleared on despawn: one despawning removes every recorded copy of its ID. */
	@Test
	public void aClearedOnDespawnIdRemovesEveryCopy()
	{
		int[] chunks = SupportedAreas.BOSS_NIGHTMARE.definition().getEntrance().getFoundInChunkIds().stream().mapToInt(Integer::intValue).toArray();
		NPC one = npc(NpcID.NIGHTMARE_ENTRY_READY, inChunk(chunks[0]));
		NPC two = npc(NpcID.NIGHTMARE_ENTRY_READY, inChunk(chunks[1]));
		spawn(object(ObjectID.INFERNO_ENTRANCE, inChunk(first(SupportedAreas.BOSS_INFERNO.definition()))));
		plugin.onNpcSpawned(new NpcSpawned(one));
		plugin.onNpcSpawned(new NpcSpawned(two));
		assertEquals(3, count(possible()));
		plugin.onNpcDespawned(new NpcDespawned(one));
		assertEquals(List.of(ObjectID.INFERNO_ENTRANCE), ids());
	}

	@Test
	public void clearingAnIdRemovesOnlyThatId()
	{
		spawn(object(ObjectID.INFERNO_ENTRANCE, inChunk(first(SupportedAreas.BOSS_INFERNO.definition()))));
		spawn(object(ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE, inChunk(first(SupportedAreas.BOSS_TZHAAR_FIGHT_CAVES.definition()))));
		monitor().clearPossibleEntranceId(ObjectID.INFERNO_ENTRANCE);
		assertEquals(List.of(ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE), ids());
	}

	/** A new scene or the login screen clears every entrance; other game states keep them. */
	@Test
	public void onlyALoadOrTheLoginScreenClearsTheEntrances()
	{
		spawn(object(ObjectID.INFERNO_ENTRANCE, inChunk(first(SupportedAreas.BOSS_INFERNO.definition()))));
		for (GameState state : new GameState[]{GameState.LOGGED_IN, GameState.HOPPING, GameState.LOGGING_IN,
			GameState.CONNECTION_LOST})
		{
			monitor().onGameStateChanged(state);
			assertEquals(String.valueOf(state), 1, count(possible()));
		}
		monitor().onGameStateChanged(GameState.LOADING);
		assertEquals(0, count(possible()));
		spawn(object(ObjectID.INFERNO_ENTRANCE, inChunk(first(SupportedAreas.BOSS_INFERNO.definition()))));
		monitor().onGameStateChanged(GameState.LOGIN_SCREEN);
		assertEquals(0, count(possible()));
	}

	@Test
	public void resetClearsEverythingAndTellsTheListener()
	{
		List<Set<AreaDefinition>> told = new ArrayList<>();
		monitor().setNearbyBossesListener(told::add);
		spawn(object(ObjectID.INFERNO_ENTRANCE, inChunk(first(SupportedAreas.BOSS_INFERNO.definition()))));
		monitor().getValidEntrances().add(possible().get(0));
		try
		{
			java.lang.reflect.Field field = EntranceMonitor.class.getDeclaredField("nearbyBosses");
			field.setAccessible(true);
			field.set(monitor(), Set.of(SupportedAreas.BOSS_INFERNO.definition()));
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
		monitor().reset();
		assertTrue(possible().isEmpty());
		assertTrue(monitor().getValidEntrances().isEmpty());
		assertEquals(Set.of(), monitor().getNearbyBosses());
		assertEquals(List.of(Set.of()), told);
	}

	/**
	 * After a load or the login screen, the NPCs still standing in the scene are handed back once so they can be
	 * recorded again, wherever the player was before the load: entrance NPCs, and NPCs whose spawn ends an
	 * entrance. Other NPCs are not.
	 */
	@Test
	public void npcsStandingAfterALoadAreRecheckedOnce() throws Exception
	{
		int chunk = SupportedAreas.BOSS_NIGHTMARE.definition().getEntrance().getFoundInChunkIds().get(0);
		NPC entry = npc(NpcID.NIGHTMARE_ENTRY_READY, inChunk(chunk));
		NPC whisperer = npc(NpcID.WHISPERER_SPAWN, inRegion(10595));
		NPC fight = npc(NpcID.DT2_PURSUER_HIDEOUT_COMBAT, inRegion(12432));
		sceneNpcs.add(entry);
		sceneNpcs.add(npc(NpcID.WHISPERER, inChunk(chunk)));
		sceneNpcs.add(null);
		sceneNpcs.add(whisperer);
		sceneNpcs.add(fight);
		PluginTestSupport.set(plugin, "regionId", 1234);

		assertEquals("Nothing loaded yet", List.of(), monitor().takeNpcsToRecheck());
		for (GameState state : new GameState[]{GameState.LOADING, GameState.LOGIN_SCREEN})
		{
			monitor().onGameStateChanged(state);
			List<NPC> rechecked = monitor().takeNpcsToRecheck();
			assertEquals(String.valueOf(state), 3, rechecked.size());
			assertSame(entry, rechecked.get(0));
			assertSame(whisperer, rechecked.get(1));
			assertSame(fight, rechecked.get(2));
			assertEquals("Only once per load", List.of(), monitor().takeNpcsToRecheck());
		}
		monitor().onGameStateChanged(GameState.LOGGED_IN);
		assertEquals("No load, no recheck", List.of(), monitor().takeNpcsToRecheck());
	}

	/**
	 * A fight that is already under way when the scene reloads: the altar is sent again while loading, and the
	 * recheck of the fight's NPC ends it again.
	 */
	@Test
	public void aFightStillUnderWayAfterAReloadEndsItsEntranceAgain() throws Exception
	{
		WorldPoint altar = inRegion(SupportedAreas.BOSS_MYSTERIOUS_FIGURE.definition().getRegionIds()[0]);
		NPC fight = npc(NpcID.DT2_PURSUER_HIDEOUT_COMBAT, altar.dx(3));
		sceneNpcs.add(fight);
		monitor().onGameStateChanged(GameState.LOADING);
		spawn(object(ObjectID.DT2_HIDEOUT_ALTAR_OP, altar));
		assertEquals(1, count(possible()));
		for (NPC npc : monitor().takeNpcsToRecheck()) plugin.onNpcSpawned(new NpcSpawned(npc));
		assertEquals(0, count(possible()));
	}

	/** Each tick rebuilds the valid list from scratch, and drops an entrance whose NPC changed into something else. */
	@Test
	public void eachTickRebuildsTheValidEntrances() throws Exception
	{
		WorldPoint at = inChunk(first(SupportedAreas.BOSS_INFERNO.definition()));
		spawn(object(ObjectID.INFERNO_ENTRANCE, at));
		int[] whispererId = {NpcID.WHISPERER_SPAWN};
		NPC whisperer = answering(NPC.class, (name, args) -> name.equals("getId") ? whispererId[0]
				: name.equals("getWorldLocation") ? at.dx(2) : null);
		plugin.onNpcSpawned(new NpcSpawned(whisperer));
		PluginTestSupport.set(plugin, "inWarningRegion", true);
		PluginTestSupport.set(plugin, "worldPoint", at.dx(1));

		monitor().update();
		monitor().update();
		assertEquals("Not doubled by a second tick", 2, monitor().getValidEntrances().size());

		whispererId[0] = NpcID.WHISPERER;
		monitor().update();
		assertEquals(1, monitor().getValidEntrances().size());
		assertEquals(ObjectID.INFERNO_ENTRANCE, monitor().getValidEntrances().get(0).getTarget().getId());

		PluginTestSupport.set(plugin, "inWarningRegion", false);
		monitor().update();
		assertTrue("Away from any entrance location", monitor().getValidEntrances().isEmpty());
	}

	private EntranceMonitor monitor()
	{
		return PluginTestSupport.entrance(plugin);
	}

	private List<LocatedEntrance> possible()
	{
		return monitor().getPossibleEntrances();
	}

	private List<Integer> ids()
	{
		List<Integer> ids = new ArrayList<>();
		possible().forEach(e -> ids.add(e.getTarget().getId()));
		return ids;
	}

	private void spawn(GameObject object)
	{
		GameObjectSpawned event = new GameObjectSpawned();
		event.setGameObject(object);
		plugin.onGameObjectSpawned(event);
	}

	private void despawn(GameObject object)
	{
		GameObjectDespawned event = new GameObjectDespawned();
		event.setGameObject(object);
		plugin.onGameObjectDespawned(event);
	}

	private static int first(AreaDefinition area)
	{
		return area.getEntrance().getFoundInChunkIds().get(0);
	}

	private static GameObject object(int id, WorldPoint at)
	{
		return located(GameObject.class, id, at);
	}

	private static NPC npc(int id, WorldPoint at)
	{
		return located(NPC.class, id, at);
	}

	private Client client()
	{
		WorldView view = answering(WorldView.class, (name, args) -> name.equals("npcs") ? npcSet() : null);
		return PluginTestSupport.fakeClient((proxy, method, args) -> method.getName().equals("getTopLevelWorldView") ? view
			: method.getName().equals("getGameState") ? gameState : null);
	}

	private IndexedObjectSet<NPC> npcSet()
	{
		return new IndexedObjectSet<NPC>()
		{
			@Override
			public NPC byIndex(int index)
			{
				return sceneNpcs.get(index);
			}

			@Override
			public java.util.Iterator<NPC> iterator()
			{
				return sceneNpcs.iterator();
			}
		};
	}
}
