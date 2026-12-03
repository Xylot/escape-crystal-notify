package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.AccessLevel;
import lombok.Getter;
import net.runelite.api.Quest;
import net.runelite.api.gameval.ItemID;

/**
 * One area the plugin knows: its regions, death rule, entrance and side-panel details, checked and worked out
 * once from the {@link AreaBuilder} it is written with. Every area is listed in
 * {@link com.escapecrystalnotify.location.SupportedAreas}; lookups built across them are in {@link AreaIndex}.
 */
public final class AreaDefinition
{
	/** The area's name in {@code SupportedAreas}, also the key its maximum crystal setting is saved under. */
	@Getter
	private final String key;
	@Getter
	private final String name;
	@Getter
	private final AreaType type;
	/** The encounter's regions, then its entrance's. */
	@Getter
	private final int[] regionIds;
	/** The regions of the encounter itself, without its entrance's. */
	private final int[] encounterRegionIds;
	/** The chunks each region is limited to, for regions with a chunk rule. */
	private final Map<Integer, List<Integer>> chunkRules;
	/** Chunks of the encounter's regions that never warn. */
	@Getter(AccessLevel.PACKAGE)
	private final int[] excludedChunkIds;
	/** The regions where simply being there warns, rather than only at the entrance. */
	@Getter(AccessLevel.PACKAGE)
	private final Set<Integer> warningRegionIds;
	@Getter
	private final AreaDeathType deathType;
	@Getter
	private final EntranceDefinition entrance;
	@Getter
	private final Quest questNotCompleted;
	/** True where the escape crystal cannot teleport the player out. */
	@Getter
	private final boolean teleportDisabled;
	/** True when the entrance is tracked even where it does not warn; see {@link AreaBuilder#alwaysTrackEntrance}. */
	@Getter
	private final boolean entranceAlwaysTracked;
	/** When the area counts as safe although selected, or null for never; see {@link AreaBuilder#safeWhileVarbits}. */
	@Getter
	private final AreaSafeRule safeRule;
	/** The boss's logout safeguard, or null. */
	@Getter
	private final SafeguardDefinition safeguard;
	/** The side panel icon, or -1 for none. */
	private final int icon;
	/** The default maximum crystal setting of a boss or raid, or -1 for the usual default. */
	private final int warnThreshold;
	/** The floor the player must be on, or null for any. */
	@Getter(AccessLevel.PACKAGE)
	private final Integer plane;
	/** The regions the floor rule covers. */
	@Getter(AccessLevel.PACKAGE)
	private final int[] planeRegionIds;

	AreaDefinition(String key, AreaBuilder builder)
	{
		this.key = key;
		this.name = builder.name;
		this.type = builder.type;
		this.deathType = builder.deathType;
		this.questNotCompleted = builder.questNotCompleted;
		this.teleportDisabled = builder.teleportDisabled;
		this.entranceAlwaysTracked = builder.entranceAlwaysTracked;
		this.safeRule = builder.safeRule;
		if (builder.entranceAlwaysTracked && builder.entrance == null)
		{
			throw new IllegalStateException(builder.name + " always tracks its entrance but has none");
		}
		this.icon = builder.icon;
		this.warnThreshold = builder.warnThreshold;
		this.entrance = builder.entrance;
		this.safeguard = builder.safeguard;
		if (builder.safeguard != null)
		{
			// The six-hour warning is shown at the entrance, so a safeguarded boss needs one.
			if (builder.entrance == null) throw new IllegalStateException(builder.name + " has a safeguard but no entrance");
			builder.entrance.logoutBug();
			builder.safeguard.attach(this, builder.regionIds);
		}
		this.encounterRegionIds = builder.regionIds;
		this.plane = builder.plane;
		this.planeRegionIds = builder.planeRegionIds != null ? builder.planeRegionIds : builder.regionIds;
		for (int chunkId : builder.excludedChunkIds)
		{
			int regionId = ((chunkId >> 14) << 8) | ((chunkId & 2047) >> 3);
			if (Arrays.stream(builder.regionIds).noneMatch(id -> id == regionId))
			{
				throw new IllegalStateException(builder.name + " excludes chunk " + chunkId + " outside its regions");
			}
		}
		this.excludedChunkIds = builder.excludedChunkIds;

		int[] entranceRegionIds = builder.entrance != null ? builder.entrance.getRegionIds() : new int[0];
		for (int regionId : entranceRegionIds)
		{
			if (Arrays.stream(builder.regionIds).anyMatch(id -> id == regionId))
			{
				throw new IllegalStateException(builder.name + " lists region " + regionId + " for both the encounter and its entrance");
			}
		}
		Map<Integer, List<Integer>> chunkRules = new HashMap<>();
		Set<Integer> warningRegionIds = new HashSet<>();
		addArea(builder.regionIds, builder.warnChunkIds, true, chunkRules, warningRegionIds);
		if (builder.entrance != null)
		{
			addArea(entranceRegionIds, builder.entrance.getWarnChunkIds(), !builder.entrance.isSafe(),
				chunkRules, warningRegionIds);
		}
		this.regionIds = IntStream.concat(Arrays.stream(builder.regionIds), Arrays.stream(entranceRegionIds)).toArray();
		this.chunkRules = Map.copyOf(chunkRules);
		this.warningRegionIds = Set.copyOf(warningRegionIds);
	}

	/** Records one area's chunk rule, if it has one, and whether being in it warns. */
	private static void addArea(int[] regionIds, List<Integer> chunkIds, boolean warns,
		Map<Integer, List<Integer>> chunkRules, Set<Integer> warningRegionIds)
	{
		for (int regionId : regionIds)
		{
			if (chunkIds != null) chunkRules.put(regionId, chunkIds);
			if (warns) warningRegionIds.add(regionId);
		}
	}

	/** True when simply being in this region of the entry warns, rather than only at its entrance. */
	boolean warnsIn(int regionId)
	{
		return warningRegionIds.contains(regionId);
	}

	/** The chunks this region of the entry is limited to, or null when it has no chunk rule. */
	List<Integer> chunkRule(int regionId)
	{
		return chunkRules.get(regionId);
	}

	/** The encounter's regions and its entrance's. */
	public Set<Integer> getRegionIdSet()
	{
		return Arrays.stream(regionIds).boxed().collect(Collectors.toUnmodifiableSet());
	}

	/** Where the entrance is looked for: its own regions when it has them, otherwise the whole entry's. */
	public int[] getEntranceSearchRegionIds()
	{
		return entrance != null && entrance.getRegionIds().length > 0 ? entrance.getRegionIds() : regionIds;
	}

	/** The regions of the encounter itself, without its entrance's. */
	public Set<Integer> getEncounterRegionIdSet()
	{
		return Arrays.stream(encounterRegionIds).boxed().collect(Collectors.toUnmodifiableSet());
	}

	// ---- Bosses and raids, which the side panel lists with a maximum crystal setting each ----

	/** The maximum crystal setting of a boss or raid whose entry sets none, in seconds. */
	public static final int DEFAULT_MAXIMUM_SECONDS = 4;

	/** True for a boss or raid. */
	public boolean isEncounter()
	{
		return type == AreaType.BOSSES || type == AreaType.RAIDS;
	}

	/** The item shown for this boss or raid in the side panel, or the crystal when it has none. */
	public int getPanelIcon()
	{
		return isEncounter() && icon != -1 ? icon : ItemID.TOB_TELEPORT;
	}

	/** The maximum crystal setting in seconds, used until the player chooses their own. */
	public int getDefaultMaximumSeconds()
	{
		return warnThreshold != -1 ? warnThreshold : DEFAULT_MAXIMUM_SECONDS;
	}

	/**
	 * True when the player can choose this boss or raid's maximum: it has an entrance and the crystal works
	 * there. Others are listed without one.
	 */
	public boolean hasMaximumSetting()
	{
		return isEncounter() && entrance != null && !entrance.isEscapeCrystalDisabled();
	}

	@Override
	public String toString()
	{
		return key;
	}
}
