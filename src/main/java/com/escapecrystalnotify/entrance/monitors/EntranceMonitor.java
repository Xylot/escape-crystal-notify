package com.escapecrystalnotify.entrance.monitors;

import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.entrance.EntranceDefinition;
import com.escapecrystalnotify.entrance.EntranceTarget;
import com.escapecrystalnotify.entrance.EntranceTargetType;
import com.escapecrystalnotify.entrance.VarbitConstraints;
import com.escapecrystalnotify.location.RegionTargets;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.regions.Encounters;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.util.RealMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.Setter;
import net.runelite.api.Client;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.TileObject;
import net.runelite.api.WallObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;

/**
 * Tracks the boss and dungeon entrances around the player. Spawn and despawn events build the list of
 * possible entrances; {@link #computeEntranceObjectMetrics()} runs each game tick to pick the valid ones.
 */
@Singleton
public class EntranceMonitor
{
	/** The Yama region with the throne, one of the encounter's two regions. */
	private static final int YAMA_REGION_ID = 6045;
	private static final Set<Integer> LEVIATHAN_BOAT_REGION_IDS = RegionDefinition.BOSS_THE_LEVIATHAN_ENTRANCE.getRegionIdSet();
	private static final Set<Integer> HYDRA_ENTRANCE_IDS = Arrays.stream(RegionDefinition.BOSS_HYDRA.getRegionEntrance().getEntranceIds())
		.boxed().collect(Collectors.toUnmodifiableSet());
	private static final Set<Integer> ENTRANCE_CLEAR_REQUIRED_IDS = Set.of(ObjectID.INFERNO_ENTRANCE, ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE);
	private static final Set<Integer> NPC_ENTRANCE_FORCE_CLEAR_IDS = Set.of(NpcID.NIGHTMARE_ENTRY_READY, NpcID.NIGHTMARE_ENTRY_OPEN,
		NpcID.NIGHTMARE_ENTRY_CLOSED_01, NpcID.NIGHTMARE_ENTRY_CLOSED_02, NpcID.NIGHTMARE_ENTRY_CLOSED_03, NpcID.VOICE_OF_YAMA_3OP);
	private static final Set<Integer> NPC_ENTRANCE_AUTO_RECHECK_ON_LOAD_REGION_IDS = Set.of(YAMA_REGION_ID,
		RegionDefinition.BOSS_NIGHTMARE_ENTRANCE.getRegionIds()[0]);
	private static final Set<Integer> NPC_ENTRANCE_AUTO_RECHECK_ON_LOAD_NPC_IDS = Set.of(NpcID.NIGHTMARE_ENTRY_READY, NpcID.NIGHTMARE_ENTRY_OPEN,
		NpcID.NIGHTMARE_ENTRY_CLOSED_01, NpcID.NIGHTMARE_ENTRY_CLOSED_02, NpcID.NIGHTMARE_ENTRY_CLOSED_03, NpcID.YAMA_THRONE_OCCUPIED);
	private static final Set<Integer> WHISPERER_ENTRANCE_REGION_IDS = RegionDefinition.BOSS_THE_WHISPERER.getRegionIdSet();
	private static final Set<Integer> HYDRA_ENTRANCE_REGION_IDS = RegionDefinition.BOSS_HYDRA.getRegionIdSet();

	@Inject
	private Client client;
	@Inject
	private DebugMode debugMode;
	@Inject
	private LocationMonitor location;
	@Inject
	private RegionTargets targets;

	@Getter
	private Map<Integer, List<LocatedEntrance>> possibleEntrances = new HashMap<>();
	@Getter
	private List<LocatedEntrance> validEntrances = new ArrayList<>();
	@Getter
	private Set<RegionDefinition> nearbyBosses = Collections.emptySet();
	private boolean recheckLocalNpcs = false;
	/** Told about each change to {@link #getNearbyBosses()}, on the client thread. */
	@Setter
	private Consumer<Set<RegionDefinition>> nearbyBossesListener;

	public void onGameObjectSpawned(GameObject spawnedObject)
	{
		Spawn spawn = spawn(new EntranceTarget(spawnedObject), spawnedObject.getWorldLocation(), spawnedObject.getLocalLocation());
		if (spawn == null) return;
		// These entrances respawn in place, so the copy that spawned before is replaced, not kept.
		if (ENTRANCE_CLEAR_REQUIRED_IDS.contains(spawn.id)) clearPossibleEntranceId(spawn.id);
		spawn.addHere();
	}

	public void onGameObjectDespawned(GameObject despawnedObject)
	{
		if (isEntranceObjectId(despawnedObject.getId()))
		{
			if (ENTRANCE_CLEAR_REQUIRED_IDS.contains(despawnedObject.getId()))
			{
				clearPossibleEntranceId(despawnedObject.getId());
			}
			removeDespawnedEntrance(despawnedObject);
		}
		// The Leviathan boat despawns with a different ID from the one that spawned.
		else if (despawnedObject.getId() == ObjectID.DT2_SCAR_BOAT_ISLAND)
		{
			possibleEntrances.keySet().removeAll(LEVIATHAN_BOAT_REGION_IDS);
		}
	}

	public void onDecorativeObjectSpawned(DecorativeObject spawnedObject)
	{
		Spawn spawn = spawn(new EntranceTarget(spawnedObject), spawnedObject.getWorldLocation(), spawnedObject.getLocalLocation());
		if (spawn != null) spawn.addHere();
	}

	public void onDecorativeObjectDespawned(DecorativeObject despawnedObject)
	{
		if (isEntranceObjectId(despawnedObject.getId())) removeDespawnedEntrance(despawnedObject);
	}

	public void onWallObjectSpawned(WallObject spawnedObject)
	{
		Spawn spawn = spawn(new EntranceTarget(spawnedObject), spawnedObject.getWorldLocation(), spawnedObject.getLocalLocation());
		if (spawn == null) return;
		if (!spawn.debug && HYDRA_ENTRANCE_IDS.contains(spawn.id))
		{
			// The Hydra door is warned about from every Hydra region, wherever it was seen.
			spawn.addTo(HYDRA_ENTRANCE_REGION_IDS, RegionDefinition.BOSS_HYDRA.getRegionEntrance());
		}
		else
		{
			spawn.addHere();
		}
	}

	public void onWallObjectDespawned(WallObject despawnedObject)
	{
		if (isEntranceObjectId(despawnedObject.getId())) removeDespawnedEntrance(despawnedObject);
	}

	public void onNpcSpawned(NPC spawnedNpc)
	{
		if (spawnedNpc.getId() == NpcID.DT2_PURSUER_HIDEOUT_COMBAT)
		{
			// The Mysterious Figure fight has started, so its altar is no longer an entrance. The figure is
			// not an entrance itself, so this is checked before the entrance lookup.
			clearPossibleEntranceId(ObjectID.DT2_HIDEOUT_ALTAR_OP);
			return;
		}
		Spawn spawn = spawn(new EntranceTarget(spawnedNpc), spawnedNpc.getWorldLocation(), spawnedNpc.getLocalLocation());
		if (spawn == null) return;
		if (spawn.debug)
		{
			spawn.addHere();
		}
		else if (spawn.id == NpcID.WHISPERER_SPAWN)
		{
			spawn.addTo(WHISPERER_ENTRANCE_REGION_IDS, RegionDefinition.BOSS_THE_WHISPERER.getRegionEntrance());
		}
		else
		{
			spawn.addHere();
		}
	}

	public void onNpcDespawned(NPC despawnedNpc)
	{
		if (NPC_ENTRANCE_FORCE_CLEAR_IDS.contains(despawnedNpc.getId()))
		{
			clearPossibleEntranceId(despawnedNpc.getId());
			return;
		}

		if (targets.getNpcEntranceIds().contains(despawnedNpc.getId()) || isDebugEntranceNpcId(despawnedNpc.getId()))
		{
			WorldPoint locatedWorldPoint = RealMap.location(despawnedNpc.getWorldView(), despawnedNpc.getWorldLocation(), despawnedNpc.getLocalLocation());
			removeEntrance(locatedWorldPoint.getRegionID(), despawnedNpc.getId());
			removeCopiesOf(despawnedNpc);
		}
	}

	public void onNpcChanged(NPC changedNpc)
	{
		if (changedNpc.getId() == NpcID.WHISPERER || changedNpc.getId() == NpcID.WHISPERER_QUEST)
		{
			this.clearPossibleChangedEntranceId(NpcID.WHISPERER_SPAWN);
		}
	}

	/**
	 * Locates a spawned object or NPC and finds its definition, or returns null when it is neither a
	 * listed entrance for this account nor a debug entrance.
	 */
	private Spawn spawn(EntranceTarget target, WorldPoint worldPoint, LocalPoint localPoint)
	{
		int id = target.getId();
		boolean npc = target.getNpc() != null;
		boolean listed = (npc ? targets.getNpcEntranceIds() : targets.getGameObjectEntranceIds()).contains(id);
		boolean debug = !listed && (npc ? isDebugEntranceNpcId(id) : isDebugEntranceObjectId(id));
		if (!listed && !debug) return null;
		WorldPoint point = RealMap.location(target.getWorldView(), worldPoint, localPoint);
		EntranceDefinition definition = debug ? EntranceDefinition.debug(id)
			: RegionDefinition.findEntrance(id, point, npc ? EntranceTargetType.NPC : EntranceTargetType.GAME_OBJECT);
		return new Spawn(target, id, point, debug, definition);
	}

	/** A spawned entrance object or NPC, located on the real map. */
	private final class Spawn
	{
		final EntranceTarget target;
		final int id;
		final WorldPoint point;
		final boolean debug;
		final EntranceDefinition definition;

		Spawn(EntranceTarget target, int id, WorldPoint point, boolean debug, EntranceDefinition definition)
		{
			this.target = target;
			this.id = id;
			this.point = point;
			this.debug = debug;
			this.definition = definition;
		}

		/** Records the entrance in the region it spawned in. */
		void addHere()
		{
			addPossibleEntrance(point.getRegionID(), new LocatedEntrance(target, definition, point, id));
		}

		/** Records the entrance in each of these regions, so it is warned about from all of them. */
		void addTo(Set<Integer> regionIds, EntranceDefinition definition)
		{
			for (int regionId : regionIds)
			{
				addPossibleEntrance(regionId, new LocatedEntrance(target, definition, point, id));
			}
		}
	}

	public void onGameStateChanged(GameState state)
	{
		if (state != GameState.LOGIN_SCREEN && state != GameState.LOADING) return;

		this.possibleEntrances.clear();
		resetLocatedEntrance();

		if (NPC_ENTRANCE_AUTO_RECHECK_ON_LOAD_REGION_IDS.contains(location.getCurrentRegionId()))
		{
			this.recheckLocalNpcs = true;
		}
	}

	/**
	 * Some entrance NPCs are already spawned when a region finishes loading, so they never send a spawn event.
	 * Returns them once after a load so they can be handled as new spawns.
	 */
	public List<NPC> takeNpcsToRecheck()
	{
		if (!this.recheckLocalNpcs) return Collections.emptyList();

		this.recheckLocalNpcs = false;

		List<NPC> npcs = new ArrayList<>();
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			if (npc != null && NPC_ENTRANCE_AUTO_RECHECK_ON_LOAD_NPC_IDS.contains(npc.getId()))
			{
				npcs.add(npc);
			}
		}
		return npcs;
	}

	public boolean isAtEntranceLocation()
	{
		return location.isAtNotifyRegionId() || (!location.isAtSafeRegionId()
			&& targets.getEntranceOnlyRegionIds().contains(location.getCurrentRegionId())
			&& location.isRegionLocationRequirementsMet());
	}

	public void computeEntranceObjectMetrics()
	{
		if (location.getCurrentRegionId() == YAMA_REGION_ID)
		{
			this.clearPossibleChangedEntranceId(NpcID.YAMA_THRONE_OCCUPIED);
		}

		if (!isAtEntranceLocation() && !location.isInTzhaarEntranceRegion())
		{
			resetLocatedEntrance();
			return;
		}

		location.ensureWorldPoint();
		WorldPoint currentWorldPoint = location.getCurrentWorldPoint();
		Player currentPlayer = location.getCurrentPlayer();

		this.validEntrances.clear();
		ClosestChoice closest = new ClosestChoice(currentWorldPoint, currentPlayer != null ? currentPlayer.getWorldView() : null);
		for (List<LocatedEntrance> entrances : this.possibleEntrances.values())
		{
			for (LocatedEntrance entrance : entrances)
			{
				if (!isValid(entrance, currentWorldPoint)) continue;
				if (entrance.getDefinition().isClosest()) closest.offer(entrance);
				else this.validEntrances.add(entrance);
			}
		}

		Set<RegionDefinition> nearby = EnumSet.noneOf(RegionDefinition.class);
		for (LocatedEntrance entrance : this.validEntrances)
		{
			RegionDefinition encounter = Encounters.forEntrance(entrance.getDefinition());
			if (encounter != null) nearby.add(encounter);
		}
		updateNearbyBosses(nearby);
	}

	/** True when the entrance counts where the player is now: right debug mode, chunk, side, floor and varbits. */
	private boolean isValid(LocatedEntrance entrance, WorldPoint playerPoint)
	{
		return !(entrance.getDefinition().isDebug() && !debugMode.isEnabled())
			&& entrance.isEntranceInValidChunk()
			&& !entrance.hasMoved()
			&& !entrance.isPlayerPastEntrance(playerPoint)
			&& entrance.matchesPlayerPlane(location.getCurrentPlaneId())
			&& VarbitConstraints.matches(client, entrance.getDefinition().getVarbitConstraints());
	}

	/**
	 * For entrances marked closest, keeps only the nearest copy of each ID on the player's floor and world
	 * view. A nearer copy takes the place of the first one in the list; on a tie the first copy stays.
	 */
	private final class ClosestChoice
	{
		private final WorldPoint playerPoint;
		private final WorldView playerView;
		private final Map<Integer, Integer> distances = new HashMap<>();
		private final Map<Integer, Integer> indices = new HashMap<>();

		ClosestChoice(WorldPoint playerPoint, WorldView playerView)
		{
			this.playerPoint = playerPoint;
			this.playerView = playerView;
		}

		void offer(LocatedEntrance entrance)
		{
			EntranceTarget target = entrance.getTarget();
			int id = target.getId();
			WorldPoint targetLocation = target.getWorldLocation();
			if (playerView != null && target.getWorldView() != playerView) return;
			if (targetLocation == null || playerPoint == null) return;

			int targetZ = target.getZ();
			if (targetZ != -1 && targetZ != location.getCurrentZ()) return;
			if (targetZ == -1 && targetLocation.getPlane() != location.getCurrentPlaneId()) return;

			int distance = playerPoint.distanceTo(targetLocation);
			if (distance >= distances.getOrDefault(id, Integer.MAX_VALUE)) return;
			distances.put(id, distance);

			Integer index = indices.get(id);
			if (index != null)
			{
				validEntrances.set(index, entrance);
				return;
			}
			indices.put(id, validEntrances.size());
			validEntrances.add(entrance);
		}
	}

	/** Drops debug entrances that the current debug settings no longer cover. */
	public void refreshDebugEntrances()
	{
		Predicate<LocatedEntrance> inactiveDebugEntrance = entrance ->
			entrance.getDefinition().isDebug() && !(entrance.getTarget().getNpc() == null
				? isDebugEntranceObjectId(entrance.getInitialTargetId())
				: isDebugEntranceNpcId(entrance.getInitialTargetId()));
		for (List<LocatedEntrance> entrances : this.possibleEntrances.values())
		{
			entrances.removeIf(inactiveDebugEntrance);
		}
		this.validEntrances.removeIf(inactiveDebugEntrance.or(entrance -> entrance.getDefinition().isDebug() && !debugMode.isEnabled()));
	}

	public void reset()
	{
		this.possibleEntrances.clear();
		resetLocatedEntrance();
	}

	public void resetLocatedEntrance()
	{
		this.validEntrances.clear();
		updateNearbyBosses(Collections.emptySet());
	}

	public Map<Integer, Integer> getVarbitConstraintValues(Set<Integer> varbits)
	{
		return VarbitConstraints.currentValues(client, varbits);
	}

	public void clearPossibleEntranceId(int entranceId)
	{
		removeEntrancesIf(entrance -> entrance.getTarget().getId() == entranceId);
	}

	public void clearPossibleChangedEntranceId(int entranceId)
	{
		removeEntrancesIf(entrance -> entrance.getInitialTargetId() == entranceId && entrance.hasChangedTargetId());
	}

	private void removeEntrancesIf(Predicate<LocatedEntrance> filter)
	{
		for (int regionId : List.copyOf(this.possibleEntrances.keySet()))
		{
			removeFromRegion(regionId, filter);
		}
	}

	private void removeDespawnedEntrance(TileObject despawnedObject)
	{
		WorldPoint locatedWorldPoint = RealMap.location(despawnedObject.getWorldView(), despawnedObject.getWorldLocation(), despawnedObject.getLocalLocation());
		removeEntrance(locatedWorldPoint.getRegionID(), despawnedObject.getId());
		removeCopiesOf(despawnedObject);
	}

	/** Removes the copies {@link Spawn#addTo} recorded in other regions for the same object or NPC. */
	private void removeCopiesOf(Object despawned)
	{
		removeEntrancesIf(entrance -> entrance.getTarget().refersTo(despawned));
	}

	private void removeEntrance(int regionId, int id)
	{
		removeFromRegion(regionId, entrance -> entrance.getTarget().getId() == id);
	}

	private void removeFromRegion(int regionId, Predicate<LocatedEntrance> filter)
	{
		List<LocatedEntrance> entrances = possibleEntrances.get(regionId);
		if (entrances == null) return;
		entrances.removeIf(filter);
		if (entrances.isEmpty()) possibleEntrances.remove(regionId);
	}

	private void addPossibleEntrance(int regionId, LocatedEntrance entrance)
	{
		if (entrance.getDefinition() != null)
		{
			possibleEntrances.computeIfAbsent(regionId, k -> new ArrayList<>()).add(entrance);
		}
	}

	private boolean isEntranceObjectId(int id)
	{
		return targets.getGameObjectEntranceIds().contains(id) || isDebugEntranceObjectId(id);
	}

	private boolean isDebugEntranceNpcId(int id)
	{
		return debugMode.isDeveloperMode() && targets.getDebugNpcEntranceIds().contains(id);
	}

	private boolean isDebugEntranceObjectId(int id)
	{
		return debugMode.isDeveloperMode() && targets.getDebugGameObjectEntranceIds().contains(id);
	}

	private void updateNearbyBosses(Set<RegionDefinition> nearby)
	{
		if (nearbyBosses.equals(nearby)) return;
		nearbyBosses = Collections.unmodifiableSet(nearby);
		if (nearbyBossesListener != null) nearbyBossesListener.accept(nearbyBosses);
	}
}
