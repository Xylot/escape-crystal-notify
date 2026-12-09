package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.testing.Tiles;
import com.escapecrystalnotify.location.areas.AreaType;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;

/**
 * Somewhere the player can stand: a tile on the real map, whether it is reached as an instance, and a description,
 * written by hand, of the area that applies there. The description is what the expected results are worked out
 * from, so they do not repeat the area table they test; {@code PlacesTest} checks it still matches the table, and
 * {@link SyntheticAreas} builds made-up areas from the same descriptions.
 */
public final class Place
{
	/** When an area counts as safe instead of dangerous. */
	public enum SafeRule
	{
		/** Never. */
		NONE,
		/** Always, whatever the settings select. */
		ALWAYS,
		/** While the Western Provinces elite diary's free revive is unused. */
		WHILE_REVIVE_UNUSED,
		/** As {@link #WHILE_REVIVE_UNUSED}, and only with "Exclude Zulrah with elite diary" on, as Zulrah. */
		WHILE_REVIVE_UNUSED_WITH_SETTING
	}

	/** What an area is, as far as whether it warns goes. */
	public static final class Area
	{
		final String name;
		final AreaType type;
		boolean groupHardcoreOnly;
		boolean teleportDisabled;
		Quest quest;
		SafeRule safe = SafeRule.NONE;
		boolean onlyInInstance;
		/** It has an entrance: outside its instance, an area only dangerous in one then gives ENTRANCE, not NONE. */
		boolean hasEntrance;
		/** Its entrance's region only warns about the entrance. */
		boolean onlyEntranceWarns;

		Area(String name, AreaType type)
		{
			this.name = name;
			this.type = type;
		}

		static Area boss(String name) { return new Area(name, AreaType.BOSS); }
		static Area raid(String name) { return new Area(name, AreaType.RAID); }
		static Area dungeon(String name) { return new Area(name, AreaType.DUNGEON); }
		static Area minigame(String name) { return new Area(name, AreaType.MINIGAME); }
		static Area area(String name) { return new Area(name, AreaType.AREA); }

		Area groupHardcoreOnly() { groupHardcoreOnly = true; return this; }
		Area teleportDisabled() { teleportDisabled = true; return this; }
		Area untilQuest(Quest quest) { this.quest = quest; return this; }
		Area safe(SafeRule rule) { safe = rule; return this; }
		Area zulrahDiarySafe() { return safe(SafeRule.WHILE_REVIVE_UNUSED_WITH_SETTING); }
		Area onlyInInstance() { onlyInInstance = true; hasEntrance = true; return this; }
		Area withEntrance() { hasEntrance = true; return this; }
		Area onlyEntranceWarns() { onlyEntranceWarns = true; hasEntrance = true; return this; }

		@Override
		public String toString()
		{
			StringBuilder text = new StringBuilder(type.name().toLowerCase());
			if (groupHardcoreOnly) text.append(", group-hardcore-only");
			if (teleportDisabled) text.append(", teleport-disabled");
			if (quest != null) text.append(", until ").append(quest == Player.Quests.ARM ? "Arm" : quest.getName());
			if (safe != SafeRule.NONE) text.append(", safe ").append(safe.name().toLowerCase().replace('_', ' '));
			if (onlyInInstance) text.append(", only-in-instance");
			if (onlyEntranceWarns) text.append(", only-entrance-warns");
			else if (hasEntrance) text.append(", with entrance");
			return text.toString();
		}
	}

	final String name;
	final WorldPoint point;
	final boolean instanced;
	/** The area that applies here, or null for none. */
	final Area area;
	/** True where the place is in the area's entrance part rather than its own. */
	final boolean entrancePart;

	private Place(String name, WorldPoint point, boolean instanced, Area area, boolean entrancePart)
	{
		this.name = name;
		this.point = point;
		this.instanced = instanced;
		this.area = area;
		this.entrancePart = entrancePart;
	}

	/** The middle of this region, on the ground floor. */
	static Place region(String name, int regionId, Area area)
	{
		return new Place(name, Tiles.regionCentre(regionId), false, area, false);
	}

	/** The middle of this chunk, on the ground floor. */
	static Place chunk(String name, int chunkId, Area area)
	{
		return new Place(name, Tiles.inChunk(chunkId, 4, 4), false, area, false);
	}

	/** A tile this far east and north of this one, under another name. */
	Place shifted(String name, int dx, int dy)
	{
		return new Place(name, point.dx(dx).dy(dy), instanced, area, entrancePart);
	}

	/** The same spot on this floor. */
	Place onFloor(int plane)
	{
		return new Place(name + " (floor " + plane + ")", new WorldPoint(point.getX(), point.getY(), plane), instanced, area, entrancePart);
	}

	/** The same tile, reached as an instance. */
	Place instanced()
	{
		return new Place(name + " (instance)", point, true, area, entrancePart);
	}

	/** The same tile, in the area's entrance part. */
	Place entrancePart()
	{
		return new Place(name, point, instanced, area, true);
	}

	public int regionId()
	{
		return point.getRegionID();
	}

	@Override
	public String toString()
	{
		return name;
	}
}
