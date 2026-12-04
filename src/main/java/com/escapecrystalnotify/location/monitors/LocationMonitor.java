package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.location.areas.AreaIndex;
import com.escapecrystalnotify.location.monitors.SelectedRegions;
import com.escapecrystalnotify.util.Chunks;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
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
	private AccountMonitor account;
	@Inject
	private SelectedRegions selectedRegions;

	/** The local player as of the last update, kept while there is none, such as while logging in. */
	@Getter
	private Player currentPlayer;
	@Getter
	private LocationState state = LocationState.INITIAL;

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

	/**
	 * Forgets the player and their location, as the plugin starts, so nothing is drawn from where the player was
	 * when it was switched off. The first tick works them out again.
	 */
	public void reset()
	{
		this.currentPlayer = null;
		this.state = LocationState.INITIAL;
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
		int planeId = point.getPlane();
		int chunkId = Chunks.id(point);
		boolean chunkAndPlaneRulesMet = this.meetsChunkAndPlaneRules(regionId, planeId, chunkId);
		boolean inSafeRegion = this.isRegionSafe(regionId, instancePlane);
		return LocationState.builder()
			.worldPoint(point)
			.regionId(regionId)
			.planeId(planeId)
			.instancePlaneId(instancePlane)
			.chunkId(chunkId)
			.z(z)
			.chunkAndPlaneRulesMet(chunkAndPlaneRulesMet)
			.inSafeRegion(inSafeRegion)
			.inWarningRegion(this.isWarningRegion(regionId, inSafeRegion, chunkAndPlaneRulesMet))
			.inAlwaysTrackedEntranceRegion(AreaIndex.ALWAYS_TRACKED_ENTRANCE_REGION_IDS.contains(regionId))
			.inTeleportDisabledRegion(this.isRegionTeleportDisabled(regionId))
			.build();
	}

	private boolean isWarningRegion(int regionId, boolean inSafeRegion, boolean chunkAndPlaneRulesMet)
	{
		if (inSafeRegion) return false;

		if (config.displayEverywhere()) return true;

		if (!selectedRegions.isSelected(regionId)) return false;
		if (selectedRegions.getInstancedOnlyRegionIds().contains(regionId) && !client.isInInstancedRegion()) return false;

		return chunkAndPlaneRulesMet;
	}

	private boolean meetsChunkAndPlaneRules(int regionId, int planeId, int chunkId)
	{
		if (AreaIndex.EXCLUDED_CHUNK_IDS.contains(chunkId)) return false;

		List<Integer> chunks = selectedRegions.getChunkRequirements().get(regionId);
		if (chunks != null && !chunks.contains(chunkId)) return false;

		return planeId == AreaIndex.PLANE_REQUIREMENTS.getOrDefault(regionId, planeId);
	}

	/**
	 * True where entrances are warned about: in a warning region, or in a region of the settings where only the
	 * entrance warns, outside the safe regions and within its chunk and floor rules.
	 */
	public boolean isAtEntranceLocation()
	{
		return state.isInWarningRegion() || (!state.isInSafeRegion()
			&& selectedRegions.getEntranceOnlyRegionIds().contains(state.getRegionId()) && state.isChunkAndPlaneRulesMet());
	}

	/** True where the crystal cannot teleport: an area marked teleportDisabled() and still considered covers it. */
	public boolean isRegionTeleportDisabled(int regionId)
	{
		return AreaIndex.isTeleportDisabled(regionId, account.getCompletedQuests());
	}

	/** True where the region is safe on this floor of the scene, the instance's floor inside an instance. */
	public boolean isRegionSafe(int regionId, int instancePlane)
	{
		boolean atExcludedSafeForRegularHardcoreRegion = this.config.excludeSafeForRegularHardcoreRegions()
			&& AreaIndex.isSafeForRegularHardcore(regionId, instancePlane)
			&& !account.getAccountType().isAtRiskInGroupHardcoreRegions();
		boolean atManuallyExcludedConfigRegion = selectedRegions.getManuallyExcludedRegionIds().contains(regionId);
		return atExcludedSafeForRegularHardcoreRegion || atManuallyExcludedConfigRegion;
	}
}
