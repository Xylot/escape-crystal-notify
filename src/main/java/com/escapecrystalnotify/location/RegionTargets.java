package com.escapecrystalnotify.location;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.entrance.EntranceDefinition;
import com.escapecrystalnotify.entrance.EntranceTargetType;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.RegionDeathType;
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
	/** Zulrah's regions and its entrance's. */
	private static final Set<Integer> ZULRAH_REGION_IDS = RegionDefinition.BOSS_ZULRAH.getRegionIdSet();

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
	/**
	 * The NPC and object IDs recorded as entrances: every at-risk entrance in the table, whatever the account
	 * type, so an entrance that spawns before the account type is known (as when a fresh client logs in) is
	 * still recorded. {@link #countsForAccount} decides whether one is warned about.
	 */
	private Set<Integer> npcEntranceIds = Set.of();
	private Set<Integer> gameObjectEntranceIds = Set.of();
	/** The death types whose entrances count for the current account type. */
	@Getter(lombok.AccessLevel.NONE)
	private List<RegionDeathType> entranceDeathTypes = getTargetDeathTypes(HardcoreType.NON_HARDCORE);

	/** Rebuilds the region sets from the region settings. */
	public void refreshRegions(HardcoreType accountType)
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
		Set<Integer> entranceOnly = RegionDefinition.getEntranceOnlyRegionIdsFromTypes(targetRegions, deathTypes);
		entranceOnly.removeAll(excludeRegionIds);
		Set<Integer> instancedOnly = RegionDefinition.getInstancedOnlyRegionIdsFromTypes(targetRegions, deathTypes);
		instancedOnly.removeAll(includeRegionIds);
		Map<Integer, List<Integer>> chunks = RegionDefinition.getChunkRequirementsFromTypes(targetRegions, deathTypes);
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
	 * Sets which entrances count for this account type. The recorded IDs are the same for every account
	 * type; only {@link #countsForAccount} changes.
	 */
	public void refreshEntranceIds(HardcoreType accountType)
	{
		List<RegionDeathType> allAtRisk = List.of(RegionDeathType.UNSAFE, RegionDeathType.UNSAFE_HCGIM);
		this.npcEntranceIds = Set.copyOf(RegionDefinition.getEntranceIdsFromTypes(
			List.of(EntranceTargetType.NPC, EntranceTargetType.ANY), allAtRisk));
		this.gameObjectEntranceIds = Set.copyOf(RegionDefinition.getEntranceIdsFromTypes(
			List.of(EntranceTargetType.GAME_OBJECT, EntranceTargetType.ANY), allAtRisk));
		this.entranceDeathTypes = getTargetDeathTypes(accountType);
	}

	/**
	 * True when the encounter this entrance belongs to is dangerous for the current account type, such as
	 * the Fight Caves only for group hardcore and Hardcore Main. Entrances with no owner, such as debug
	 * entrances, always count.
	 */
	public boolean countsForAccount(EntranceDefinition entrance)
	{
		RegionDefinition owner = RegionDefinition.owning(entrance);
		return owner == null || entranceDeathTypes.contains(owner.getRegionDeathType());
	}

	/**
	 * True when the settings select this region. With the elite diary setting on, Zulrah and its
	 * entrance are skipped while the diary's free revive is still unused. Diary and death are read
	 * live, so the target sets never change outside {@link #refreshRegions}.
	 */
	public boolean isTargetRegion(int regionId, boolean completedWesternEliteDiary, BooleanSupplier diedAtZulrah)
	{
		if (!targetRegionIds.contains(regionId)) return false;
		if (!ZULRAH_REGION_IDS.contains(regionId)) return true;
		return !config.excludeZulrahWithEliteDiary() || !completedWesternEliteDiary || diedAtZulrah.getAsBoolean();
	}

	private static List<Integer> parseAdditionalConfigRegionIds(String regionIds)
	{
		return new ArrayList<>(IdParser.parseIds(regionIds));
	}

	private static List<RegionDeathType> getTargetDeathTypes(HardcoreType accountType)
	{
		return accountType.isAtRiskInGroupHardcoreRegions()
			? List.of(RegionDeathType.UNSAFE, RegionDeathType.UNSAFE_HCGIM)
			: List.of(RegionDeathType.UNSAFE);
	}
}
