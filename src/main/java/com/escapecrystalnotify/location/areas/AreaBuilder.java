package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Quest;

/**
 * Builds the area part of one {@link AreaDefinition}; each entry of
 * {@link com.escapecrystalnotify.location.SupportedAreas} starts with one. Start from the factory for the area's
 * type, then add only what differs from the defaults: dangerous for every hardcore account, and no chunk, floor or
 * quest rules. The entry's entrance and safeguard are written beside it, not chained onto it; an entrance brings
 * its own regions and chunk rule for the area around it.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class AreaBuilder
{
	final String name;
	final AreaType type;
	AreaDeathType deathType = AreaDeathType.UNSAFE;
	int[] regionIds = new int[0];
	List<Integer> warnChunkIds;
	int[] excludedChunkIds = new int[0];
	/** The quest whose completion removes the area, or null for none. */
	Quest untilQuest;
	/** True where the escape crystal cannot teleport the player out. */
	boolean teleportDisabled;
	/** True when the entrance is tracked even where it does not warn. */
	boolean entranceAlwaysTracked;
	/** When the area counts as safe although selected, or null for never. */
	AreaSafeRule safeRule;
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

	public static AreaBuilder boss(String name) { return new AreaBuilder(name, AreaType.BOSSES); }
	public static AreaBuilder raid(String name) { return new AreaBuilder(name, AreaType.RAIDS); }
	public static AreaBuilder dungeon(String name) { return new AreaBuilder(name, AreaType.DUNGEONS); }
	public static AreaBuilder minigame(String name) { return new AreaBuilder(name, AreaType.MINIGAMES); }

	public AreaBuilder regions(int... regionIds)
	{
		this.regionIds = regionIds;
		return this;
	}

	/** Being in the regions only counts in these chunks of them. */
	public AreaBuilder warnsInChunks(Integer... chunkIds)
	{
		this.warnChunkIds = List.of(chunkIds);
		return this;
	}

	/** These chunks of the regions never warn, such as a basement below them. */
	public AreaBuilder excludeChunks(int... chunkIds)
	{
		this.excludedChunkIds = chunkIds;
		return this;
	}

	/** The player only counts as here on this floor, in these regions or, when none are given, all of them. */
	public AreaBuilder onPlane(int plane, int... regionIds)
	{
		this.plane = plane;
		this.planeRegionIds = regionIds.length == 0 ? null : regionIds;
		return this;
	}

	/** Deaths here only cost group hardcore and Hardcore Main accounts their status. */
	public AreaBuilder groupHardcoreOnly()
	{
		this.deathType = AreaDeathType.UNSAFE_HCGIM;
		return this;
	}

	/**
	 * The area is only considered until this quest is completed. After that it is left out of every region
	 * lookup, so its regions count only where another area covers them.
	 */
	public AreaBuilder untilQuestCompleted(Quest quest)
	{
		this.untilQuest = quest;
		return this;
	}

	/**
	 * The escape crystal cannot teleport the player out of here. Shows the teleport disabled warning, and the
	 * Teleport Disabled setting selects the area even with its own type's setting off.
	 */
	public AreaBuilder teleportDisabled()
	{
		this.teleportDisabled = true;
		return this;
	}

	/**
	 * The entrance is tracked in its regions even where it does not warn, such as for an account type it does not
	 * warn for or with its area type switched off, so "Set crystal maximum" and the side panel still find it.
	 */
	public AreaBuilder alwaysTrackEntrance()
	{
		this.entranceAlwaysTracked = true;
		return this;
	}

	/**
	 * The area's regions, its entrance's included, count as safe while every one of these varbits has its value.
	 * Read live, so the area warns again as soon as one of them changes.
	 */
	public AreaBuilder safeWhileVarbits(Map<Integer, Integer> varbitValues)
	{
		this.safeRule = new AreaSafeRule(varbitValues);
		return this;
	}

	/** {@link #safeWhileVarbits} only makes the area safe while this setting is on. */
	public AreaBuilder onlyWithSetting(Predicate<EscapeCrystalNotifyConfig> setting)
	{
		return onlyWithSetting(setting, config -> null);
	}

	/**
	 * {@link #safeWhileVarbits} only makes the area safe while this setting is on. In a developer build the debug
	 * override, when it gives a value, decides whether the area is safe instead of the varbits.
	 */
	public AreaBuilder onlyWithSetting(Predicate<EscapeCrystalNotifyConfig> setting,
		Function<EscapeCrystalNotifyConfig, Boolean> debugOverride)
	{
		if (safeRule == null) throw new IllegalStateException(name + " has a safe setting but no safeWhileVarbits");
		safeRule.setting(setting, debugOverride);
		return this;
	}

	/** The item shown for this boss or raid in the side panel. */
	public AreaBuilder icon(int itemId)
	{
		this.icon = itemId;
		return this;
	}

	/** The maximum crystal setting in seconds to warn above at this boss or raid, until the player chooses their own. */
	public AreaBuilder warnThreshold(int seconds)
	{
		this.warnThreshold = seconds;
		return this;
	}

	/**
	 * The finished definition, saved under this key, entered through this entrance (or null for none) and with
	 * this logout safeguard (or null for none). Called once per entry, by {@code SupportedAreas}.
	 */
	public AreaDefinition build(String key, EntranceDefinition entrance, SafeguardDefinition safeguard)
	{
		this.entrance = entrance;
		this.safeguard = safeguard;
		return new AreaDefinition(key, this);
	}
}
