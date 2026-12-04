package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.runelite.api.Quest;

/**
 * The lookups built from {@link SupportedAreas}: the bosses and raids the side panel lists, the safeguards, the
 * quests that remove areas, and the areas covering each region, which {@link #match} combines for one place.
 * Entrance lookups are in {@link com.escapecrystalnotify.location.entrances.EntranceIndex}. Adding an area rule
 * means adding it to {@link AreaDefinition#partAt} or {@link AreaDefinition#resultAt}.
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

	/** The areas covering each region, their entrance's regions included, in table order. */
	private static final Map<Integer, List<AreaDefinition>> AREAS_BY_REGION = areasByRegion();
	/** The quests whose completion removes an area: the ones the account monitor watches. */
	public static final Set<Quest> AREA_QUESTS = SupportedAreas.definitions().stream()
		.map(AreaDefinition::getUntilQuest).filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());

	/**
	 * What the area table says about this place for this selection. Each area covering its region gives its own
	 * {@link AreaDefinition#resultAt result}, and the strongest wins: an area that makes the place dangerous
	 * outranks one that makes it safe, which outranks one where only an entrance warns. {@code safeNow} says
	 * whether a safe rule holds right now. Where entrances warn is worked out the same way with every area type
	 * switched on, as the area type settings only decide where being somewhere warns.
	 */
	public static PlaceMatch match(Place place, AreaSelection selection, Predicate<AreaSafeRule> safeNow)
	{
		List<AreaDefinition> areas = AREAS_BY_REGION.get(place.getRegionId());
		if (areas == null) return PlaceMatch.NONE;
		AreaResult result = AreaResult.NONE;
		AreaResult entranceResult = AreaResult.NONE;
		boolean teleportDisabled = false;
		boolean alwaysTracked = false;
		Map<AreaDefinition, AreaResult> each = new LinkedHashMap<>();
		for (AreaDefinition area : areas)
		{
			AreaResult own = area.resultAt(place, selection, safeNow);
			each.put(area, own);
			result = result.and(own);
			entranceResult = entranceResult.and(area.entranceResultAt(place, selection, safeNow));
			if (!selection.considers(area)) continue;
			if (area.isTeleportDisabled() && area.partAt(place) != null) teleportDisabled = true;
			if (area.isEntranceAlwaysTracked() && area.getEntranceRegionIdSet().contains(place.getRegionId())) alwaysTracked = true;
		}
		return new PlaceMatch(result, entranceResult, teleportDisabled, alwaysTracked, Collections.unmodifiableMap(each));
	}

	/**
	 * Every floor rule in the table, by region; where two areas give one region a floor, the later one. The plugin
	 * checks each area's own rules; this is for the differential suite's catalog and tests.
	 */
	public static Map<Integer, Integer> getRegionPlaneMap()
	{
		Map<Integer, Integer> planes = new HashMap<>();
		for (AreaDefinition area : SupportedAreas.definitions()) planes.putAll(area.getPlaneRules());
		return Map.copyOf(planes);
	}

	private static Map<Integer, List<AreaDefinition>> areasByRegion()
	{
		Map<Integer, List<AreaDefinition>> areas = new HashMap<>();
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			for (int regionId : area.getRegionIdSet()) areas.computeIfAbsent(regionId, k -> new ArrayList<>()).add(area);
		}
		areas.replaceAll((regionId, list) -> List.copyOf(list));
		return Map.copyOf(areas);
	}
}
