package com.escapecrystalnotify.location.regions;

import com.escapecrystalnotify.entrance.EntranceDefinition;
import java.util.List;
import net.runelite.api.Quest;

/**
 * Builds one {@link RegionDefinition} table entry. Start from the factory for the region's type, then add
 * only what differs from the defaults: dangerous for every hardcore account, no entrance, and no chunk,
 * floor or quest rules. An entrance brings its own regions and chunk rule for the area around it.
 */
final class RegionBuilder
{
	final String name;
	final RegionType type;
	RegionDeathType deathType = RegionDeathType.UNSAFE;
	int[] regionIds = new int[0];
	List<Integer> chunkIds;
	Quest questNotCompleted;
	EntranceDefinition entrance;
	/** The floor the player must be on to count, or -1 for any floor. */
	int plane = -1;
	/** The regions the floor rule covers, or null for all of them. */
	int[] planeRegionIds;
	/** The side panel icon, or -1 for none. */
	int icon = -1;
	/** The default warn threshold for a boss with no entrance, or -1 for the usual default. */
	int warnThreshold = -1;

	private RegionBuilder(String name, RegionType type)
	{
		this.name = name;
		this.type = type;
	}

	static RegionBuilder boss(String name) { return new RegionBuilder(name, RegionType.BOSSES); }
	static RegionBuilder raid(String name) { return new RegionBuilder(name, RegionType.RAIDS); }
	static RegionBuilder dungeon(String name) { return new RegionBuilder(name, RegionType.DUNGEONS); }
	static RegionBuilder minigame(String name) { return new RegionBuilder(name, RegionType.MINIGAMES); }
	static RegionBuilder teleportDisabled(String name) { return new RegionBuilder(name, RegionType.TELEPORT_DISABLED); }

	RegionBuilder regions(int... regionIds)
	{
		this.regionIds = regionIds;
		return this;
	}

	/** Only these chunks of the regions count. Not to be confused with an entrance's own chunks. */
	RegionBuilder chunks(Integer... chunkIds)
	{
		this.chunkIds = List.of(chunkIds);
		return this;
	}

	/** The player only counts as here on this floor, in these regions or, when none are given, all of them. */
	RegionBuilder onPlane(int plane, int... regionIds)
	{
		this.plane = plane;
		this.planeRegionIds = regionIds.length == 0 ? null : regionIds;
		return this;
	}

	/** Deaths here only cost group hardcore and Hardcore Main accounts their status. */
	RegionBuilder groupHardcoreOnly()
	{
		this.deathType = RegionDeathType.UNSAFE_HCGIM;
		return this;
	}

	/** The crystal only fails to teleport here until this quest is completed. */
	RegionBuilder unlessQuestCompleted(Quest quest)
	{
		this.questNotCompleted = quest;
		return this;
	}

	/** The item shown for this boss or raid in the side panel. */
	RegionBuilder icon(int itemId)
	{
		this.icon = itemId;
		return this;
	}

	/**
	 * The default maximum crystal setting for a boss or raid with no entrance. One with an entrance sets it on
	 * the entrance instead.
	 */
	RegionBuilder warnThreshold(int seconds)
	{
		this.warnThreshold = seconds;
		return this;
	}

	RegionBuilder entrance(EntranceDefinition entrance)
	{
		this.entrance = entrance;
		return this;
	}
}
