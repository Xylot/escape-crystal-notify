package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.util.Chunks;
import com.escapecrystalnotify.location.RegionTargets;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.RegionIndex;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;

/** Tracks where the player is and which region rules apply there. Updated once per game tick. */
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

	@Getter
	private Player currentPlayer;
	@Getter
	private WorldPoint currentWorldPoint;
	@Getter
	private int currentRegionId;
	@Getter
	private int currentZ;
	@Getter
	private int currentPlaneId;
	@Getter
	private int currentChunkId;
	@Getter
	private boolean inWarningRegion = false;
	@Getter
	private boolean inSafeRegion = false;
	@Getter
	private boolean chunkAndFloorRulesMet = false;
	@Getter
	private boolean inTzhaarEntranceRegion = false;
	@Getter
	private boolean inTeleportDisabledRegion = false;

	/**
	 * Updates the player's location and region rules. Returns false, changing nothing, when there is no
	 * local player, such as while logging in; the rest of that tick's updates are then skipped.
	 */
	public boolean update()
	{
		Player player = client.getLocalPlayer();
		if (player == null) return false;

		this.updatePosition(player);

		this.chunkAndFloorRulesMet = this.meetsChunkAndFloorRules();
		this.inSafeRegion = this.isRegionSafe(this.currentRegionId);
		this.inWarningRegion = this.isInWarningRegionNow();

		this.inTzhaarEntranceRegion = RegionIndex.TZHAAR_ENTRANCE_REGION_IDS.contains(this.currentRegionId);
		this.inTeleportDisabledRegion = this.isRegionTeleportDisabled(this.currentRegionId);
		return true;
	}

	private void updatePosition(Player player)
	{
		// The player's own floor is the current floor, so RuneLite's conversion is right here.
		this.currentWorldPoint = WorldPoint.fromLocalInstance(client, player.getLocalLocation());
		this.currentRegionId = this.currentWorldPoint.getRegionID();
		this.currentPlaneId = this.currentWorldPoint.getPlane();
		this.currentChunkId = Chunks.id(this.currentWorldPoint);
		this.currentPlayer = player;
		this.currentZ = Perspective.getTileHeight(client, player.getLocalLocation(), player.getWorldLocation().getPlane());
	}

	private boolean isInWarningRegionNow()
	{
		if (this.inSafeRegion) return false;

		if (config.displayEverywhere()) return true;

		if (!targets.isTargetRegion(this.currentRegionId, account.isCompletedWesternEliteDiary(), account::hasDiedAtZulrah))
			return false;
		if (targets.getInstancedOnlyRegionIds().contains(this.currentRegionId) && !client.isInInstancedRegion()) return false;

		return this.chunkAndFloorRulesMet;
	}

	private boolean meetsChunkAndFloorRules()
	{
		if (RegionIndex.EXCLUDED_CHUNK_IDS.contains(this.currentChunkId)) return false;

		List<Integer> chunks = targets.getChunkRequirements().get(this.currentRegionId);
		if (chunks != null && !chunks.contains(this.currentChunkId)) return false;

		int planeRequirement = RegionIndex.PLANE_REQUIREMENTS.getOrDefault(this.currentRegionId, this.currentPlaneId);
		return this.currentPlaneId == planeRequirement;
	}

	/**
	 * True where entrances are warned about: in a warning region, or in a region of the settings where only the
	 * entrance warns, outside the safe regions and within its chunk and floor rules.
	 */
	public boolean isAtEntranceLocation()
	{
		return this.inWarningRegion || (!this.inSafeRegion
			&& targets.getEntranceOnlyRegionIds().contains(this.currentRegionId) && this.chunkAndFloorRulesMet);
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
		return this.inTeleportDisabledRegion && config.displayTeleportDisabled();
	}
}
