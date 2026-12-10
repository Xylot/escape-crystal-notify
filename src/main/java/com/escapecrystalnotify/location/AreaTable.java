package com.escapecrystalnotify.location;

import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.areas.AreaIndex;
import com.escapecrystalnotify.location.areas.PlaceConditions;
import com.escapecrystalnotify.location.entrances.EntranceIndex;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;

/**
 * The area table the plugin runs on: its areas, in table order, and the area and entrance lookups built from them.
 * The plugin is given {@link SupportedAreas}; tests can bind a table of their own, such as one made up to cover
 * every combination of area rules. Logout safeguards are the exception: their settings are generated per boss
 * in {@code SupportedAreas}, so {@link com.escapecrystalnotify.safeguard.SafeguardDefinition#all} always reads
 * that table.
 */
@Singleton
@Getter
public final class AreaTable
{
	/** Every area, in table order: where several match, the first wins. */
	private final List<AreaDefinition> definitions;
	private final AreaIndex areas;
	private final EntranceIndex entrances;
	/** Every varbit an area, entrance or safe rule checks, by ID, with the names of the areas that check it. */
	private final Map<Integer, Set<String>> trackedVarbits;
	/** Every item an area or entrance rule needs carried, by ID, with the names of the areas that need it. */
	private final Map<Integer, Set<String>> trackedItems;

	/** The supported areas, as the plugin runs. */
	@Inject
	public AreaTable()
	{
		this(SupportedAreas.definitions());
	}

	public AreaTable(List<AreaDefinition> definitions)
	{
		this.definitions = List.copyOf(definitions);
		this.areas = new AreaIndex(this.definitions);
		this.entrances = new EntranceIndex(this.definitions);
		Map<Integer, Set<String>> varbits = new TreeMap<>();
		Map<Integer, Set<String>> items = new TreeMap<>();
		for (AreaDefinition area : this.definitions)
		{
			track(area, area.getConditions(), varbits, items);
			if (area.getEntrance() != null) track(area, area.getEntrance().getConditions(), varbits, items);
			if (area.getSafeRule() != null) add(varbits, area.getSafeRule().getVarbits().keySet(), area);
		}
		this.trackedVarbits = Collections.unmodifiableMap(varbits);
		this.trackedItems = Collections.unmodifiableMap(items);
	}

	private static void track(AreaDefinition area, PlaceConditions conditions, Map<Integer, Set<String>> varbits,
		Map<Integer, Set<String>> items)
	{
		add(varbits, conditions.getVarbits().keySet(), area);
		add(items, conditions.getCarriedItems(), area);
	}

	private static void add(Map<Integer, Set<String>> tracked, Collection<Integer> ids, AreaDefinition area)
	{
		for (int id : ids) tracked.computeIfAbsent(id, key -> new LinkedHashSet<>()).add(area.getName());
	}

	/** The supported areas' table, shared by tests and tools that read it outside the plugin. */
	public static AreaTable supported()
	{
		return Supported.TABLE;
	}

	/** Built on first use, after {@link SupportedAreas} itself. */
	private static final class Supported
	{
		static final AreaTable TABLE = new AreaTable();
	}
}
