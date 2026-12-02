package com.escapecrystalnotify.location.regions;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.util.Chunks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.api.coords.WorldPoint;

/**
 * Every lookup built from the region table, in one place. The table ({@link RegionDefinition}) only holds the
 * entries; this answers questions about them: which entrance an object is, which entry owns an entrance, which
 * regions the settings select for an account type, and the ID and region sets the monitors check each event.
 * Adding a rule to the table means adding a field to the entrance or entry and, if it is looked up by ID or
 * region, one index here.
 */
public final class RegionIndex
{
	private RegionIndex() {}

	// ---- Entrances ----

	/** Every entry with an entrance, by each of its entrance's IDs, in table order. Some IDs belong to several. */
	private static final Map<Integer, List<RegionDefinition>> BY_ENTRANCE_ID = byEntranceId();
	/** The entry each table entrance belongs to. */
	private static final Map<EntranceDefinition, RegionDefinition> OWNERS = owners();

	/**
	 * The IDs recorded as entrances: every entrance in the table, whatever the account type, so an entrance
	 * that spawns before the account type is known (as when a fresh client logs in) is still recorded.
	 */
	public static final Set<Integer> NPC_ENTRANCE_IDS = Set.copyOf(entranceIds(List.of(EntranceTargetType.NPC, EntranceTargetType.ANY)));
	public static final Set<Integer> OBJECT_ENTRANCE_IDS = Set.copyOf(entranceIds(List.of(EntranceTargetType.GAME_OBJECT, EntranceTargetType.ANY)));
	/** IDs that respawn in place: a new copy replaces the old one. */
	public static final Set<Integer> RESPAWN_IDS = idsOfRule(EntranceDefinition::getRespawnIds);
	/** NPC IDs whose despawn removes every copy. */
	public static final Set<Integer> DESPAWN_CLEAR_IDS = idsOfRule(EntranceDefinition::getDespawnClearIds);
	/** Entrances that despawn as a different object ID, by that ID. */
	public static final Map<Integer, EntranceDefinition> DESPAWN_ALIASES = entrancesBy(EntranceDefinition::getDespawnId);
	/** Entrances that end when an NPC spawns, by that NPC's ID. */
	public static final Map<Integer, EntranceDefinition> ENDING_NPCS = entrancesBy(EntranceDefinition::getEndingNpcId);

	/**
	 * The table entrance an object or NPC with this ID is, where it was seen, or null. An entrance with a chunk
	 * rule must be in one of its chunks; one without must be in one of its regions; one matched from any region
	 * matches anywhere. When several share an ID, the first in table order that matches wins.
	 */
	public static EntranceDefinition findEntrance(int id, WorldPoint location, EntranceTargetType type)
	{
		List<RegionDefinition> candidates = BY_ENTRANCE_ID.get(id);
		if (candidates == null) return null;
		int chunkId = Chunks.id(location);
		int regionId = location.getRegionID();
		for (RegionDefinition region : candidates)
		{
			EntranceDefinition entrance = region.getRegionEntrance();
			if (entrance.getObjectType() != type && entrance.getObjectType() != EntranceTargetType.ANY) continue;
			if (entrance.isFromAnyRegion()) return entrance;
			if (entrance.getFoundInChunkIds() != null)
			{
				if (entrance.getFoundInChunkIds().contains(chunkId)) return entrance;
			}
			else
			{
				for (int allowedRegionId : region.getEntranceSearchRegionIds())
				{
					if (allowedRegionId == regionId) return entrance;
				}
			}
		}
		return null;
	}

	/** The table entry an entrance belongs to, or null for one made outside the table, such as a debug entrance. */
	public static RegionDefinition owner(EntranceDefinition entrance)
	{
		return OWNERS.get(entrance);
	}

	/** The IDs of every entrance in the table of these kinds, whichever accounts it is dangerous for. */
	public static List<Integer> entranceIds(List<EntranceTargetType> types)
	{
		return entrances()
			.filter(entrance -> types.contains(entrance.getObjectType()))
			.flatMap(entrance -> Arrays.stream(entrance.getEntranceIds()).boxed())
			.collect(Collectors.toList());
	}

	private static Stream<EntranceDefinition> entrances()
	{
		return Arrays.stream(RegionDefinition.values()).map(RegionDefinition::getRegionEntrance).filter(Objects::nonNull);
	}

	private static Set<Integer> idsOfRule(Function<EntranceDefinition, Set<Integer>> rule)
	{
		return entrances().flatMap(entrance -> rule.apply(entrance).stream()).collect(Collectors.toUnmodifiableSet());
	}

	private static Map<Integer, EntranceDefinition> entrancesBy(ToIntFunction<EntranceDefinition> id)
	{
		Map<Integer, EntranceDefinition> entrances = new HashMap<>();
		entrances().forEach(entrance ->
		{
			if (id.applyAsInt(entrance) != -1) entrances.put(id.applyAsInt(entrance), entrance);
		});
		return Map.copyOf(entrances);
	}

	private static Map<Integer, List<RegionDefinition>> byEntranceId()
	{
		Map<Integer, List<RegionDefinition>> candidates = new HashMap<>();
		for (RegionDefinition region : RegionDefinition.values())
		{
			if (region.getRegionEntrance() == null) continue;
			for (int id : region.getRegionEntrance().getEntranceIds())
			{
				candidates.computeIfAbsent(id, key -> new ArrayList<>()).add(region);
			}
		}
		candidates.replaceAll((id, regions) -> List.copyOf(regions));
		return Map.copyOf(candidates);
	}

	private static Map<EntranceDefinition, RegionDefinition> owners()
	{
		Map<EntranceDefinition, RegionDefinition> owners = new IdentityHashMap<>();
		for (RegionDefinition region : RegionDefinition.values())
		{
			if (region.getRegionEntrance() != null) owners.put(region.getRegionEntrance(), region);
		}
		return Collections.unmodifiableMap(owners);
	}

	// ---- Bosses and raids ----

	/** Every boss and raid, by name, as the side panel lists them. */
	public static final List<RegionDefinition> ENCOUNTERS = Arrays.stream(RegionDefinition.values())
		.filter(RegionDefinition::isEncounter).sorted(Comparator.comparing(RegionDefinition::getRegionName))
		.collect(Collectors.toUnmodifiableList());

	/** The boss or raid an entrance belongs to, or null for another entry's entrance or one outside the table. */
	public static RegionDefinition encounterOf(EntranceDefinition entrance)
	{
		RegionDefinition owner = owner(entrance);
		return owner != null && owner.isEncounter() ? owner : null;
	}

	// ---- Safeguards ----

	/** Every boss written with .safeguard(...), in table order. Built here, after the table, not by the safeguard class. */
	static final List<SafeguardDefinition> SAFEGUARDS = Arrays.stream(RegionDefinition.values())
		.map(RegionDefinition::getSafeguard).filter(Objects::nonNull).collect(Collectors.toUnmodifiableList());

	// ---- Regions ----

	/** The floor each region requires, for regions with a floor rule. */
	public static final Map<Integer, Integer> PLANE_REQUIREMENTS = planeRequirements();
	/** Regions that are safe for a regular hardcore account but not for group hardcore or Hardcore Main. */
	public static final Set<Integer> SAFE_FOR_REGULAR_HARDCORE_REGION_IDS = Arrays.stream(RegionDefinition.values())
		.filter(region -> region.getRegionDeathType() == RegionDeathType.UNSAFE_HCGIM)
		.flatMap(region -> Arrays.stream(region.getRegionIds()).boxed())
		.collect(Collectors.toUnmodifiableSet());
	/** The first teleport-disabled entry covering each region. */
	public static final Map<Integer, RegionDefinition> TELEPORT_DISABLED_REGIONS = teleportDisabledRegions();
	/** The regions of the Fight Caves' and the Inferno's entrances. */
	public static final Set<Integer> TZHAAR_ENTRANCE_REGION_IDS = Stream.of(RegionDefinition.BOSS_TZHAAR_FIGHT_CAVES, RegionDefinition.BOSS_INFERNO)
		.flatMap(region -> Arrays.stream(region.getRegionEntrance().getRegionIds()).boxed())
		.collect(Collectors.toUnmodifiableSet());
	/** Zulrah's regions and its entrance's. */
	public static final Set<Integer> ZULRAH_REGION_IDS = RegionDefinition.BOSS_ZULRAH.getRegionIdSet();
	/** Chunks that never warn, whatever region they are in. */
	public static final Set<Integer> EXCLUDED_CHUNK_IDS = Arrays.stream(RegionDefinition.values())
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
		for (RegionDefinition region : RegionDefinition.values())
		{
			if (region.getPlane() == null) continue;
			for (int regionId : region.getPlaneRegionIds()) planes.put(regionId, region.getPlane());
		}
		return Map.copyOf(planes);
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

	// ---- The regions the settings select ----

	/** Entries of the selected region types whose deaths cost this account type its status. */
	private static Stream<RegionDefinition> selected(List<RegionType> types, HardcoreType accountType)
	{
		return Arrays.stream(RegionDefinition.values())
			.filter(region -> region.getRegionDeathType().countsFor(accountType) && types.contains(region.getRegionType()));
	}

	/** The regions where simply being there warns. */
	public static List<Integer> regionIds(List<RegionType> types, HardcoreType accountType)
	{
		return selected(types, accountType).flatMap(region -> region.getWarningRegionIds().stream()).collect(Collectors.toList());
	}

	/** The regions of selected entries where only the entrance warns, or where a boss is only dangerous in its instance. */
	public static Set<Integer> entranceOnlyRegionIds(List<RegionType> types, HardcoreType accountType)
	{
		return selected(types, accountType)
			.filter(region -> region.getRegionEntrance() != null)
			.flatMap(region -> Arrays.stream(region.getRegionIds()).boxed()
				.filter(regionId -> !region.warnsIn(regionId) || region.getRegionEntrance().isBossInstanced()))
			.collect(Collectors.toSet());
	}

	/**
	 * The regions that only warn inside an instance: those of instanced bosses, unless another selected entry
	 * makes the ordinary region dangerous too.
	 */
	public static Set<Integer> instancedOnlyRegionIds(List<RegionType> types, HardcoreType accountType)
	{
		Set<Integer> instanced = new HashSet<>();
		Set<Integer> unrestricted = new HashSet<>();
		selected(types, accountType).forEach(region ->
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
	public static Map<Integer, List<Integer>> chunkRequirements(List<RegionType> types, HardcoreType accountType)
	{
		Map<Integer, List<Integer>> requirements = new HashMap<>();
		Set<Integer> unrestricted = new HashSet<>();
		selected(types, accountType).forEach(region ->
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
