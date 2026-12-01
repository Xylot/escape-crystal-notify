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
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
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

/**
 * Tracks the boss and dungeon entrances around the player. Spawn and despawn events build the list of
 * possible entrances; {@link #computeEntranceObjectMetrics()} runs each game tick to pick the valid ones.
 */
@Singleton
public class EntranceMonitor
{
	// The entrance rules from the region table, gathered once by ID.
	private static final Set<Integer> RESPAWN_IDS = RegionDefinition.entranceIds(EntranceDefinition::getRespawnIds);
	private static final Set<Integer> DESPAWN_CLEAR_IDS = RegionDefinition.entranceIds(EntranceDefinition::getDespawnClearIds);
	private static final Set<Integer> RECHECK_IDS = RegionDefinition.entranceIds(EntranceDefinition::getRecheckIds);
	private static final Set<Integer> RECHECK_REGION_IDS = regionsOfEntrancesWhere(entrance -> !entrance.getRecheckIds().isEmpty());
	/** Entrances that despawn as a different object ID, by that ID. */
	private static final Map<Integer, EntranceDefinition> DESPAWN_ALIASES = entrancesBy(EntranceDefinition::getDespawnId);
	/** Entrances that end when an NPC spawns, by that NPC's ID. */
	private static final Map<Integer, EntranceDefinition> ENDING_NPCS = entrancesBy(EntranceDefinition::getEndingNpcId);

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
		add(spawn(new EntranceTarget(spawnedObject), spawnedObject.getWorldLocation(), spawnedObject.getLocalLocation()));
	}

	public void onGameObjectDespawned(GameObject despawnedObject)
	{
		EntranceDefinition alias = DESPAWN_ALIASES.get(despawnedObject.getId());
		if (isEntranceObjectId(despawnedObject.getId())) removeDespawnedEntrance(despawnedObject);
		else if (alias != null) removeEntrancesIf(entrance -> entrance.getDefinition() == alias);
	}

	public void onDecorativeObjectSpawned(DecorativeObject spawnedObject)
	{
		add(spawn(new EntranceTarget(spawnedObject), spawnedObject.getWorldLocation(), spawnedObject.getLocalLocation()));
	}

	public void onDecorativeObjectDespawned(DecorativeObject despawnedObject)
	{
		if (isEntranceObjectId(despawnedObject.getId())) removeDespawnedEntrance(despawnedObject);
	}

	public void onWallObjectSpawned(WallObject spawnedObject)
	{
		add(spawn(new EntranceTarget(spawnedObject), spawnedObject.getWorldLocation(), spawnedObject.getLocalLocation()));
	}

	public void onWallObjectDespawned(WallObject despawnedObject)
	{
		if (isEntranceObjectId(despawnedObject.getId())) removeDespawnedEntrance(despawnedObject);
	}

	public void onNpcSpawned(NPC spawnedNpc)
	{
		EntranceDefinition ended = ENDING_NPCS.get(spawnedNpc.getId());
		if (ended != null)
		{
			// Such as a fight starting. The NPC is not an entrance itself.
			removeEntrancesIf(entrance -> entrance.getDefinition() == ended);
			return;
		}
		add(spawn(new EntranceTarget(spawnedNpc), spawnedNpc.getWorldLocation(), spawnedNpc.getLocalLocation()));
	}

	public void onNpcDespawned(NPC despawnedNpc)
	{
		if (DESPAWN_CLEAR_IDS.contains(despawnedNpc.getId()))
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
		removeChangedEntrances();
	}

	/** Drops entrances whose NPC has changed into something that is no longer an entrance. */
	private void removeChangedEntrances()
	{
		removeEntrancesIf(entrance -> entrance.hasChangedTargetId()
			&& entrance.getDefinition().getGoneWhenChangedIds().contains(entrance.getInitialTargetId()));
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
		return new Spawn(target, id, point, definition);
	}

	/** A spawned entrance object or NPC, located on the real map. */
	private static final class Spawn
	{
		final EntranceTarget target;
		final int id;
		final WorldPoint point;
		final EntranceDefinition definition;

		Spawn(EntranceTarget target, int id, WorldPoint point, EntranceDefinition definition)
		{
			this.target = target;
			this.id = id;
			this.point = point;
			this.definition = definition;
		}
	}

	/**
	 * Records a spawned entrance in the region it spawned in, or, for one matched from any region, in each of
	 * its own regions so it is warned about from all of them. One that respawns in place replaces its old copy.
	 * An object or NPC already recorded in a region is not recorded again, such as an NPC that spawned during
	 * a region load and is then rechecked after it.
	 */
	private void add(Spawn spawn)
	{
		if (spawn == null) return;
		if (RESPAWN_IDS.contains(spawn.id)) clearPossibleEntranceId(spawn.id);
		if (spawn.definition == null) return;
		RegionDefinition owner = spawn.definition.isFromAnyRegion() ? RegionDefinition.owning(spawn.definition) : null;
		int[] regionIds = owner != null ? owner.getRegionIds() : new int[]{spawn.point.getRegionID()};
		for (int regionId : regionIds)
		{
			List<LocatedEntrance> entrances = possibleEntrances.computeIfAbsent(regionId, k -> new ArrayList<>());
			if (entrances.stream().anyMatch(entrance -> entrance.getTarget().sameAs(spawn.target))) continue;
			entrances.add(new LocatedEntrance(spawn.target, spawn.definition, spawn.point, spawn.id));
		}
	}

	public void onGameStateChanged(GameState state)
	{
		if (state != GameState.LOGIN_SCREEN && state != GameState.LOADING) return;

		this.possibleEntrances.clear();
		resetLocatedEntrance();

		if (RECHECK_REGION_IDS.contains(location.getCurrentRegionId()))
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
			if (npc != null && RECHECK_IDS.contains(npc.getId()))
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
		removeChangedEntrances();

		if (!isAtEntranceLocation() && !location.isInTzhaarEntranceRegion())
		{
			resetLocatedEntrance();
			return;
		}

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

	/** True when the entrance counts for this account and where the player is now: right debug mode, chunk, side, floor and varbits. */
	private boolean isValid(LocatedEntrance entrance, WorldPoint playerPoint)
	{
		return !(entrance.getDefinition().isDebug() && !debugMode.isEnabled())
			&& targets.countsForAccount(entrance.getDefinition())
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

	/** Removes the copies {@link #add} recorded in other regions for the same object or NPC. */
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

	private static Set<Integer> regionsOfEntrancesWhere(Predicate<EntranceDefinition> rule)
	{
		Set<Integer> regionIds = new HashSet<>();
		for (RegionDefinition region : RegionDefinition.values())
		{
			if (region.getRegionEntrance() != null && rule.test(region.getRegionEntrance()))
			{
				for (int regionId : region.getEntranceSearchRegionIds()) regionIds.add(regionId);
			}
		}
		return Set.copyOf(regionIds);
	}

	private static Map<Integer, EntranceDefinition> entrancesBy(ToIntFunction<EntranceDefinition> id)
	{
		Map<Integer, EntranceDefinition> entrances = new HashMap<>();
		for (RegionDefinition region : RegionDefinition.values())
		{
			EntranceDefinition entrance = region.getRegionEntrance();
			if (entrance != null && id.applyAsInt(entrance) != -1) entrances.put(id.applyAsInt(entrance), entrance);
		}
		return Map.copyOf(entrances);
	}

	private void updateNearbyBosses(Set<RegionDefinition> nearby)
	{
		if (nearbyBosses.equals(nearby)) return;
		nearbyBosses = Collections.unmodifiableSet(nearby);
		if (nearbyBossesListener != null) nearbyBossesListener.accept(nearbyBosses);
	}
}
