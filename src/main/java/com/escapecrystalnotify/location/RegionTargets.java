package com.escapecrystalnotify.location;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.entrance.EntranceTargetType;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.RegionDeathType;
import com.escapecrystalnotify.location.regions.RegionType;
import com.escapecrystalnotify.util.IdParser;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;
import lombok.Getter;

/**
 * The regions and entrances the player has chosen to be warned about, for their account type.
 * Rebuilt when the account type or the region settings change; read by the location and entrance monitors.
 */
@Singleton
@Getter
public class RegionTargets
{
	private static final Set<Integer> ZULRAH_REGION_IDS = RegionDefinition.BOSS_ZULRAH.getRegionIdSet();
	private static final Set<Integer> ZULRAH_ENTRANCE_REGION_IDS = RegionDefinition.BOSS_ZULRAH_ENTRANCE.getRegionIdSet();

	@Getter(lombok.AccessLevel.NONE)
	@Inject
	private EscapeCrystalNotifyConfig config;

	@Getter(lombok.AccessLevel.NONE)
	@Inject
	@Named("developerMode")
	private boolean developerMode;

	private Set<Integer> targetRegionIds = new HashSet<>();
	private Set<Integer> entranceOnlyRegionIds = new HashSet<>();
	private Set<Integer> instancedOnlyRegionIds = new HashSet<>();
	private Set<Integer> manuallyExcludedRegionIds = new HashSet<>();
	private Set<Integer> debugGameObjectEntranceIds = new HashSet<>();
	private Set<Integer> debugNpcEntranceIds = new HashSet<>();
	private Set<Integer> npcEntranceIds = new HashSet<>();
	private Set<Integer> gameObjectEntranceIds = new HashSet<>();

	/** Rebuilds the region sets from the region settings. */
	public void refreshRegions(HardcoreType accountType, boolean completedWesternEliteDiary)
	{
		ArrayList<RegionType> targetRegions = new ArrayList<>();

		if (config.displayBosses()) targetRegions.add(RegionType.BOSSES);
		if (config.displayRaids()) targetRegions.add(RegionType.RAIDS);
		if (config.displayDungeons()) targetRegions.add(RegionType.DUNGEONS);
		if (config.displayMinigames()) targetRegions.add(RegionType.MINIGAMES);
		if (config.displayTeleportDisabled()) targetRegions.add(RegionType.TELEPORT_DISABLED);

		List<RegionDeathType> deathTypes = getTargetDeathTypes(accountType);
		Set<Integer> regionIds = new HashSet<>(RegionDefinition.getRegionIdsFromTypes(targetRegions, deathTypes));
		List<Integer> includeRegionIds = parseAdditionalConfigRegionIds(config.includeRegionIds());
		List<Integer> excludeRegionIds = parseAdditionalConfigRegionIds(config.excludeRegionIds());
		this.manuallyExcludedRegionIds = new HashSet<>(excludeRegionIds);
		this.entranceOnlyRegionIds = RegionDefinition.getEntranceOnlyRegionIdsFromTypes(targetRegions, deathTypes);
		this.entranceOnlyRegionIds.removeAll(excludeRegionIds);
		this.instancedOnlyRegionIds = RegionDefinition.getInstancedOnlyRegionIdsFromTypes(targetRegions, deathTypes);
		this.instancedOnlyRegionIds.removeAll(includeRegionIds);
		this.debugGameObjectEntranceIds = developerMode
			? IdParser.parseIds(config.debugEntranceObjects()) : Collections.emptySet();
		this.debugNpcEntranceIds = developerMode
			? IdParser.parseIds(config.debugEntranceNpcs()) : Collections.emptySet();

		regionIds.addAll(includeRegionIds);
		regionIds.removeAll(excludeRegionIds);

		if (config.excludeZulrahWithEliteDiary() && completedWesternEliteDiary)
		{
			regionIds.removeAll(ZULRAH_REGION_IDS);
		}

		this.targetRegionIds = regionIds;
	}

	/** Rebuilds which NPC and object IDs count as entrances. These only depend on the account type. */
	public void refreshEntranceIds(HardcoreType accountType)
	{
		List<RegionDeathType> deathTypes = getTargetDeathTypes(accountType);
		this.npcEntranceIds = new HashSet<>(RegionDefinition.getEntranceIdsFromTypes(
			List.of(EntranceTargetType.NPC, EntranceTargetType.ANY), deathTypes));
		this.gameObjectEntranceIds = new HashSet<>(RegionDefinition.getEntranceIdsFromTypes(
			List.of(EntranceTargetType.GAME_OBJECT, EntranceTargetType.ANY), deathTypes));
	}

	/**
	 * Zulrah stays dangerous with the elite diary until the free revive is used.
	 * Updates the target regions while the player is at the Zulrah entrance.
	 */
	public void updateZulrahRegions(boolean completedWesternEliteDiary, boolean diedAtZulrah)
	{
		if (!config.excludeZulrahWithEliteDiary() || !completedWesternEliteDiary) return;

		if (diedAtZulrah)
		{
			this.targetRegionIds.addAll(ZULRAH_REGION_IDS);
			this.targetRegionIds.addAll(ZULRAH_ENTRANCE_REGION_IDS);
		}
		else
		{
			this.targetRegionIds.removeAll(ZULRAH_REGION_IDS);
			this.targetRegionIds.removeAll(ZULRAH_ENTRANCE_REGION_IDS);
		}
	}

	private static List<Integer> parseAdditionalConfigRegionIds(String regionIds)
	{
		return new ArrayList<>(IdParser.parseIds(regionIds));
	}

	private static List<RegionDeathType> getTargetDeathTypes(HardcoreType accountType)
	{
		switch (accountType)
		{
			case HARDCORE_MAIN:
			case GROUP_HARDCORE:
				return Arrays.asList(RegionDeathType.UNSAFE, RegionDeathType.UNSAFE_HCGIM);
			default:
				return List.of(RegionDeathType.UNSAFE);
		}
	}
}
