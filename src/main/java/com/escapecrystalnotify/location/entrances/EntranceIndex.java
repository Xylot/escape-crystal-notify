package com.escapecrystalnotify.location.entrances;

import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.util.Chunks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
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
 * The entrance lookups built from {@link SupportedAreas}: which entrance an object or NPC is, which area owns it,
 * and the ID and rule sets the entrance monitor checks each spawn and despawn. Adding an entrance rule means adding
 * a field to {@link EntranceDefinition} and, if it is looked up by ID, one index here.
 */
public final class EntranceIndex
{
	private EntranceIndex() {}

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
		return SupportedAreas.definitions().stream().map(RegionDefinition::getRegionEntrance).filter(Objects::nonNull);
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
		for (RegionDefinition region : SupportedAreas.definitions())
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
		for (RegionDefinition region : SupportedAreas.definitions())
		{
			if (region.getRegionEntrance() != null) owners.put(region.getRegionEntrance(), region);
		}
		return Collections.unmodifiableMap(owners);
	}

	/** The boss or raid an entrance belongs to, or null for another entry's entrance or one outside the table. */
	public static RegionDefinition encounterOf(EntranceDefinition entrance)
	{
		RegionDefinition owner = owner(entrance);
		return owner != null && owner.isEncounter() ? owner : null;
	}
}
