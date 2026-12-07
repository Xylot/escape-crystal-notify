package com.escapecrystalnotify.location.areas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Getter;
import net.runelite.api.Quest;

/**
 * The lookups built from one area table: the bosses and raids the side panel lists, the quests that remove areas,
 * and the areas covering each region, which {@link #match} combines for one place. Entrance lookups are in
 * {@link com.escapecrystalnotify.location.entrances.EntranceIndex}; both are held by
 * {@link com.escapecrystalnotify.location.AreaTable}. Adding an area rule means adding it to
 * {@link AreaDefinition#partAt} or {@link AreaDefinition#resultAt}.
 */
public final class AreaIndex
{
	/** Every area, in table order. */
	private final List<AreaDefinition> definitions;
	/** Every boss and raid, by name, as the side panel lists them. */
	@Getter
	private final List<AreaDefinition> encounters;
	/** The quests whose completion removes an area: the ones the account monitor watches. */
	@Getter
	private final Set<Quest> areaQuests;
	/** The areas covering each region, their entrance's regions included, in table order. */
	private final Map<Integer, List<AreaDefinition>> areasByRegion;

	public AreaIndex(List<AreaDefinition> definitions)
	{
		this.definitions = List.copyOf(definitions);
		this.encounters = definitions.stream().filter(AreaDefinition::isEncounter)
			.sorted(Comparator.comparing(AreaDefinition::getName)).collect(Collectors.toUnmodifiableList());
		this.areaQuests = definitions.stream().map(AreaDefinition::getUntilQuest).filter(Objects::nonNull)
			.collect(Collectors.toUnmodifiableSet());
		this.areasByRegion = areasByRegion(definitions);
	}

	/**
	 * What the area table says about this place for this selection. Each area covering its region gives its own
	 * {@link AreaDefinition#resultAt result}, and the strongest wins: an area that makes the place dangerous
	 * outranks one that makes it safe, which outranks one where only an entrance warns. {@code safeNow} says
	 * whether a safe rule holds right now, and {@code varbits} reads the varbits the area rules check. Where
	 * entrances warn is worked out the same way with every area type switched on, as the area type settings only
	 * decide where being somewhere warns.
	 */
	public PlaceMatch match(Place place, IntUnaryOperator varbits, AreaSelection selection, Predicate<AreaSafeRule> safeNow)
	{
		List<AreaDefinition> areas = areasByRegion.get(place.getRegionId());
		if (areas == null) return PlaceMatch.NONE;
		AreaResult result = AreaResult.NONE;
		AreaResult entranceResult = AreaResult.NONE;
		boolean teleportDisabled = false;
		Map<AreaDefinition, AreaResult> each = new LinkedHashMap<>();
		for (AreaDefinition area : areas)
		{
			AreaResult own = area.resultAt(place, varbits, selection, safeNow);
			each.put(area, own);
			result = result.and(own);
			entranceResult = entranceResult.and(area.entranceResultAt(place, varbits, selection, safeNow));
			if (!selection.considers(area)) continue;
			if (area.isTeleportDisabled() && area.partAt(place, varbits) != null) teleportDisabled = true;
		}
		return new PlaceMatch(result, entranceResult, teleportDisabled, Collections.unmodifiableMap(each));
	}

	/**
	 * Every floor rule in the table, by region; where two areas give one region a floor, the later one. The plugin
	 * checks each area's own rules; tests use the combined map to verify the supported table.
	 */
	public Map<Integer, Integer> getRegionPlaneMap()
	{
		Map<Integer, Integer> planes = new HashMap<>();
		for (AreaDefinition area : definitions) planes.putAll(area.getPlaneRules());
		return Map.copyOf(planes);
	}

	private static Map<Integer, List<AreaDefinition>> areasByRegion(List<AreaDefinition> definitions)
	{
		Map<Integer, List<AreaDefinition>> areas = new HashMap<>();
		for (AreaDefinition area : definitions)
		{
			for (int regionId : area.getRegionIdSet()) areas.computeIfAbsent(regionId, k -> new ArrayList<>()).add(area);
		}
		areas.replaceAll((regionId, list) -> List.copyOf(list));
		return Map.copyOf(areas);
	}
}
