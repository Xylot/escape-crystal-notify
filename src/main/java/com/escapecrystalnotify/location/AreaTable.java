package com.escapecrystalnotify.location;

import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.areas.AreaIndex;
import com.escapecrystalnotify.location.entrances.EntranceIndex;
import java.util.List;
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
