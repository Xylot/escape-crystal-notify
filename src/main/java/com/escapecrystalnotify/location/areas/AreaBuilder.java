package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.escapecrystalnotify.util.Lists;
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
 * quest rules. Each method that takes a list adds to what earlier calls gave, so a long rule can be split over
 * several calls. The entry's entrance and safeguard are written beside it, not chained onto it; an entrance brings
 * its own regions and chunk rule for the area around it.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class AreaBuilder
{
	final String name;
	final AreaType type;
	AreaDeathType deathType = AreaDeathType.ALL_HARDCORE;
	int[] regionIds = new int[0];
	List<Integer> warnChunkIds;
	int[] excludedChunkIds = new int[0];
	/** The quest whose completion removes the area, or null for none. */
	Quest untilQuest;
	/** True where the escape crystal cannot teleport the player out. */
	boolean teleportDisabled;
	/** When the area counts as safe instead of dangerous, or null for never. */
	AreaSafeRule safeRule;
	EntranceDefinition entrance;
	SafeguardDefinition safeguard;
	/** The floor, scene floor and varbit rules; a floor rule without regions covers all of the area's own. */
	final PlaceConditions.Builder conditions = new PlaceConditions.Builder();
	/** True when the area is only dangerous inside an instance. */
	boolean onlyInInstance;
	/** The side panel icon, or -1 for none. */
	int icon = -1;
	/** The default crystal limit of a boss or raid, or -1 for the usual default. */
	int crystalLimit = -1;

	public static AreaBuilder boss(String name) { return new AreaBuilder(name, AreaType.BOSS); }
	public static AreaBuilder raid(String name) { return new AreaBuilder(name, AreaType.RAID); }
	public static AreaBuilder dungeon(String name) { return new AreaBuilder(name, AreaType.DUNGEON); }
	public static AreaBuilder minigame(String name) { return new AreaBuilder(name, AreaType.MINIGAME); }

	public AreaBuilder regions(int... regionIds)
	{
		this.regionIds = Lists.append(this.regionIds, regionIds);
		return this;
	}

	/** Being in the regions only counts in these chunks of them. */
	public AreaBuilder warnsInChunks(Integer... chunkIds)
	{
		this.warnChunkIds = Lists.append(this.warnChunkIds, chunkIds);
		return this;
	}

	/** These chunks of the regions never warn, such as a basement below them. */
	public AreaBuilder excludeChunks(int... chunkIds)
	{
		this.excludedChunkIds = Lists.append(this.excludedChunkIds, chunkIds);
		return this;
	}

	/**
	 * The player only counts as here on this floor, in these regions or, when none are given, all of the area's
	 * regions. Calls for different regions can give them different floors.
	 */
	public AreaBuilder onPlane(int plane, int... regionIds)
	{
		conditions.onPlane(plane, regionIds);
		return this;
	}

	/**
	 * The area only applies on these floors of the scene: the floor the game built an instance on, not the floor of
	 * the map it was copied from. Outside an instance the two are the same. This tells apart an instance that
	 * shares its region and floor with another area, such as Nightmare Zone's dreams and the King Black Dragon's
	 * lair.
	 */
	public AreaBuilder onInstancePlanes(int... planes)
	{
		conditions.onInstancePlanes(planes);
		return this;
	}

	/** The area only applies while this varbit has this value. Several calls must all match. */
	public AreaBuilder whenVarbit(int varbitId, int value)
	{
		conditions.whenVarbit(varbitId, value);
		return this;
	}

	/**
	 * The area is only dangerous inside an instance, as a boss fought in one while its region is otherwise safe.
	 * Outside an instance only its entrance warns.
	 */
	public AreaBuilder onlyInInstance()
	{
		this.onlyInInstance = true;
		return this;
	}

	/** Deaths here only cost group hardcore and Hardcore Main accounts their status. */
	public AreaBuilder groupHardcoreOnly()
	{
		this.deathType = AreaDeathType.GROUP_HARDCORE_ONLY;
		return this;
	}

	/**
	 * The area is only considered until this quest is completed. After that none of its rules apply, so its
	 * regions count only where another area covers them.
	 */
	public AreaBuilder untilQuestCompleted(Quest quest)
	{
		this.untilQuest = quest;
		return this;
	}

	/**
	 * The escape crystal cannot teleport the player out of here. Shows the teleport disabled warning, and the
	 * Teleport Disabled setting selects the area even with its own type's setting off. Its entrance warns that the
	 * crystal does not work there, and a boss or raid gets no crystal limit.
	 */
	public AreaBuilder teleportDisabled()
	{
		this.teleportDisabled = true;
		return this;
	}

	/**
	 * The area, its entrance's regions included, is safe: being here never warns, unless another area makes the
	 * place dangerous. It is safe whatever the settings select. {@link #safeWhileVarbits} and
	 * {@link #onlyWithSetting} narrow when; otherwise it is always safe.
	 */
	public AreaBuilder safe()
	{
		if (safeRule == null) safeRule = new AreaSafeRule();
		return this;
	}

	/**
	 * The area is only safe while every one of these varbits has its value, and dangerous otherwise. Read live,
	 * so the area warns again as soon as one of them changes.
	 */
	public AreaBuilder safeWhileVarbits(Map<Integer, Integer> varbitValues)
	{
		safe();
		safeRule.varbits(varbitValues);
		return this;
	}

	/** The area is only safe while this setting is on, and dangerous otherwise. */
	public AreaBuilder onlyWithSetting(Predicate<EscapeCrystalNotifyConfig> setting)
	{
		return onlyWithSetting(setting, config -> null);
	}

	/**
	 * The area is only safe while this setting is on, and dangerous otherwise. In a developer build the debug
	 * override, when it gives a value, decides whether the area is safe instead of the varbits.
	 */
	public AreaBuilder onlyWithSetting(Predicate<EscapeCrystalNotifyConfig> setting,
		Function<EscapeCrystalNotifyConfig, Boolean> debugOverride)
	{
		safe();
		safeRule.setting(setting, debugOverride);
		return this;
	}

	/** The item shown for this boss or raid in the side panel. */
	public AreaBuilder icon(int itemId)
	{
		this.icon = itemId;
		return this;
	}

	/** The crystal limit in seconds to warn above at this boss or raid, until the player chooses their own. */
	public AreaBuilder crystalLimit(int seconds)
	{
		this.crystalLimit = seconds;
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
