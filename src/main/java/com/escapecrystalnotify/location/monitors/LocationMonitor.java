package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.location.RegionTargets;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.RegionChunkExclusions;
import com.escapecrystalnotify.location.regions.RegionPlaneRequirements;
import com.escapecrystalnotify.location.regions.RegionType;
import java.util.Arrays;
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
	private static final int ZULRAH_ENTRANCE_REGION_ID = 8751;
	private static final Set<Integer> LEVIATHAN_LOBBY_CHUNK_IDS = Set.of(525092, 525093, 527139, 527140, 527141, 529188);
	private static final Set<Integer> DOOM_LOBBY_CHUNK_IDS = Set.of(335016, 335017, 335018, 337064, 337065, 337066);
	private static final Set<Integer> LEVIATHAN_REGION_IDS = RegionDefinition.BOSS_THE_LEVIATHAN.getRegionIdSet();
	private static final Set<Integer> DOOM_REGION_IDS = RegionDefinition.BOSS_DOOM_OF_MOKHAIOTL.getRegionIdSet();
	private static final Set<Integer> TZHAAR_ENTRANCE_REGION_IDS = tzhaarEntranceRegionIds();
	private static final Set<Integer> TELEPORT_DISABLED_REGION_IDS = RegionDefinition.getTeleportDisabledRegionIds();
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
	private boolean atLeviathanRegionId = false;
	@Getter
	private boolean atLeviathanLobby = false;
	@Getter
	private boolean atDoomRegionId = false;
	@Getter
	private boolean atDoomLobby = false;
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

	public void computeLocationMetrics()
	{
		this.previouslyAtNotifyRegionId = this.atNotifyRegionId;

		this.computeWorldPointMetrics();

		this.regionLocationRequirementsMet = this.meetsRegionLocationRequirements();
		this.atSafeRegionId = this.isRegionSafe(this.currentRegionId);
		this.atNotifyRegionId = this.checkAtNotifyLocation();
		this.enteredNotifyRegionId = !this.previouslyAtNotifyRegionId && this.atNotifyRegionId;

		this.atLeviathanRegionId = LEVIATHAN_REGION_IDS.contains(this.currentRegionId);
		this.atLeviathanLobby = LEVIATHAN_LOBBY_CHUNK_IDS.contains(this.currentChunkId);
		this.atDoomRegionId = DOOM_REGION_IDS.contains(this.currentRegionId);
		this.atDoomLobby = DOOM_LOBBY_CHUNK_IDS.contains(this.currentChunkId);
		this.inTzhaarEntranceRegion = TZHAAR_ENTRANCE_REGION_IDS.contains(this.currentRegionId);
		this.atTeleportDisabledRegion = this.isRegionTeleportDisabled(this.currentRegionId);
	}

	private void computeWorldPointMetrics()
	{
		this.currentWorldPoint = WorldPoint.fromLocalInstance(client, client.getLocalPlayer().getLocalLocation());
		this.currentRegionId = this.currentWorldPoint.getRegionID();
		this.currentPlaneId = this.currentWorldPoint.getPlane();
		this.currentChunkId = computeChunkIdFromWorldPoint(this.currentWorldPoint);
		this.currentPlayer = client.getLocalPlayer();

		if (this.currentPlayer != null)
		{
			this.currentZ = Perspective.getTileHeight(
				client,
				currentPlayer.getLocalLocation(),
				currentPlayer.getWorldLocation().getPlane()
			);
		}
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

		if (this.currentRegionId == ZULRAH_ENTRANCE_REGION_ID)
		{
			targets.updateZulrahRegions(account.isCompletedWesternEliteDiary(), account.hasDiedAtZulrah());
		}

		if (!targets.getTargetRegionIds().contains(this.currentRegionId)) return false;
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

	public boolean isRegionTeleportDisabled(int regionId)
	{
		if (!TELEPORT_DISABLED_REGION_IDS.contains(regionId)) return false;

		for (RegionDefinition region : RegionDefinition.values())
		{
			if (region.getRegionType() == RegionType.TELEPORT_DISABLED
				&& Arrays.stream(region.getRegionIds()).anyMatch(id -> id == regionId))
			{
				if (region.getQuestNotCompleted() != null)
				{
					return !account.isQuestCompleted(region.getQuestNotCompleted());
				}
				return true;
			}
		}

		return false;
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

	public boolean isDoomRegion(int regionId)
	{
		return DOOM_REGION_IDS.contains(regionId);
	}

	public boolean isTeleportDisabledPanelEnabled()
	{
		return this.atTeleportDisabledRegion && config.displayTeleportDisabled();
	}

	public static int computeChunkIdFromWorldPoint(WorldPoint worldPoint)
	{
		final int currentChunkX = worldPoint.getX() >> 3;
		final int currentChunkY = worldPoint.getY() >> 3;

		return (currentChunkX << 11) | currentChunkY;
	}
}
