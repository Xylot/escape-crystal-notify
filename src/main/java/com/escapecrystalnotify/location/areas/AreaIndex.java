package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.api.Quest;

/**
 * The lookups built from {@link SupportedAreas}: the bosses and raids the side panel lists, the floor,
 * teleport and other region sets the monitors check, and which regions the settings select for an account type.
 * Entrance lookups are in {@link com.escapecrystalnotify.location.entrances.EntranceIndex}. Adding an area rule
 * means adding a field to {@link AreaDefinition} and, if it is looked up by region, one index here.
 */
public final class AreaIndex
{
	private AreaIndex() {}

	// ---- Bosses and raids ----

	/** Every boss and raid, by name, as the side panel lists them. */
	public static final List<AreaDefinition> ENCOUNTERS = SupportedAreas.definitions().stream()
		.filter(AreaDefinition::isEncounter).sorted(Comparator.comparing(AreaDefinition::getName))
		.collect(Collectors.toUnmodifiableList());

	// ---- Safeguards ----

	/** Every boss given a safeguard(...), in table order. Built here, after the table, not by the safeguard class. */
	public static final List<SafeguardDefinition> SAFEGUARDS = SupportedAreas.definitions().stream()
		.map(AreaDefinition::getSafeguard).filter(Objects::nonNull).collect(Collectors.toUnmodifiableList());

	// ---- Regions ----

	/** The floor each region requires, for regions with a floor rule. */
	public static final Map<Integer, Integer> PLANE_REQUIREMENTS = planeRequirements();
	/** Regions that are safe for a regular hardcore account but not for group hardcore or Hardcore Main. */
	public static final Set<Integer> SAFE_FOR_REGULAR_HARDCORE_REGION_IDS = SupportedAreas.definitions().stream()
		.filter(area -> area.getDeathType() == AreaDeathType.UNSAFE_HCGIM)
		.flatMap(area -> Arrays.stream(area.getRegionIds()).boxed())
		.collect(Collectors.toUnmodifiableSet());
	/** The entries marked teleportDisabled() covering each region. */
	private static final Map<Integer, List<AreaDefinition>> TELEPORT_DISABLED_REGIONS = teleportDisabledRegions();
	/** The quests whose completion removes an area: the ones the account monitor watches. */
	public static final Set<Quest> AREA_QUESTS = SupportedAreas.definitions().stream()
		.map(AreaDefinition::getUntilQuest).filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());
	/** The entrance regions of the areas marked alwaysTrackEntrance(), where entrances are tracked even without a warning. */
	public static final Set<Integer> ALWAYS_TRACKED_ENTRANCE_REGION_IDS = SupportedAreas.definitions().stream()
		.filter(AreaDefinition::isEntranceAlwaysTracked)
		.flatMap(area -> Arrays.stream(area.getEntrance().getRegionIds()).boxed())
		.collect(Collectors.toUnmodifiableSet());
	/** The safe rule of each region whose area has one, its entrance's regions included. */
	public static final Map<Integer, AreaSafeRule> SAFE_RULES = safeRules();
	/** Chunks that never warn, whatever region they are in. */
	public static final Set<Integer> EXCLUDED_CHUNK_IDS = SupportedAreas.definitions().stream()
		.flatMap(area -> Arrays.stream(area.getExcludedChunkIds()).boxed())
		.collect(Collectors.toUnmodifiableSet());

	/** The floor each region requires; also read by name by the differential suite's catalog. */
	public static Map<Integer, Integer> getRegionPlaneMap()
	{
		return PLANE_REQUIREMENTS;
	}

	private static Map<Integer, Integer> planeRequirements()
	{
		Map<Integer, Integer> planes = new HashMap<>();
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			if (area.getPlane() == null) continue;
			for (int regionId : area.getPlaneRegionIds()) planes.put(regionId, area.getPlane());
		}
		return Map.copyOf(planes);
	}

	private static Map<Integer, List<AreaDefinition>> teleportDisabledRegions()
	{
		Map<Integer, List<AreaDefinition>> regions = new HashMap<>();
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			if (!area.isTeleportDisabled()) continue;
			for (int regionId : area.getRegionIds()) regions.computeIfAbsent(regionId, k -> new ArrayList<>()).add(area);
		}
		return Map.copyOf(regions);
	}

	/** True where an entry marked teleportDisabled() and still considered covers the region. */
	public static boolean isTeleportDisabled(int regionId, Set<Quest> completedQuests)
	{
		return TELEPORT_DISABLED_REGIONS.getOrDefault(regionId, List.of()).stream()
			.anyMatch(area -> area.isConsidered(completedQuests));
	}

	private static Map<Integer, AreaSafeRule> safeRules()
	{
		Map<Integer, AreaSafeRule> rules = new HashMap<>();
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			if (area.getSafeRule() == null) continue;
			for (int regionId : area.getRegionIds())
			{
				if (rules.put(regionId, area.getSafeRule()) != null)
				{
					throw new IllegalStateException("Region " + regionId + " has two safe rules");
				}
			}
		}
		return Map.copyOf(rules);
	}

	// ---- The regions the settings select ----

	/**
	 * Entries whose deaths cost this account type its status and that the settings select: those of the selected
	 * area types and, when {@code teleportDisabled} is on, every entry marked teleportDisabled(). Entries whose
	 * quest is completed are left out, so another entry covering the same region decides it.
	 */
	private static Stream<AreaDefinition> selected(List<AreaType> types, boolean teleportDisabled, HardcoreType accountType,
		Set<Quest> completedQuests)
	{
		return SupportedAreas.definitions().stream()
			.filter(area -> area.isConsidered(completedQuests) && area.getDeathType().countsFor(accountType)
				&& (types.contains(area.getType()) || teleportDisabled && area.isTeleportDisabled()));
	}

	/** The regions where simply being there warns. */
	public static List<Integer> regionIds(List<AreaType> types, boolean teleportDisabled, HardcoreType accountType, Set<Quest> completedQuests)
	{
		return selected(types, teleportDisabled, accountType, completedQuests).flatMap(area -> area.getWarningRegionIds().stream()).collect(Collectors.toList());
	}

	/** The regions of selected entries where only the entrance warns, or where a boss is only dangerous in its instance. */
	public static Set<Integer> entranceOnlyRegionIds(List<AreaType> types, boolean teleportDisabled, HardcoreType accountType, Set<Quest> completedQuests)
	{
		return selected(types, teleportDisabled, accountType, completedQuests)
			.filter(area -> area.getEntrance() != null)
			.flatMap(area -> Arrays.stream(area.getRegionIds()).boxed()
				.filter(regionId -> !area.warnsIn(regionId) || area.getEntrance().isBossInstanced()))
			.collect(Collectors.toSet());
	}

	/**
	 * The regions that only warn inside an instance: those of instanced bosses, unless another selected entry
	 * makes the ordinary region dangerous too.
	 */
	public static Set<Integer> instancedOnlyRegionIds(List<AreaType> types, boolean teleportDisabled, HardcoreType accountType, Set<Quest> completedQuests)
	{
		Set<Integer> instanced = new HashSet<>();
		Set<Integer> unrestricted = new HashSet<>();
		selected(types, teleportDisabled, accountType, completedQuests).forEach(area ->
		{
			Set<Integer> destination = area.getEntrance() != null && area.getEntrance().isBossInstanced()
				? instanced : unrestricted;
			destination.addAll(area.getWarningRegionIds());
		});
		instanced.removeAll(unrestricted);
		return instanced;
	}

	/**
	 * The chunks each selected region is limited to. An encounter's chunk rule covers only its own regions,
	 * and its entrance's only the entrance's. A chunk rule is dropped where another selected entry warns
	 * across the whole region, as Edgeville Dungeon does around the Bryophyta entrance's chunk.
	 * No region may have two chunk rules.
	 */
	public static Map<Integer, List<Integer>> chunkRequirements(List<AreaType> types, boolean teleportDisabled, HardcoreType accountType, Set<Quest> completedQuests)
	{
		Map<Integer, List<Integer>> requirements = new HashMap<>();
		Set<Integer> unrestricted = new HashSet<>();
		selected(types, teleportDisabled, accountType, completedQuests).forEach(area ->
		{
			for (int regionId : area.getRegionIds())
			{
				List<Integer> chunks = area.chunkRule(regionId);
				if (chunks == null)
				{
					if (area.warnsIn(regionId)) unrestricted.add(regionId);
				}
				else if (requirements.put(regionId, chunks) != null)
				{
					throw new IllegalStateException("Region " + regionId + " has two chunk rules");
				}
			}
		});
		requirements.keySet().removeAll(unrestricted);
		return requirements;
	}
}
