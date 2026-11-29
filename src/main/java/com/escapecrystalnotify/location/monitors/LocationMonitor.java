package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.location.RegionTargets;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.RegionChunkExclusions;
import com.escapecrystalnotify.location.regions.RegionPlaneRequirements;
import com.escapecrystalnotify.location.regions.RegionType;
import java.util.HashMap;
import java.util.HashSet;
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
	private static final Set<Integer> TZHAAR_ENTRANCE_REGION_IDS = tzhaarEntranceRegionIds();
	/** The first teleport-disabled table entry covering each region ID. */
	private static final Map<Integer, RegionDefinition> TELEPORT_DISABLED_REGIONS = teleportDisabledRegions();
	private static final Set<Integer> SAFE_FOR_REGULAR_HARDCORE_REGION_IDS = RegionDefinition.getSafeForRegularHardcoreRegionIds();
	private static final Set<Integer> EXCLUDED_CHUNK_IDS = RegionChunkExclusions.getAllExcludedChunkIds();
	private static final Map<Integer, Integer> PLANE_REQUIREMENTS = RegionPlaneRequirements.getRegionPlaneMap();
	private static final Map<Integer, List<Integer>> CHUNK_REQUIREMENTS = RegionDefinition.getRegionChunkRequirementsMap();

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
	private boolean atNotifyRegionId = false;
	private boolean previouslyAtNotifyRegionId = false;
	@Getter
	private boolean enteredNotifyRegionId = false;
	@Getter
	private boolean atSafeRegionId = false;
	@Getter
	private boolean regionLocationRequirementsMet = false;
	@Getter
	private boolean inTzhaarEntranceRegion = false;
	@Getter
	private boolean atTeleportDisabledRegion = false;

	private static Set<Integer> tzhaarEntranceRegionIds()
	{
		Set<Integer> ids = new HashSet<>(RegionDefinition.BOSS_TZHAAR_FIGHT_CAVES_ENTRANCE.getRegionIdSet());
		ids.addAll(RegionDefinition.BOSS_INFERNO_ENTRANCE.getRegionIdSet());
		return ids;
	}

	/**
	 * Updates the player's location and region rules. Returns false, changing nothing, when there is no
	 * local player, such as while logging in; the rest of that tick's updates are then skipped.
	 */
	public boolean computeLocationMetrics()
	{
		Player player = client.getLocalPlayer();
		if (player == null) return false;

		this.previouslyAtNotifyRegionId = this.atNotifyRegionId;

		this.computeWorldPointMetrics(player);

		this.regionLocationRequirementsMet = this.meetsRegionLocationRequirements();
		this.atSafeRegionId = this.isRegionSafe(this.currentRegionId);
		this.atNotifyRegionId = this.checkAtNotifyLocation();
		this.enteredNotifyRegionId = !this.previouslyAtNotifyRegionId && this.atNotifyRegionId;

		this.inTzhaarEntranceRegion = TZHAAR_ENTRANCE_REGION_IDS.contains(this.currentRegionId);
		this.atTeleportDisabledRegion = this.isRegionTeleportDisabled(this.currentRegionId);
		return true;
	}

	private void computeWorldPointMetrics(Player player)
	{
		// The player's own floor is the current floor, so RuneLite's conversion is right here.
		this.currentWorldPoint = WorldPoint.fromLocalInstance(client, player.getLocalLocation());
		this.currentRegionId = this.currentWorldPoint.getRegionID();
		this.currentPlaneId = this.currentWorldPoint.getPlane();
		this.currentChunkId = LocatedEntrance.computeChunkIdFromWorldPoint(this.currentWorldPoint);
		this.currentPlayer = player;
		this.currentZ = Perspective.getTileHeight(client, player.getLocalLocation(), player.getWorldLocation().getPlane());
	}

	/**
	 * Fills in the player's location from the local player when no tick has computed it yet,
	 * so entrance checks can run before the first location update.
	 */
	public void ensureWorldPoint()
	{
		if (this.currentWorldPoint != null) return;

		Player player = this.currentPlayer != null
			? this.currentPlayer
			: this.client != null
				? this.client.getLocalPlayer()
				: null;

		if (player != null && player.getWorldLocation() != null)
		{
			this.currentWorldPoint = player.getWorldLocation();
			this.currentPlaneId = this.currentWorldPoint.getPlane();
			this.currentPlayer = player;
		}
	}

	private boolean checkAtNotifyLocation()
	{
		if (this.atSafeRegionId) return false;

		if (config.displayEverywhere()) return true;

		if (!targets.isTargetRegion(this.currentRegionId, account.isCompletedWesternEliteDiary(), account::hasDiedAtZulrah))
			return false;
		if (targets.getInstancedOnlyRegionIds().contains(this.currentRegionId) && !client.isInInstancedRegion()) return false;

		return this.regionLocationRequirementsMet;
	}

	private boolean meetsRegionLocationRequirements()
	{
		if (EXCLUDED_CHUNK_IDS.contains(this.currentChunkId)) return false;

		if (CHUNK_REQUIREMENTS.containsKey(this.currentRegionId))
		{
			if (!CHUNK_REQUIREMENTS.get(this.currentRegionId).contains(this.currentChunkId)) return false;
		}

		int planeRequirement = PLANE_REQUIREMENTS.getOrDefault(this.currentRegionId, this.currentPlaneId);
		return this.currentPlaneId == planeRequirement;
	}

	/** True where the crystal cannot teleport. Some regions only block it until a quest is completed. */
	public boolean isRegionTeleportDisabled(int regionId)
	{
		RegionDefinition region = TELEPORT_DISABLED_REGIONS.get(regionId);
		if (region == null) return false;
		// Read the quest each time: completing it lifts the block straight away.
		return region.getQuestNotCompleted() == null || !account.isQuestCompleted(region.getQuestNotCompleted());
	}

	private static Map<Integer, RegionDefinition> teleportDisabledRegions()
	{
		Map<Integer, RegionDefinition> regions = new HashMap<>();
		for (RegionDefinition region : RegionDefinition.values())
		{
			if (region.getRegionType() != RegionType.TELEPORT_DISABLED) continue;
			for (int regionId : region.getRegionIds()) regions.putIfAbsent(regionId, region);
		}
		return Map.copyOf(regions);
	}

	public boolean isRegionSafe(int regionId)
	{
		HardcoreType accountType = account.getAccountType();
		boolean atExcludedSafeForRegularHardcoreRegion = this.config.excludeSafeForRegularHardcoreRegions()
			&& SAFE_FOR_REGULAR_HARDCORE_REGION_IDS.contains(regionId)
			&& accountType != HardcoreType.GROUP_HARDCORE
			&& accountType != HardcoreType.HARDCORE_MAIN;
		boolean atManuallyExcludedConfigRegion = targets.getManuallyExcludedRegionIds().contains(regionId);
		return atExcludedSafeForRegularHardcoreRegion || atManuallyExcludedConfigRegion;
	}

	public boolean isTeleportDisabledPanelEnabled()
	{
		return this.atTeleportDisabledRegion && config.displayTeleportDisabled();
	}
}
