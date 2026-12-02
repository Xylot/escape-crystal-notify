package com.escapecrystalnotify.location.regions;

import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Quest;

/**
 * Builds one {@link RegionDefinition}; each entry of {@link com.escapecrystalnotify.location.SupportedAreas} is
 * written with one. Start from the factory for the region's type, then add only what differs from the defaults:
 * dangerous for every hardcore account, no entrance, and no chunk, floor or quest rules. An entrance brings its own regions and chunk rule for the area around it.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class RegionBuilder
{
	final String name;
	final RegionType type;
	RegionDeathType deathType = RegionDeathType.UNSAFE;
	int[] regionIds = new int[0];
	List<Integer> warnChunkIds;
	int[] excludedChunkIds = new int[0];
	Quest questNotCompleted;
	EntranceDefinition entrance;
	SafeguardDefinition safeguard;
	/** The floor the player must be on to count, or null for any floor. */
	Integer plane;
	/** The regions the floor rule covers, or null for all of them. */
	int[] planeRegionIds;
	/** The side panel icon, or -1 for none. */
	int icon = -1;
	/** The default maximum crystal setting of a boss or raid, or -1 for the usual default. */
	int warnThreshold = -1;

	public static RegionBuilder boss(String name) { return new RegionBuilder(name, RegionType.BOSSES); }
	public static RegionBuilder raid(String name) { return new RegionBuilder(name, RegionType.RAIDS); }
	public static RegionBuilder dungeon(String name) { return new RegionBuilder(name, RegionType.DUNGEONS); }
	public static RegionBuilder minigame(String name) { return new RegionBuilder(name, RegionType.MINIGAMES); }
	public static RegionBuilder teleportDisabled(String name) { return new RegionBuilder(name, RegionType.TELEPORT_DISABLED); }

	public RegionBuilder regions(int... regionIds)
	{
		this.regionIds = regionIds;
		return this;
	}

	/** Being in the regions only counts in these chunks of them. */
	public RegionBuilder warnsInChunks(Integer... chunkIds)
	{
		this.warnChunkIds = List.of(chunkIds);
		return this;
	}

	/** These chunks of the regions never warn, such as a basement below them. */
	public RegionBuilder excludeChunks(int... chunkIds)
	{
		this.excludedChunkIds = chunkIds;
		return this;
	}

	/** The player only counts as here on this floor, in these regions or, when none are given, all of them. */
	public RegionBuilder onPlane(int plane, int... regionIds)
	{
		this.plane = plane;
		this.planeRegionIds = regionIds.length == 0 ? null : regionIds;
		return this;
	}

	/** Deaths here only cost group hardcore and Hardcore Main accounts their status. */
	public RegionBuilder groupHardcoreOnly()
	{
		this.deathType = RegionDeathType.UNSAFE_HCGIM;
		return this;
	}

	/** The crystal only fails to teleport here until this quest is completed. */
	public RegionBuilder unlessQuestCompleted(Quest quest)
	{
		this.questNotCompleted = quest;
		return this;
	}

	/** The item shown for this boss or raid in the side panel. */
	public RegionBuilder icon(int itemId)
	{
		this.icon = itemId;
		return this;
	}

	/** The maximum crystal setting in seconds to warn above at this boss or raid, until the player chooses their own. */
	public RegionBuilder warnThreshold(int seconds)
	{
		this.warnThreshold = seconds;
		return this;
	}

	public RegionBuilder entrance(EntranceDefinition entrance)
	{
		this.entrance = entrance;
		return this;
	}

	/** The boss has a logout safeguard and six-hour warning, which also marks its entrance for the logout bug. */
	public RegionBuilder safeguard(SafeguardDefinition safeguard)
	{
		this.safeguard = safeguard;
		return this;
	}

	/** The finished definition, saved under this key. Called once per entry, by {@code SupportedAreas}. */
	public RegionDefinition build(String key)
	{
		return new RegionDefinition(key, this);
	}
}
