package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.location.areas.AreaType;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;

/**
 * Somewhere the player can stand: a tile on the real map, whether it is reached as an instance, and a description,
 * written by hand, of the area that applies there. The description is what the expected results are worked out
 * from, so they do not repeat the area table they test; {@code PlacesTest} checks it still matches the table.
 */
public final class Place
{
	/** What an area is, as far as whether it warns goes. */
	public static final class Area
	{
		final String name;
		final AreaType type;
		boolean groupHardcoreOnly;
		boolean teleportDisabled;
		Quest quest;
		/** Safe while the Western Provinces elite diary's free revive is unused, with its setting on. */
		boolean zulrahDiarySafe;
		boolean onlyInInstance;
		/** Its entrance's region only warns about the entrance. */
		boolean onlyEntranceWarns;

		private Area(String name, AreaType type)
		{
			this.name = name;
			this.type = type;
		}

		static Area boss(String name) { return new Area(name, AreaType.BOSS); }
		static Area raid(String name) { return new Area(name, AreaType.RAID); }
		static Area dungeon(String name) { return new Area(name, AreaType.DUNGEON); }
		static Area minigame(String name) { return new Area(name, AreaType.MINIGAME); }

		Area groupHardcoreOnly() { groupHardcoreOnly = true; return this; }
		Area teleportDisabled() { teleportDisabled = true; return this; }
		Area untilQuest(Quest quest) { this.quest = quest; return this; }
		Area zulrahDiarySafe() { zulrahDiarySafe = true; return this; }
		Area onlyInInstance() { onlyInInstance = true; return this; }
		Area onlyEntranceWarns() { onlyEntranceWarns = true; return this; }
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
		return new Place(name, new WorldPoint((regionId >> 8) * 64 + 32, (regionId & 0xFF) * 64 + 32, 0), false, area, false);
	}

	/** The middle of this chunk, on the ground floor. */
	static Place chunk(String name, int chunkId, Area area)
	{
		return new Place(name, new WorldPoint((chunkId >> 11) * 8 + 4, (chunkId & 0x7FF) * 8 + 4, 0), false, area, false);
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
