package com.escapecrystalnotify.location.regions;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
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

/**
 * The region lookups built from {@link SupportedAreas}: the bosses and raids the side panel lists, the floor,
 * teleport and other region sets the monitors check, and which regions the settings select for an account type.
 * Entrance lookups are in {@link com.escapecrystalnotify.location.entrances.EntranceIndex}. Adding a region rule
 * means adding a field to {@link RegionDefinition} and, if it is looked up by region, one index here.
 */
public final class RegionIndex
{
	private RegionIndex() {}

	// ---- Bosses and raids ----

	/** Every boss and raid, by name, as the side panel lists them. */
	public static final List<RegionDefinition> ENCOUNTERS = SupportedAreas.definitions().stream()
		.filter(RegionDefinition::isEncounter).sorted(Comparator.comparing(RegionDefinition::getRegionName))
		.collect(Collectors.toUnmodifiableList());

	// ---- Safeguards ----

	/** Every boss given a safeguard(...), in table order. Built here, after the table, not by the safeguard class. */
	public static final List<SafeguardDefinition> SAFEGUARDS = SupportedAreas.definitions().stream()
		.map(RegionDefinition::getSafeguard).filter(Objects::nonNull).collect(Collectors.toUnmodifiableList());

	// ---- Regions ----

	/** The floor each region requires, for regions with a floor rule. */
	public static final Map<Integer, Integer> PLANE_REQUIREMENTS = planeRequirements();
	/** Regions that are safe for a regular hardcore account but not for group hardcore or Hardcore Main. */
	public static final Set<Integer> SAFE_FOR_REGULAR_HARDCORE_REGION_IDS = SupportedAreas.definitions().stream()
		.filter(region -> region.getRegionDeathType() == RegionDeathType.UNSAFE_HCGIM)
		.flatMap(region -> Arrays.stream(region.getRegionIds()).boxed())
		.collect(Collectors.toUnmodifiableSet());
	/** The first entry marked teleportDisabled() covering each region. */
	public static final Map<Integer, RegionDefinition> TELEPORT_DISABLED_REGIONS = teleportDisabledRegions();
	/** The regions of the Fight Caves' and the Inferno's entrances. */
	public static final Set<Integer> TZHAAR_ENTRANCE_REGION_IDS = Stream.of(SupportedAreas.BOSS_TZHAAR_FIGHT_CAVES, SupportedAreas.BOSS_INFERNO).map(SupportedAreas::definition)
		.flatMap(region -> Arrays.stream(region.getRegionEntrance().getRegionIds()).boxed())
		.collect(Collectors.toUnmodifiableSet());
	/** Zulrah's regions and its entrance's. */
	public static final Set<Integer> ZULRAH_REGION_IDS = SupportedAreas.BOSS_ZULRAH.definition().getRegionIdSet();
	/** Chunks that never warn, whatever region they are in. */
	public static final Set<Integer> EXCLUDED_CHUNK_IDS = SupportedAreas.definitions().stream()
		.flatMap(region -> Arrays.stream(region.getExcludedChunkIds()).boxed())
		.collect(Collectors.toUnmodifiableSet());

	/** The floor each region requires; also read by name by the differential suite's catalog. */
	public static Map<Integer, Integer> getRegionPlaneMap()
	{
		return PLANE_REQUIREMENTS;
	}

	private static Map<Integer, Integer> planeRequirements()
	{
		Map<Integer, Integer> planes = new HashMap<>();
		for (RegionDefinition region : SupportedAreas.definitions())
		{
			if (region.getPlane() == null) continue;
			for (int regionId : region.getPlaneRegionIds()) planes.put(regionId, region.getPlane());
		}
		return Map.copyOf(planes);
	}

	private static Map<Integer, RegionDefinition> teleportDisabledRegions()
	{
		Map<Integer, RegionDefinition> regions = new HashMap<>();
		for (RegionDefinition region : SupportedAreas.definitions())
		{
			if (!region.isTeleportDisabled()) continue;
			for (int regionId : region.getRegionIds()) regions.putIfAbsent(regionId, region);
		}
		return Map.copyOf(regions);
	}

	// ---- The regions the settings select ----

	/**
	 * Entries whose deaths cost this account type its status and that the settings select: those of the selected
	 * region types and, when {@code teleportDisabled} is on, every entry marked teleportDisabled().
	 */
	private static Stream<RegionDefinition> selected(List<RegionType> types, boolean teleportDisabled, HardcoreType accountType)
	{
		return SupportedAreas.definitions().stream()
			.filter(region -> region.getRegionDeathType().countsFor(accountType)
				&& (types.contains(region.getRegionType()) || teleportDisabled && region.isTeleportDisabled()));
	}

	/** The regions where simply being there warns. */
	public static List<Integer> regionIds(List<RegionType> types, boolean teleportDisabled, HardcoreType accountType)
	{
		return selected(types, teleportDisabled, accountType).flatMap(region -> region.getWarningRegionIds().stream()).collect(Collectors.toList());
	}

	/** The regions of selected entries where only the entrance warns, or where a boss is only dangerous in its instance. */
	public static Set<Integer> entranceOnlyRegionIds(List<RegionType> types, boolean teleportDisabled, HardcoreType accountType)
	{
		return selected(types, teleportDisabled, accountType)
			.filter(region -> region.getRegionEntrance() != null)
			.flatMap(region -> Arrays.stream(region.getRegionIds()).boxed()
				.filter(regionId -> !region.warnsIn(regionId) || region.getRegionEntrance().isBossInstanced()))
			.collect(Collectors.toSet());
	}

	/**
	 * The regions that only warn inside an instance: those of instanced bosses, unless another selected entry
	 * makes the ordinary region dangerous too.
	 */
	public static Set<Integer> instancedOnlyRegionIds(List<RegionType> types, boolean teleportDisabled, HardcoreType accountType)
	{
		Set<Integer> instanced = new HashSet<>();
		Set<Integer> unrestricted = new HashSet<>();
		selected(types, teleportDisabled, accountType).forEach(region ->
		{
			Set<Integer> destination = region.getRegionEntrance() != null && region.getRegionEntrance().isBossInstanced()
				? instanced : unrestricted;
			destination.addAll(region.getWarningRegionIds());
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
	public static Map<Integer, List<Integer>> chunkRequirements(List<RegionType> types, boolean teleportDisabled, HardcoreType accountType)
	{
		Map<Integer, List<Integer>> requirements = new HashMap<>();
		Set<Integer> unrestricted = new HashSet<>();
		selected(types, teleportDisabled, accountType).forEach(region ->
		{
			for (int regionId : region.getRegionIds())
			{
				List<Integer> chunks = region.chunkRule(regionId);
				if (chunks == null)
				{
					if (region.warnsIn(regionId)) unrestricted.add(regionId);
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
