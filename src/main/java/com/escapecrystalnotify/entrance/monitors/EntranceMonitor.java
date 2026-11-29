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
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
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
	private static final int YAMA_REGION_ID = 6045;
	private static final int LEVIATHAN_BOAT_REGION_ID = 8292;
	private static final Set<Integer> HYDRA_ENTRANCE_IDS = Set.of(34553, 34554);
	private static final Set<Integer> ENTRANCE_CLEAR_REQUIRED_IDS = Set.of(ObjectID.INFERNO_ENTRANCE, ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE);
	private static final Set<Integer> NPC_ENTRANCE_FORCE_CLEAR_IDS = Set.of(NpcID.NIGHTMARE_ENTRY_READY, NpcID.NIGHTMARE_ENTRY_OPEN,
		NpcID.NIGHTMARE_ENTRY_CLOSED_01, NpcID.NIGHTMARE_ENTRY_CLOSED_02, NpcID.NIGHTMARE_ENTRY_CLOSED_03, NpcID.VOICE_OF_YAMA_3OP);
	private static final Set<Integer> NPC_ENTRANCE_AUTO_RECHECK_ON_LOAD_REGION_IDS = Set.of(6045, 15256);
	private static final Set<Integer> NPC_ENTRANCE_AUTO_RECHECK_ON_LOAD_NPC_IDS = Set.of(NpcID.NIGHTMARE_ENTRY_READY, NpcID.NIGHTMARE_ENTRY_OPEN,
		NpcID.NIGHTMARE_ENTRY_CLOSED_01, NpcID.NIGHTMARE_ENTRY_CLOSED_02, NpcID.NIGHTMARE_ENTRY_CLOSED_03, NpcID.YAMA_THRONE_OCCUPIED);
	private static final Set<Integer> INFERNO_ENTRANCE_REGION_IDS = RegionDefinition.BOSS_INFERNO_ENTRANCE.getRegionIdSet();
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
		int spawnedObjectId = spawnedObject.getId();
		boolean debugEntrance = !targets.getGameObjectEntranceIds().contains(spawnedObjectId) && isDebugEntranceObjectId(spawnedObjectId);
		if (!targets.getGameObjectEntranceIds().contains(spawnedObjectId) && !debugEntrance) return;

		WorldPoint locatedWorldPoint = resolvePossiblyInstancedWorldPoint(spawnedObject.getWorldLocation(), spawnedObject.getLocalLocation());
		EntranceDefinition definition = RegionDefinition.findEntrance(
			spawnedObjectId, locatedWorldPoint, EntranceTargetType.GAME_OBJECT);

		if (ENTRANCE_CLEAR_REQUIRED_IDS.contains(spawnedObjectId))
		{
			clearPossibleEntranceId(spawnedObjectId);
		}

		addPossibleEntrance(locatedWorldPoint.getRegionID(), new LocatedEntrance(
			new EntranceTarget(spawnedObject),
			debugEntrance ? new EntranceDefinition(spawnedObjectId, true) : definition,
			locatedWorldPoint,
			spawnedObjectId));
	}

	public void onGameObjectDespawned(GameObject despawnedObject)
	{
		if (isEntranceObjectId(despawnedObject.getId()))
		{
			if (ENTRANCE_CLEAR_REQUIRED_IDS.contains(despawnedObject.getId()))
			{
				clearPossibleEntranceId(despawnedObject.getId());
			}

			removeDespawnedEntrance(despawnedObject, despawnedObject.getId());
		}
		// The Leviathan boat despawns with a different ID from the one that spawned.
		else if (despawnedObject.getId() == ObjectID.DT2_SCAR_BOAT_ISLAND)
		{
			possibleEntrances.remove(LEVIATHAN_BOAT_REGION_ID);
		}
	}

	public void onNpcSpawned(NPC spawnedNpc)
	{
		int spawnedNpcId = spawnedNpc.getId();
		boolean debugEntrance = !targets.getNpcEntranceIds().contains(spawnedNpcId) && isDebugEntranceNpcId(spawnedNpcId);
		if (!targets.getNpcEntranceIds().contains(spawnedNpcId) && !debugEntrance) return;

		WorldPoint locatedWorldPoint = resolvePossiblyInstancedWorldPoint(spawnedNpc.getWorldLocation(), spawnedNpc.getLocalLocation());
		EntranceDefinition definition = RegionDefinition.findEntrance(
			spawnedNpcId, locatedWorldPoint, EntranceTargetType.NPC);

		if (!debugEntrance && INFERNO_ENTRANCE_REGION_IDS.contains(locatedWorldPoint.getRegionID()))
		{
			for (int regionId : INFERNO_ENTRANCE_REGION_IDS)
			{
				addPossibleEntrance(regionId, new LocatedEntrance(
					new EntranceTarget(spawnedNpc), definition, locatedWorldPoint, spawnedNpcId));
			}
		}
		else if (!debugEntrance && spawnedNpcId == NpcID.WHISPERER_SPAWN)
		{
			for (int regionId : WHISPERER_ENTRANCE_REGION_IDS)
			{
				addPossibleEntrance(regionId, new LocatedEntrance(
					new EntranceTarget(spawnedNpc),
					RegionDefinition.BOSS_THE_WHISPERER.getRegionEntrance(), locatedWorldPoint, spawnedNpcId));
			}
		}
		else if (!debugEntrance && spawnedNpcId == NpcID.DT2_PURSUER_HIDEOUT_COMBAT)
		{
			this.clearPossibleEntranceId(ObjectID.DT2_HIDEOUT_ALTAR_OP);
		}
		else
		{
			addPossibleEntrance(locatedWorldPoint.getRegionID(), new LocatedEntrance(
				new EntranceTarget(spawnedNpc),
				debugEntrance ? new EntranceDefinition(spawnedNpcId, true) : definition,
				locatedWorldPoint,
				spawnedNpcId));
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
			WorldPoint locatedWorldPoint = resolvePossiblyInstancedWorldPoint(despawnedNpc.getWorldLocation(), despawnedNpc.getLocalLocation());
			removeEntrance(locatedWorldPoint.getRegionID(), despawnedNpc.getId());
		}
	}

	public void onNpcChanged(NPC changedNpc)
	{
		if (changedNpc.getId() == NpcID.WHISPERER || changedNpc.getId() == NpcID.WHISPERER_QUEST)
		{
			this.clearPossibleChangedEntranceId(NpcID.WHISPERER_SPAWN);
		}
	}

	public void onDecorativeObjectSpawned(DecorativeObject spawnedObject)
	{
		int id = spawnedObject.getId();
		boolean debugEntrance = !targets.getGameObjectEntranceIds().contains(id) && isDebugEntranceObjectId(id);
		if (!targets.getGameObjectEntranceIds().contains(id) && !debugEntrance) return;

		WorldPoint locatedWorldPoint = resolvePossiblyInstancedWorldPoint(spawnedObject.getWorldLocation(), spawnedObject.getLocalLocation());
		EntranceDefinition definition = RegionDefinition.findEntrance(
			id, locatedWorldPoint, EntranceTargetType.GAME_OBJECT);

		addPossibleEntrance(locatedWorldPoint.getRegionID(), new LocatedEntrance(
			new EntranceTarget(spawnedObject),
			debugEntrance ? new EntranceDefinition(id, true) : definition,
			locatedWorldPoint,
			id));
	}

	public void onDecorativeObjectDespawned(DecorativeObject despawnedObject)
	{
		if (isEntranceObjectId(despawnedObject.getId()))
		{
			removeDespawnedEntrance(despawnedObject, despawnedObject.getId());
		}
	}

	public void onWallObjectSpawned(WallObject spawnedObject)
	{
		int id = spawnedObject.getId();
		boolean debugEntrance = !targets.getGameObjectEntranceIds().contains(id) && isDebugEntranceObjectId(id);
		if (!targets.getGameObjectEntranceIds().contains(id) && !debugEntrance) return;

		WorldPoint locatedWorldPoint = resolvePossiblyInstancedWorldPoint(spawnedObject.getWorldLocation(), spawnedObject.getLocalLocation());
		EntranceDefinition definition = RegionDefinition.findEntrance(
			id, locatedWorldPoint, EntranceTargetType.GAME_OBJECT);

		if (!debugEntrance && HYDRA_ENTRANCE_IDS.contains(id))
		{
			for (int regionId : HYDRA_ENTRANCE_REGION_IDS)
			{
				addPossibleEntrance(regionId, new LocatedEntrance(
					new EntranceTarget(spawnedObject),
					RegionDefinition.BOSS_HYDRA.getRegionEntrance(), locatedWorldPoint, id));
			}
		}
		else
		{
			addPossibleEntrance(locatedWorldPoint.getRegionID(), new LocatedEntrance(
				new EntranceTarget(spawnedObject),
				debugEntrance ? new EntranceDefinition(id, true) : definition,
				locatedWorldPoint,
				id));
		}
	}

	public void onWallObjectDespawned(WallObject despawnedObject)
	{
		if (isEntranceObjectId(despawnedObject.getId()))
		{
			removeDespawnedEntrance(despawnedObject, despawnedObject.getId());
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
		Map<Integer, Integer> closestDistances = new HashMap<>();
		Map<Integer, Integer> closestIndices = new HashMap<>();
		Set<RegionDefinition> nearby = EnumSet.noneOf(RegionDefinition.class);
		for (List<LocatedEntrance> entrances : this.possibleEntrances.values())
		{
			for (LocatedEntrance entrance : entrances)
			{
				if ((entrance.getDefinition().isDebug() && !debugMode.isEnabled())
					|| !entrance.isEntranceInValidChunk()
					|| entrance.hasMoved()
					|| entrance.isPlayerPastEntrance(currentWorldPoint)
					|| !entrance.matchesPlayerPlane(location.getCurrentPlaneId()))
				{
					continue;
				}

				if (!matchesVarbitConstraints(entrance.getDefinition().getVarbitConstraints())) continue;

				if (entrance.getDefinition().isClosest())
				{
					EntranceTarget target = entrance.getTarget();
					int id = target.getId();

					WorldPoint targetLocation = null;
					WorldView targetWorldView = null;

					if (target.gameObject != null)
					{
						targetLocation = target.gameObject.getWorldLocation();
						targetWorldView = target.gameObject.getWorldView();
						if (targetWorldView != null && targetWorldView.isInstance())
						{
							targetLocation = resolvePossiblyInstancedWorldPoint(targetLocation, target.gameObject.getLocalLocation());
						}
					}
					else if (target.npc != null)
					{
						targetLocation = target.npc.getWorldLocation();
						targetWorldView = target.npc.getWorldView();
					}
					else if (target.decorativeObject != null)
					{
						targetLocation = target.decorativeObject.getWorldLocation();
						targetWorldView = target.decorativeObject.getWorldView();
					}
					else if (target.wallObject != null)
					{
						targetLocation = target.wallObject.getWorldLocation();
						targetWorldView = target.wallObject.getWorldView();
					}

					WorldView playerWorldView = currentPlayer != null ? currentPlayer.getWorldView() : null;
					if (playerWorldView != null && targetWorldView != playerWorldView) continue;
					if (targetLocation == null || currentWorldPoint == null) continue;

					int targetZ = target.getZ();
					if (targetZ != -1 && targetZ != location.getCurrentZ()) continue;
					if (targetZ == -1 && targetLocation.getPlane() != location.getCurrentPlaneId()) continue;

					int distance = currentWorldPoint.distanceTo(targetLocation);
					if (distance >= closestDistances.getOrDefault(id, Integer.MAX_VALUE)) continue;

					closestDistances.put(id, distance);
					Integer index = closestIndices.get(id);

					if (index != null)
					{
						this.validEntrances.set(index, entrance);
						continue;
					}
					closestIndices.put(id, this.validEntrances.size());
				}

				this.validEntrances.add(entrance);
			}
		}
		for (LocatedEntrance entrance : this.validEntrances)
		{
			RegionDefinition encounter = Encounters.forEntrance(entrance.getDefinition());
			if (encounter != null) nearby.add(encounter);
		}
		updateNearbyBosses(nearby);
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

	public boolean matchesVarbitConstraints(Map<Integer, IntPredicate> constraints)
	{
		return VarbitConstraints.matches(client, constraints);
	}

	public Map<Integer, Integer> getVarbitConstraintValues(Set<Integer> varbits)
	{
		return VarbitConstraints.currentValues(client, varbits);
	}

	public WorldPoint resolvePossiblyInstancedWorldPoint(WorldPoint worldPoint, LocalPoint localPoint)
	{
		if (client.isInInstancedRegion())
		{
			return WorldPoint.fromLocalInstance(client, localPoint);
		}
		return worldPoint;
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
			List<LocatedEntrance> entrances = this.possibleEntrances.get(regionId);

			if (entrances != null)
			{
				entrances.removeIf(filter);

				if (entrances.isEmpty())
				{
					this.possibleEntrances.remove(regionId);
				}
			}
		}
	}

	private void removeDespawnedEntrance(TileObject despawnedObject, int id)
	{
		WorldPoint locatedWorldPoint = resolvePossiblyInstancedWorldPoint(despawnedObject.getWorldLocation(), despawnedObject.getLocalLocation());
		removeEntrance(locatedWorldPoint.getRegionID(), id);
	}

	private void removeEntrance(int regionId, int id)
	{
		List<LocatedEntrance> entrances = possibleEntrances.get(regionId);

		if (entrances != null)
		{
			entrances.removeIf(entrance -> entrance.getTarget().getId() == id);

			if (entrances.isEmpty())
			{
				possibleEntrances.remove(regionId);
			}
		}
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
