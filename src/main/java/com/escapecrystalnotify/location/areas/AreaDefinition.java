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
	/** The area's name in {@code SupportedAreas}, also the key its crystal limit is saved under. */
	@Getter
	private final String key;
	@Getter
	private final String name;
	@Getter
	private final AreaType type;
	/** The area's own regions, then its entrance's. */
	@Getter
	private final int[] regionIds;
	/** The area's own regions, without its entrance's. */
	private final int[] ownRegionIds;
	/** The chunks each region is limited to, for regions with a chunk rule. */
	private final Map<Integer, List<Integer>> chunkRules;
	/** Chunks of the area's own regions that never warn. */
	@Getter(AccessLevel.PACKAGE)
	private final int[] excludedChunkIds;
	/** The regions where simply being there warns, rather than only at the entrance. */
	@Getter(AccessLevel.PACKAGE)
	private final Set<Integer> warningRegionIds;
	@Getter
	private final AreaDeathType deathType;
	@Getter
	private final EntranceDefinition entrance;
	/** The quest whose completion removes the area, or null; see {@link AreaBuilder#untilQuestCompleted}. */
	@Getter
	private final Quest untilQuest;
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
	/** The default crystal limit of a boss or raid, or -1 for the usual default. */
	private final int crystalLimit;
	/** The floor the player must be on in each region with a floor rule. */
	@Getter(AccessLevel.PACKAGE)
	private final Map<Integer, Integer> planeRules;
	/** The floors of the scene where the area is safe for regular hardcore accounts, or null for all. */
	@Getter(AccessLevel.PACKAGE)
	private final int[] instancePlanes;

	AreaDefinition(String key, AreaBuilder builder)
	{
		this.key = key;
		this.name = builder.name;
		this.type = builder.type;
		this.deathType = builder.deathType;
		this.untilQuest = builder.untilQuest;
		if (builder.untilQuest != null) checkQuestAware(builder);
		this.teleportDisabled = builder.teleportDisabled;
		this.entranceAlwaysTracked = builder.entranceAlwaysTracked;
		this.safeRule = builder.safeRule;
		if (builder.entranceAlwaysTracked && builder.entrance == null)
		{
			throw new IllegalStateException(builder.name + " always tracks its entrance but has none");
		}
		this.icon = builder.icon;
		this.crystalLimit = builder.crystalLimit;
		this.entrance = builder.entrance;
		this.safeguard = builder.safeguard;
		if (builder.safeguard != null)
		{
			// The six-hour warning is shown at the entrance, so a safeguarded boss needs one.
			if (builder.entrance == null) throw new IllegalStateException(builder.name + " has a safeguard but no entrance");
			builder.entrance.logoutBug();
			builder.safeguard.attach(this, builder.regionIds);
		}
		this.ownRegionIds = builder.regionIds;
		Map<Integer, Integer> planeRules = new HashMap<>();
		for (AreaBuilder.PlaneRule rule : builder.planeRules)
		{
			int[] ruled = rule.getRegionIds().length > 0 ? rule.getRegionIds() : builder.regionIds;
			for (int regionId : ruled) planeRules.put(regionId, rule.getPlane());
		}
		this.planeRules = Map.copyOf(planeRules);
		if (builder.instancePlanes != null && builder.deathType != AreaDeathType.GROUP_HARDCORE_ONLY)
		{
			throw new IllegalStateException(builder.name + " has an instance floor rule but is not groupHardcoreOnly()");
		}
		this.instancePlanes = builder.instancePlanes;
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
				throw new IllegalStateException(builder.name + " lists region " + regionId + " for both the area and its entrance");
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

	/**
	 * An area removed by a quest may only use rules that are worked out per area, from the areas still
	 * considered. The others are fixed tables built once, which would keep the area after its quest.
	 */
	private static void checkQuestAware(AreaBuilder builder)
	{
		String unsupported = builder.entrance != null ? "an entrance"
			: builder.safeguard != null ? "a safeguard"
			: builder.safeRule != null ? "a safe rule"
			: builder.entranceAlwaysTracked ? "alwaysTrackEntrance()"
			: !builder.planeRules.isEmpty() ? "a plane rule"
			: builder.instancePlanes != null ? "an instance floor rule"
			: builder.excludedChunkIds.length > 0 ? "excluded chunks"
			: builder.deathType == AreaDeathType.GROUP_HARDCORE_ONLY ? "groupHardcoreOnly()"
			: null;
		if (unsupported != null)
		{
			throw new IllegalStateException(builder.name + " uses untilQuestCompleted() with " + unsupported
				+ ", which does not follow the quest yet");
		}
	}

	/** True while the area is considered: it has no quest, or its quest is not among these completed ones. */
	public boolean isConsidered(Set<Quest> completedQuests)
	{
		return untilQuest == null || !completedQuests.contains(untilQuest);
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

	/** The area's own regions and its entrance's. */
	public Set<Integer> getRegionIdSet()
	{
		return Arrays.stream(regionIds).boxed().collect(Collectors.toUnmodifiableSet());
	}

	/** Where the entrance is looked for: its own regions when it has them, otherwise the whole entry's. */
	public int[] getEntranceSearchRegionIds()
	{
		return entrance != null && entrance.getRegionIds().length > 0 ? entrance.getRegionIds() : regionIds;
	}

	/** The area's own regions, without its entrance's. */
	public Set<Integer> getOwnRegionIdSet()
	{
		return Arrays.stream(ownRegionIds).boxed().collect(Collectors.toUnmodifiableSet());
	}

	// ---- Bosses and raids, which the side panel lists with a crystal limit each ----

	/** The crystal limit of a boss or raid whose entry sets none, in seconds. */
	public static final int DEFAULT_LIMIT_SECONDS = 4;

	/** True for a boss or raid. */
	public boolean isEncounter()
	{
		return type == AreaType.BOSS || type == AreaType.RAID;
	}

	/** The item shown for this boss or raid in the side panel, or the crystal when it has none. */
	public int getPanelIcon()
	{
		return isEncounter() && icon != -1 ? icon : ItemID.TOB_TELEPORT;
	}

	/** The crystal limit in seconds, used until the player chooses their own. */
	public int getDefaultLimitSeconds()
	{
		return crystalLimit != -1 ? crystalLimit : DEFAULT_LIMIT_SECONDS;
	}

	/**
	 * True when the player can choose this boss or raid's crystal limit: it has an entrance and the crystal works
	 * there. Others are listed without one.
	 */
	public boolean hasCrystalLimit()
	{
		return isEncounter() && entrance != null && !entrance.isEscapeCrystalDisabled();
	}

	@Override
	public String toString()
	{
		return key;
	}
}
