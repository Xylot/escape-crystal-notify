package com.escapecrystalnotify.location.entrances.monitors;

import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.monitors.GameReads;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.entrances.EntranceKind;
import com.escapecrystalnotify.location.entrances.EntranceTarget;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.util.RealMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

/**
 * Tracks the boss and dungeon entrances around the player. Spawn and despawn events build the list of
 * possible entrances; {@link #update()} runs each game tick to pick the valid ones.
 */
@Singleton
public class EntranceMonitor
{
	@Inject
	private AreaTable table;
	@Inject
	private Client client;
	@Inject
	private DebugMode debugMode;
	@Inject
	private AccountMonitor account;
	@Inject
	private LocationMonitor location;
	@Inject
	private GameReads reads;

	/** Every entrance object or NPC spawned in the scene, each recorded once. */
	@Getter
	private final List<LocatedEntrance> possibleEntrances = new ArrayList<>();
	@Getter
	private List<LocatedEntrance> validEntrances = new ArrayList<>();
	@Getter
	private Set<AreaDefinition> nearbyBosses = Collections.emptySet();
	private boolean recheckLocalNpcs = false;
	/** Told about each change to {@link #getNearbyBosses()}, on the client thread. */
	@Setter
	private Consumer<Set<AreaDefinition>> nearbyBossesListener;

	/** A game, wall or decorative object spawned. */
	public void onObjectSpawned(TileObject spawnedObject)
	{
		Match match = match(spawnedObject.getId(), false);
		if (match == Match.NONE) return;
		recordSpawn(new EntranceTarget(spawnedObject), spawnedObject.getWorldLocation(), spawnedObject.getLocalLocation(), match, true);
	}

	/**
	 * A game, wall or decorative object despawned. One that despawns under another ID than it spawned with,
	 * such as the Leviathan boat, ends its whole entrance.
	 */
	public void onObjectDespawned(TileObject despawnedObject)
	{
		// A scene load despawns thousands of objects, usually with no entrance around to remove.
		if (possibleEntrances.isEmpty()) return;
		int id = despawnedObject.getId();
		if (match(id, false) == Match.NONE)
		{
			EntranceDefinition alias = table.getEntrances().getDespawnAliases().get(id);
			if (alias != null) remove(entrance -> entrance.getDefinition() == alias);
			return;
		}
		removeDespawned(despawnedObject, id, despawnedObject.getWorldView(),
			despawnedObject.getWorldLocation(), despawnedObject.getLocalLocation());
	}

	public void onNpcSpawned(NPC spawnedNpc)
	{
		onNpcSpawned(spawnedNpc, true);
	}

	/** Records an NPC rechecked right before {@link #update()} without refreshing valid entrances redundantly. */
	public void onRecheckedNpcSpawned(NPC spawnedNpc)
	{
		onNpcSpawned(spawnedNpc, false);
	}

	private void onNpcSpawned(NPC spawnedNpc, boolean refreshIfLoggedIn)
	{
		int id = spawnedNpc.getId();
		EntranceDefinition ended = table.getEntrances().getEndingNpcs().get(id);
		if (ended != null)
		{
			// Such as a fight starting. The NPC is not an entrance itself.
			remove(entrance -> entrance.getDefinition() == ended);
			return;
		}
		Match match = match(id, true);
		if (match == Match.NONE) return;
		recordSpawn(new EntranceTarget(spawnedNpc), spawnedNpc.getWorldLocation(), spawnedNpc.getLocalLocation(), match, refreshIfLoggedIn);
	}

	public void onNpcDespawned(NPC despawnedNpc)
	{
		if (possibleEntrances.isEmpty()) return;
		removeDespawned(despawnedNpc, despawnedNpc.getId(), despawnedNpc.getWorldView(),
			despawnedNpc.getWorldLocation(), despawnedNpc.getLocalLocation());
	}

	/**
	 * Removes the entrance of the object or NPC that despawned, and only that one: other objects that share its
	 * ID stay. The table widens this for some IDs. A despawn of an ID cleared on despawn, such as Nightmare's entry
	 * NPCs, removes every copy of it. One of an ID that respawns in place removes every copy of it in its region,
	 * since the game may send the despawn after the respawn.
	 */
	private void removeDespawned(Object despawned, int id, WorldView worldView, WorldPoint worldPoint, LocalPoint localPoint)
	{
		if (table.getEntrances().getDespawnClearIds().contains(id))
		{
			clearPossibleEntranceId(id);
			return;
		}
		if (table.getEntrances().getRespawnIds().contains(id))
		{
			WorldPoint located = RealMap.location(worldView, worldPoint, localPoint);
			if (located != null) removeCopiesInRegion(id, located);
		}
		remove(entrance -> entrance.getTarget().refersTo(despawned));
	}

	/** Removes every copy of this ID recorded in the same region as this point. */
	private void removeCopiesInRegion(int id, WorldPoint point)
	{
		int regionId = point.getRegionID();
		remove(entrance -> entrance.getTarget().getId() == id && entrance.getInitialWorldPoint().getRegionID() == regionId);
	}

	/**
	 * Removes entrances from the possible list and from the valid list too, so the overlay and menu, which read the
	 * valid list every frame, stop showing one as soon as it goes rather than at the next tick.
	 */
	private void remove(Predicate<LocatedEntrance> gone)
	{
		possibleEntrances.removeIf(gone);
		validEntrances.removeIf(gone);
	}

	public void onNpcChanged(NPC changedNpc)
	{
		if (possibleEntrances.isEmpty()) return;
		removeChangedEntrances();
	}

	/** Drops entrances whose NPC has changed into something that is no longer an entrance. */
	private void removeChangedEntrances()
	{
		remove(entrance -> entrance.hasChangedTargetId()
			&& entrance.getDefinition().getGoneWhenChangedIds().contains(entrance.getInitialTargetId()));
	}

	/** How an object or NPC ID counts as an entrance: listed in the area table, added as a debug entrance, or not. */
	private enum Match
	{
		LISTED, DEBUG, NONE
	}

	/** A listed ID wins over a debug one, so a debug setting cannot replace a listed entrance's rules. */
	private Match match(int id, boolean npc)
	{
		if ((npc ? table.getEntrances().getNpcEntranceIds() : table.getEntrances().getObjectEntranceIds()).contains(id)) return Match.LISTED;
		return debugMode.isDebugEntrance(id, npc) ? Match.DEBUG : Match.NONE;
	}

	/**
	 * Locates and records a spawned entrance. One that respawns in place replaces its old copies in the same region;
	 * a copy of its ID that is no entrance, or is in another region, leaves them alone. An object or NPC already
	 * recorded is not recorded again, such as an NPC that spawned during a region load and is then rechecked after it.
	 */
	private void recordSpawn(EntranceTarget target, WorldPoint worldPoint, LocalPoint localPoint, Match match, boolean refreshIfLoggedIn)
	{
		int id = target.getId();
		boolean npc = target.getNpc() != null;
		WorldPoint point = RealMap.location(target.getWorldView(), worldPoint, localPoint);
		EntranceDefinition definition = match == Match.DEBUG ? EntranceDefinition.debug(id)
			: table.getEntrances().findEntrance(id, point, npc ? EntranceKind.NPC : EntranceKind.OBJECT);
		if (definition == null) return;
		if (table.getEntrances().getRespawnIds().contains(id) && point != null) removeCopiesInRegion(id, point);
		if (possibleEntrances.stream().anyMatch(entrance -> entrance.getTarget().sameAs(target))) return;
		possibleEntrances.add(new LocatedEntrance(target, definition, point, id));
		// An entrance that swaps objects, such as the Abyssal Nexus eyes, leaves the valid list when the old object
		// despawns. Pick the new one up now, or the overlay and menu lose it until the next tick. A loading scene
		// waits for the tick, since the player's location is not known yet.
		if (refreshIfLoggedIn && client.getGameState() == GameState.LOGGED_IN) refreshValidEntrances();
	}

	/**
	 * A load or the login screen clears every entrance. Objects are sent again while the scene loads, but NPCs
	 * still in view send nothing, so the NPCs are checked again on the next tick.
	 */
	public void onGameStateChanged(GameState state)
	{
		if (state != GameState.LOGIN_SCREEN && state != GameState.LOADING) return;

		this.possibleEntrances.clear();
		resetLocatedEntrance();
		this.recheckLocalNpcs = true;
	}

	/**
	 * NPCs still standing after a load send no spawn event, wherever the player was before it. Returns them once
	 * after a load so they can be handled as new spawns: entrance NPCs, debug entrance NPCs, and NPCs whose spawn
	 * ends an entrance, such as a fight that is already under way when the scene reloads.
	 */
	public List<NPC> takeNpcsToRecheck()
	{
		if (!this.recheckLocalNpcs) return Collections.emptyList();

		this.recheckLocalNpcs = false;

		List<NPC> npcs = new ArrayList<>();
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			if (npc == null) continue;
			int id = npc.getId();
			if (match(id, true) != Match.NONE || table.getEntrances().getEndingNpcs().containsKey(id))
			{
				npcs.add(npc);
			}
		}
		return npcs;
	}

	public void update()
	{
		removeChangedEntrances();
		refreshValidEntrances();
	}

	/** Rebuilds the valid list from the possible list for where the player is now. */
	private void refreshValidEntrances()
	{
		if (!location.isAtEntranceLocation())
		{
			resetLocatedEntrance();
			return;
		}

		WorldPoint currentWorldPoint = location.getState().getWorldPoint();
		Player currentPlayer = location.getCurrentPlayer();

		this.validEntrances.clear();
		ClosestChoice closest = new ClosestChoice(currentWorldPoint, currentPlayer != null ? currentPlayer.getWorldView() : null);
		for (LocatedEntrance entrance : this.possibleEntrances)
		{
			WorldPoint targetLocation = entrance.getTarget().getWorldLocation();
			if (!isValid(entrance, targetLocation, currentWorldPoint)) continue;
			if (entrance.getDefinition().isClosest()) closest.offer(entrance, targetLocation);
			else this.validEntrances.add(entrance);
		}

		if (this.validEntrances.isEmpty())
		{
			updateNearbyBosses(Collections.emptySet());
			return;
		}
		Set<AreaDefinition> found = new HashSet<>();
		for (LocatedEntrance entrance : this.validEntrances)
		{
			AreaDefinition encounter = table.getEntrances().encounterOf(entrance.getDefinition());
			if (encounter != null) found.add(encounter);
		}
		if (found.size() <= 1)
		{
			updateNearbyBosses(found.isEmpty() ? Collections.emptySet() : found);
			return;
		}
		// In table order, as the debug report lists them.
		Set<AreaDefinition> nearby = new LinkedHashSet<>();
		for (AreaDefinition area : table.getDefinitions())
		{
			if (found.contains(area)) nearby.add(area);
		}
		updateNearbyBosses(nearby);
	}

	/** True when the entrance counts for this account and where the player is now: right debug mode, chunk, side and conditions. */
	private boolean isValid(LocatedEntrance entrance, WorldPoint targetLocation, WorldPoint playerPoint)
	{
		return !(entrance.getDefinition().isDebug() && !debugMode.isEnabled())
			&& countsForAccount(entrance.getDefinition())
			&& entrance.isEntranceInValidChunk(targetLocation)
			&& !entrance.hasMoved(targetLocation)
			&& !entrance.isPlayerPastEntrance(targetLocation, playerPoint)
			&& entrance.getDefinition().getConditions().holdAt(location.getState().getPlace(), reads);
	}

	/**
	 * True when the encounter this entrance belongs to is dangerous for the current account type, such as
	 * the Fight Caves only for group hardcore and Hardcore Main. Entrances with no owner, such as debug
	 * entrances, always count.
	 */
	public boolean countsForAccount(EntranceDefinition entrance)
	{
		AreaDefinition owner = table.getEntrances().owner(entrance);
		return owner == null || owner.getDeathType().countsFor(account.getAccountType());
	}

	/**
	 * For entrances marked closest, keeps only the nearest copy of each ID on the player's floor and world
	 * view. A nearer copy takes the place of the first one in the list; on a tie the first copy stays.
	 */
	@RequiredArgsConstructor
	private final class ClosestChoice
	{
		private final WorldPoint playerPoint;
		private final WorldView playerView;
		private final Map<Integer, Integer> distances = new HashMap<>();
		private final Map<Integer, Integer> indices = new HashMap<>();

		void offer(LocatedEntrance entrance, WorldPoint targetLocation)
		{
			EntranceTarget target = entrance.getTarget();
			int id = target.getId();
			if (playerView != null && target.getWorldView() != playerView) return;
			if (targetLocation == null || playerPoint == null) return;

			int targetZ = target.getZ();
			if (targetZ != -1 && targetZ != location.getState().getZ()) return;
			if (targetZ == -1 && targetLocation.getPlane() != location.getState().getPlaneId()) return;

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
			entrance.getDefinition().isDebug()
				&& !debugMode.isDebugEntrance(entrance.getInitialTargetId(), entrance.getTarget().getNpc() != null);
		this.possibleEntrances.removeIf(inactiveDebugEntrance);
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

	public void clearPossibleEntranceId(int entranceId)
	{
		remove(entrance -> entrance.getTarget().getId() == entranceId);
	}

	private void updateNearbyBosses(Set<AreaDefinition> nearby)
	{
		if (nearbyBosses.equals(nearby)) return;
		nearbyBosses = Collections.unmodifiableSet(nearby);
		if (nearbyBossesListener != null) nearbyBossesListener.accept(nearbyBosses);
	}
}
