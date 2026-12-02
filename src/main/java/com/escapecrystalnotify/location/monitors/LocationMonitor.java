package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.util.Chunks;
import com.escapecrystalnotify.location.regions.RegionTargets;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.RegionIndex;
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
	private RegionTargets targets;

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
		int z = Perspective.getTileHeight(client, player.getLocalLocation(), player.getWorldLocation().getPlane());
		this.currentPlayer = player;
		this.state = this.stateAt(point, z);
		return true;
	}

	/** Works out the location and region rules for a player standing on this real-map tile at this height. */
	public LocationState stateAt(WorldPoint point, int z)
	{
		int regionId = point.getRegionID();
		int planeId = point.getPlane();
		int chunkId = Chunks.id(point);
		boolean chunkAndFloorRulesMet = this.meetsChunkAndFloorRules(regionId, planeId, chunkId);
		boolean inSafeRegion = this.isRegionSafe(regionId);
		return LocationState.builder()
			.worldPoint(point)
			.regionId(regionId)
			.planeId(planeId)
			.chunkId(chunkId)
			.z(z)
			.chunkAndFloorRulesMet(chunkAndFloorRulesMet)
			.inSafeRegion(inSafeRegion)
			.inWarningRegion(this.isWarningRegion(regionId, inSafeRegion, chunkAndFloorRulesMet))
			.inTzhaarEntranceRegion(RegionIndex.TZHAAR_ENTRANCE_REGION_IDS.contains(regionId))
			.inTeleportDisabledRegion(this.isRegionTeleportDisabled(regionId))
			.build();
	}

	private boolean isWarningRegion(int regionId, boolean inSafeRegion, boolean chunkAndFloorRulesMet)
	{
		if (inSafeRegion) return false;

		if (config.displayEverywhere()) return true;

		if (!targets.isTargetRegion(regionId, account.isCompletedWesternEliteDiary(), account::hasDiedAtZulrah))
			return false;
		if (targets.getInstancedOnlyRegionIds().contains(regionId) && !client.isInInstancedRegion()) return false;

		return chunkAndFloorRulesMet;
	}

	private boolean meetsChunkAndFloorRules(int regionId, int planeId, int chunkId)
	{
		if (RegionIndex.EXCLUDED_CHUNK_IDS.contains(chunkId)) return false;

		List<Integer> chunks = targets.getChunkRequirements().get(regionId);
		if (chunks != null && !chunks.contains(chunkId)) return false;

		return planeId == RegionIndex.PLANE_REQUIREMENTS.getOrDefault(regionId, planeId);
	}

	/**
	 * True where entrances are warned about: in a warning region, or in a region of the settings where only the
	 * entrance warns, outside the safe regions and within its chunk and floor rules.
	 */
	public boolean isAtEntranceLocation()
	{
		return state.isInWarningRegion() || (!state.isInSafeRegion()
			&& targets.getEntranceOnlyRegionIds().contains(state.getRegionId()) && state.isChunkAndFloorRulesMet());
	}

	/** True where the crystal cannot teleport. Some regions only block it until a quest is completed. */
	public boolean isRegionTeleportDisabled(int regionId)
	{
		RegionDefinition region = RegionIndex.TELEPORT_DISABLED_REGIONS.get(regionId);
		if (region == null) return false;
		// Read the quest each time: completing it lifts the block straight away.
		return region.getQuestNotCompleted() == null || !account.isQuestCompleted(region.getQuestNotCompleted());
	}

	public boolean isRegionSafe(int regionId)
	{
		boolean atExcludedSafeForRegularHardcoreRegion = this.config.excludeSafeForRegularHardcoreRegions()
			&& RegionIndex.SAFE_FOR_REGULAR_HARDCORE_REGION_IDS.contains(regionId)
			&& !account.getAccountType().isAtRiskInGroupHardcoreRegions();
		boolean atManuallyExcludedConfigRegion = targets.getManuallyExcludedRegionIds().contains(regionId);
		return atExcludedSafeForRegularHardcoreRegion || atManuallyExcludedConfigRegion;
	}

	public boolean isTeleportDisabledPanelEnabled()
	{
		return state.isInTeleportDisabledRegion() && config.displayTeleportDisabled();
	}
}
