package com.escapecrystalnotify.location.regions;

import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Quest;

/**
 * Builds the area part of one {@link RegionDefinition}; each entry of
 * {@link com.escapecrystalnotify.location.SupportedAreas} starts with one. Start from the factory for the region's
 * type, then add only what differs from the defaults: dangerous for every hardcore account, and no chunk, floor or
 * quest rules. The entry's entrance and safeguard are written beside it, not chained onto it; an entrance brings
 * its own regions and chunk rule for the area around it.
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
	/** True where the escape crystal cannot teleport the player out. */
	boolean teleportDisabled;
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

	/**
	 * The escape crystal cannot teleport the player out of here. Shows the teleport disabled warning, and the
	 * Teleport Disabled setting selects the area even with its own type's setting off.
	 */
	public RegionBuilder teleportDisabled()
	{
		this.teleportDisabled = true;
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

	/**
	 * The finished definition, saved under this key, entered through this entrance (or null for none) and with
	 * this logout safeguard (or null for none). Called once per entry, by {@code SupportedAreas}.
	 */
	public RegionDefinition build(String key, EntranceDefinition entrance, SafeguardDefinition safeguard)
	{
		this.entrance = entrance;
		this.safeguard = safeguard;
		return new RegionDefinition(key, this);
	}
}
