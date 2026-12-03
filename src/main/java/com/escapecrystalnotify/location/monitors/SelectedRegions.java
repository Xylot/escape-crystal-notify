package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.location.areas.AreaIndex;
import com.escapecrystalnotify.location.areas.AreaSafeRule;
import com.escapecrystalnotify.location.areas.AreaType;
import com.escapecrystalnotify.util.IdParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Quest;

/**
 * The regions and entrances the player has chosen to be warned about, for their account type.
 * Rebuilt when the account type or the region settings change; read by the location and entrance monitors.
 */
@Singleton
@Getter
public class SelectedRegions
{
	@Getter(lombok.AccessLevel.NONE)
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Getter(lombok.AccessLevel.NONE)
	@Inject
	private Client client;
	@Getter(lombok.AccessLevel.NONE)
	@Inject
	private DebugMode debugMode;

	// Read-only once built; a refresh replaces each set rather than editing it.
	private Set<Integer> selectedRegionIds = Set.of();
	private Set<Integer> entranceOnlyRegionIds = Set.of();
	private Set<Integer> instancedOnlyRegionIds = Set.of();
	private Set<Integer> manuallyExcludedRegionIds = Set.of();
	/** The chunks each selected region is limited to, for regions with a chunk rule. */
	private Map<Integer, List<Integer>> chunkRequirements = Map.of();

	/**
	 * Rebuilds the region sets from the region settings, the account type, whose deaths decide which regions are
	 * dangerous, and the account's completed quests, which remove their areas. Called when any of them changes.
	 */
	public void refresh(HardcoreType accountType, Set<Quest> completedQuests)
	{
		ArrayList<AreaType> targetRegions = new ArrayList<>();

		if (config.displayBosses()) targetRegions.add(AreaType.BOSSES);
		if (config.displayRaids()) targetRegions.add(AreaType.RAIDS);
		if (config.displayDungeons()) targetRegions.add(AreaType.DUNGEONS);
		if (config.displayMinigames()) targetRegions.add(AreaType.MINIGAMES);
		boolean teleportDisabled = config.displayTeleportDisabled();

		Set<Integer> regionIds = new HashSet<>(AreaIndex.regionIds(targetRegions, teleportDisabled, accountType, completedQuests));
		Set<Integer> includeRegionIds = IdParser.parseIds(config.includeRegionIds());
		Set<Integer> excludeRegionIds = IdParser.parseIds(config.excludeRegionIds());
		Set<Integer> entranceOnly = AreaIndex.entranceOnlyRegionIds(targetRegions, teleportDisabled, accountType, completedQuests);
		entranceOnly.removeAll(excludeRegionIds);
		Set<Integer> instancedOnly = AreaIndex.instancedOnlyRegionIds(targetRegions, teleportDisabled, accountType, completedQuests);
		instancedOnly.removeAll(includeRegionIds);
		Map<Integer, List<Integer>> chunks = AreaIndex.chunkRequirements(targetRegions, teleportDisabled, accountType, completedQuests);
		chunks.keySet().removeAll(includeRegionIds);
		regionIds.addAll(includeRegionIds);
		regionIds.removeAll(excludeRegionIds);

		this.manuallyExcludedRegionIds = Set.copyOf(excludeRegionIds);
		this.entranceOnlyRegionIds = Collections.unmodifiableSet(entranceOnly);
		this.instancedOnlyRegionIds = Collections.unmodifiableSet(instancedOnly);
		this.chunkRequirements = Map.copyOf(chunks);
		this.selectedRegionIds = Collections.unmodifiableSet(regionIds);
	}

	/**
	 * True when the settings select this region and its area's {@link AreaSafeRule}, if it has one, does not
	 * make it safe. The rule is read live, so the target sets never change outside {@link #refresh}.
	 */
	public boolean isSelected(int regionId)
	{
		return selectedRegionIds.contains(regionId) && !isSafeByRule(regionId);
	}

	/** True when this region's area has an {@link AreaSafeRule} that makes it safe right now. */
	public boolean isSafeByRule(int regionId)
	{
		AreaSafeRule rule = AreaIndex.SAFE_RULES.get(regionId);
		return rule != null && rule.isSafe(config, debugMode.isDeveloperMode(), client::getVarbitValue);
	}
}
