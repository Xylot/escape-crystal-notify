package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.location.areas.AreaResult;
import com.escapecrystalnotify.location.areas.Place;
import com.escapecrystalnotify.location.areas.PlaceMatch;
import com.escapecrystalnotify.util.Chunks;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;

/**
 * Owns where the player is and which region rules apply there. {@link #update()} runs once per game tick and
 * publishes a new {@link LocationState}.
 */
@Singleton
public class LocationMonitor
{
	@Inject
	private Client client;
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private SelectedRegions selectedRegions;

	/** The local player as of the last update, kept while there is none, such as while logging in. */
	@Getter
	private Player currentPlayer;
	@Getter
	private LocationState state = LocationState.INITIAL;
	@Getter
	private volatile boolean inGame = true;

	/**
	 * Updates the player's location and region rules. Returns false, changing nothing, when there is no
	 * local player, such as while logging in; the rest of that tick's updates are then skipped.
	 */
	public boolean update()
	{
		Player player = client.getLocalPlayer();
		if (player == null) return false;

		// The player's own floor is the current floor, so RuneLite's conversion is right here.
		WorldPoint point = WorldPoint.fromLocalInstance(client, player.getLocalLocation());
		int instancePlane = player.getWorldLocation().getPlane();
		int z = Perspective.getTileHeight(client, player.getLocalLocation(), instancePlane);
		this.currentPlayer = player;
		this.state = this.stateAt(point, instancePlane, z);
		return true;
	}

	public void onGameStateChanged(GameState state)
	{
		this.inGame = isInGame(state);
		if (state == GameState.LOGIN_SCREEN) reset();
	}

	/**
	 * Forgets the player and their location, as the plugin starts, so nothing is drawn from where the player was
	 * when it was switched off. The first tick works them out again.
	 */
	public void reset()
	{
		this.currentPlayer = null;
		this.state = LocationState.INITIAL;
		this.inGame = client == null || isInGame(client.getGameState());
	}

	private static boolean isInGame(GameState state)
	{
		return state == null || state == GameState.LOGGED_IN || state == GameState.LOADING;
	}

	/** Works out the location and region rules for a player standing on this real-map tile, outside an instance. */
	public LocationState stateAt(WorldPoint point, int z)
	{
		return this.stateAt(point, point.getPlane(), z);
	}

	/**
	 * Works out the location and region rules for a player standing on this real-map tile at this height, on this
	 * floor of the scene: the floor of an instance, which can differ from the tile's.
	 */
	public LocationState stateAt(WorldPoint point, int instancePlane, int z)
	{
		int regionId = point.getRegionID();
		int chunkId = Chunks.id(point);
		Place place = new Place(regionId, chunkId, point.getPlane(), instancePlane, client.isInInstancedRegion());
		PlaceMatch match = selectedRegions.match(place);
		AreaResult result = this.resultAt(regionId, match.getResult());
		AreaResult entrances = match.getEntranceResult();
		boolean entranceRegion = !selectedRegions.getExcludedRegionIds().contains(regionId)
			&& (entrances == AreaResult.DANGEROUS || entrances == AreaResult.ENTRANCE);
		return LocationState.builder()
			.worldPoint(point)
			.regionId(regionId)
			.planeId(point.getPlane())
			.instancePlaneId(instancePlane)
			.instanced(place.isInstanced())
			.chunkId(chunkId)
			.z(z)
			.match(match)
			.inWarningRegion(result == AreaResult.DANGEROUS)
			.inSafeRegion(result == AreaResult.SAFE)
			.inEntranceRegion(entranceRegion)
			.inTeleportDisabledRegion(match.isTeleportDisabled())
			.build();
	}

	/**
	 * The table's result with the player's own settings applied: an excluded region is safe and an included one
	 * dangerous, whatever the table says, and Display Everywhere warns wherever the table makes nothing safe.
	 */
	private AreaResult resultAt(int regionId, AreaResult table)
	{
		if (selectedRegions.getExcludedRegionIds().contains(regionId)) return AreaResult.SAFE;
		if (selectedRegions.getIncludedRegionIds().contains(regionId)) return AreaResult.DANGEROUS;
		if (table == AreaResult.DANGEROUS || table == AreaResult.SAFE) return table;
		return config.displayEverywhere() ? AreaResult.DANGEROUS : table;
	}

	/** True where entrances are warned about: in a warning region or an entrance region. */
	public boolean isAtEntranceLocation()
	{
		return state.isInWarningRegion() || state.isInEntranceRegion();
	}
}
