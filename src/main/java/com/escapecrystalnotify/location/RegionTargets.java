package com.escapecrystalnotify.location;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.regions.RegionIndex;
import com.escapecrystalnotify.location.regions.RegionType;
import com.escapecrystalnotify.util.IdParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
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
	@Getter(lombok.AccessLevel.NONE)
	@Inject
	private EscapeCrystalNotifyConfig config;

	@Getter(lombok.AccessLevel.NONE)
	@Inject
	@Named("developerMode")
	private boolean developerMode;

	// Read-only once built; a refresh replaces each set rather than editing it.
	private Set<Integer> targetRegionIds = Set.of();
	private Set<Integer> entranceOnlyRegionIds = Set.of();
	private Set<Integer> instancedOnlyRegionIds = Set.of();
	private Set<Integer> manuallyExcludedRegionIds = Set.of();
	/** The chunks each selected region is limited to, for regions with a chunk rule. */
	private Map<Integer, List<Integer>> chunkRequirements = Map.of();
	private Set<Integer> debugGameObjectEntranceIds = Set.of();
	private Set<Integer> debugNpcEntranceIds = Set.of();
	/** The NPC IDs recorded as entrances; see {@link RegionIndex#NPC_ENTRANCE_IDS}. */
	public Set<Integer> getNpcEntranceIds()
	{
		return RegionIndex.NPC_ENTRANCE_IDS;
	}

	/** The object IDs recorded as entrances; see {@link RegionIndex#OBJECT_ENTRANCE_IDS}. */
	public Set<Integer> getGameObjectEntranceIds()
	{
		return RegionIndex.OBJECT_ENTRANCE_IDS;
	}

	/**
	 * Rebuilds the region sets from the region settings and the account type, whose deaths decide which
	 * regions are dangerous. Called when either changes.
	 */
	public void refresh(HardcoreType accountType)
	{
		ArrayList<RegionType> targetRegions = new ArrayList<>();

		if (config.displayBosses()) targetRegions.add(RegionType.BOSSES);
		if (config.displayRaids()) targetRegions.add(RegionType.RAIDS);
		if (config.displayDungeons()) targetRegions.add(RegionType.DUNGEONS);
		if (config.displayMinigames()) targetRegions.add(RegionType.MINIGAMES);
		if (config.displayTeleportDisabled()) targetRegions.add(RegionType.TELEPORT_DISABLED);

		Set<Integer> regionIds = new HashSet<>(RegionIndex.regionIds(targetRegions, accountType));
		List<Integer> includeRegionIds = parseAdditionalConfigRegionIds(config.includeRegionIds());
		List<Integer> excludeRegionIds = parseAdditionalConfigRegionIds(config.excludeRegionIds());
		Set<Integer> entranceOnly = RegionIndex.entranceOnlyRegionIds(targetRegions, accountType);
		entranceOnly.removeAll(excludeRegionIds);
		Set<Integer> instancedOnly = RegionIndex.instancedOnlyRegionIds(targetRegions, accountType);
		instancedOnly.removeAll(includeRegionIds);
		Map<Integer, List<Integer>> chunks = RegionIndex.chunkRequirements(targetRegions, accountType);
		chunks.keySet().removeAll(includeRegionIds);
		regionIds.addAll(includeRegionIds);
		regionIds.removeAll(excludeRegionIds);

		this.manuallyExcludedRegionIds = Set.copyOf(excludeRegionIds);
		this.entranceOnlyRegionIds = Collections.unmodifiableSet(entranceOnly);
		this.instancedOnlyRegionIds = Collections.unmodifiableSet(instancedOnly);
		this.chunkRequirements = Map.copyOf(chunks);
		this.debugGameObjectEntranceIds = developerMode
			? Collections.unmodifiableSet(IdParser.parseIds(config.debugEntranceObjects())) : Set.of();
		this.debugNpcEntranceIds = developerMode
			? Collections.unmodifiableSet(IdParser.parseIds(config.debugEntranceNpcs())) : Set.of();
		this.targetRegionIds = Collections.unmodifiableSet(regionIds);
	}

	/**
	 * True when the settings select this region. With the elite diary setting on, Zulrah and its
	 * entrance are skipped while the diary's free revive is still unused. Diary and death are read
	 * live, so the target sets never change outside {@link #refresh}.
	 */
	public boolean isTargetRegion(int regionId, boolean completedWesternEliteDiary, BooleanSupplier diedAtZulrah)
	{
		if (!targetRegionIds.contains(regionId)) return false;
		if (!RegionIndex.ZULRAH_REGION_IDS.contains(regionId)) return true;
		return !config.excludeZulrahWithEliteDiary() || !completedWesternEliteDiary || diedAtZulrah.getAsBoolean();
	}

	private static List<Integer> parseAdditionalConfigRegionIds(String regionIds)
	{
		return new ArrayList<>(IdParser.parseIds(regionIds));
	}
}
