package com.escapecrystalnotify.location.entrances;

import com.escapecrystalnotify.location.areas.AreaDefinition;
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
import lombok.Getter;
import net.runelite.api.coords.WorldPoint;

/**
 * The entrance lookups built from one area table: which entrance an object or NPC is, which area owns it, and the
 * ID and rule sets the entrance monitor checks each spawn and despawn. Held by
 * {@link com.escapecrystalnotify.location.AreaTable}. Adding an entrance rule means adding a field to
 * {@link EntranceDefinition} and, if it is looked up by ID, one index here.
 */
@Getter
public final class EntranceIndex
{
	/** Every entry with an entrance, by each of its entrance's IDs, in table order. Some IDs belong to several. */
	@Getter(lombok.AccessLevel.NONE)
	private final Map<Integer, List<AreaDefinition>> byEntranceId;
	/** The entry each table entrance belongs to. */
	@Getter(lombok.AccessLevel.NONE)
	private final Map<EntranceDefinition, AreaDefinition> owners;
	/** Every table entrance, in table order. */
	@Getter(lombok.AccessLevel.NONE)
	private final List<EntranceDefinition> entrances;

	/**
	 * The IDs recorded as entrances: every entrance in the table, whatever the account type, so an entrance
	 * that spawns before the account type is known (as when a fresh client logs in) is still recorded.
	 */
	private final Set<Integer> npcEntranceIds;
	private final Set<Integer> objectEntranceIds;
	/** IDs given {@link EntranceDefinition#respawnsInPlace}. */
	private final Set<Integer> respawnIds;
	/** IDs given {@link EntranceDefinition#clearedOnDespawn}. */
	private final Set<Integer> despawnClearIds;
	/** Entrances that despawn as a different object ID, by that ID. */
	private final Map<Integer, EntranceDefinition> despawnAliases;
	/** Entrances that end when an NPC spawns, by that NPC's ID. */
	private final Map<Integer, EntranceDefinition> endingNpcs;

	public EntranceIndex(List<AreaDefinition> definitions)
	{
		this.entrances = definitions.stream().map(AreaDefinition::getEntrance).filter(Objects::nonNull)
			.collect(Collectors.toUnmodifiableList());
		this.byEntranceId = byEntranceId(definitions);
		this.owners = owners(definitions);
		this.npcEntranceIds = Set.copyOf(entranceIds(List.of(EntranceKind.NPC, EntranceKind.OBJECT_OR_NPC)));
		this.objectEntranceIds = Set.copyOf(entranceIds(List.of(EntranceKind.OBJECT, EntranceKind.OBJECT_OR_NPC)));
		this.respawnIds = idsOfRule(EntranceDefinition::getRespawnIds);
		this.despawnClearIds = idsOfRule(EntranceDefinition::getDespawnClearIds);
		this.despawnAliases = entrancesBy(EntranceDefinition::getDespawnId);
		this.endingNpcs = entrancesBy(EntranceDefinition::getEndingNpcId);
	}

	/**
	 * The table entrance an object or NPC with this ID is, where it was seen, or null. An entrance with a chunk
	 * rule must be in one of its chunks; one without must be in one of its regions; one matched from any region
	 * matches anywhere. When several share an ID, the first in table order that matches wins.
	 */
	public EntranceDefinition findEntrance(int id, WorldPoint location, EntranceKind kind)
	{
		List<AreaDefinition> candidates = byEntranceId.get(id);
		if (candidates == null) return null;
		int chunkId = Chunks.id(location);
		int regionId = location.getRegionID();
		for (AreaDefinition area : candidates)
		{
			EntranceDefinition entrance = area.getEntrance();
			if (entrance.getKind() != kind && entrance.getKind() != EntranceKind.OBJECT_OR_NPC) continue;
			if (entrance.isFromAnyRegion()) return entrance;
			if (entrance.getFoundInChunkIds() != null)
			{
				if (entrance.getFoundInChunkIds().contains(chunkId)) return entrance;
			}
			else
			{
				for (int allowedRegionId : area.getEntranceSearchRegionIds())
				{
					if (allowedRegionId == regionId) return entrance;
				}
			}
		}
		return null;
	}

	/** The table entry an entrance belongs to, or null for one made outside the table, such as a debug entrance. */
	public AreaDefinition owner(EntranceDefinition entrance)
	{
		return owners.get(entrance);
	}

	/** The boss or raid an entrance belongs to, or null for another entry's entrance or one outside the table. */
	public AreaDefinition encounterOf(EntranceDefinition entrance)
	{
		AreaDefinition owner = owner(entrance);
		return owner != null && owner.isEncounter() ? owner : null;
	}

	/** The IDs of every entrance in the table of these kinds, whichever accounts it is dangerous for. */
	public List<Integer> entranceIds(List<EntranceKind> kinds)
	{
		return entrances.stream()
			.filter(entrance -> kinds.contains(entrance.getKind()))
			.flatMap(entrance -> Arrays.stream(entrance.getEntranceIds()).boxed())
			.collect(Collectors.toList());
	}

	private Set<Integer> idsOfRule(Function<EntranceDefinition, Set<Integer>> rule)
	{
		return entrances.stream().flatMap(entrance -> rule.apply(entrance).stream()).collect(Collectors.toUnmodifiableSet());
	}

	private Map<Integer, EntranceDefinition> entrancesBy(ToIntFunction<EntranceDefinition> id)
	{
		Map<Integer, EntranceDefinition> found = new HashMap<>();
		for (EntranceDefinition entrance : entrances)
		{
			if (id.applyAsInt(entrance) != -1) found.put(id.applyAsInt(entrance), entrance);
		}
		return Map.copyOf(found);
	}

	private static Map<Integer, List<AreaDefinition>> byEntranceId(List<AreaDefinition> definitions)
	{
		Map<Integer, List<AreaDefinition>> candidates = new HashMap<>();
		for (AreaDefinition area : definitions)
		{
			if (area.getEntrance() == null) continue;
			for (int id : area.getEntrance().getEntranceIds())
			{
				candidates.computeIfAbsent(id, key -> new ArrayList<>()).add(area);
			}
		}
		candidates.replaceAll((id, regions) -> List.copyOf(regions));
		return Map.copyOf(candidates);
	}

	private static Map<EntranceDefinition, AreaDefinition> owners(List<AreaDefinition> definitions)
	{
		Map<EntranceDefinition, AreaDefinition> owners = new IdentityHashMap<>();
		for (AreaDefinition area : definitions)
		{
			if (area.getEntrance() != null) owners.put(area.getEntrance(), area);
		}
		return Collections.unmodifiableMap(owners);
	}
}
