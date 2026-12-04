package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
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
	/** The entrance's regions, outside the area's own. */
	private final int[] entranceRegionIds;
	/** The only chunks of the area's own regions where it applies, or null for all of them. */
	private final Set<Integer> ownChunkIds;
	/** The only chunks of the entrance's regions where it applies, or null for all of them. */
	private final Set<Integer> entranceChunkIds;
	/** Chunks of the area's own regions where it never applies. */
	private final Set<Integer> excludedChunkIds;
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
	/** When the area counts as safe instead of dangerous, or null for never; see {@link AreaBuilder#safe}. */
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
	/** The floors of the scene where the area applies, or null for all. */
	private final Set<Integer> instancePlanes;

	AreaDefinition(String key, AreaBuilder builder)
	{
		this.key = key;
		this.name = builder.name;
		this.type = builder.type;
		this.deathType = builder.deathType;
		this.untilQuest = builder.untilQuest;
		this.teleportDisabled = builder.teleportDisabled;
		this.entranceAlwaysTracked = builder.entranceAlwaysTracked;
		this.safeRule = builder.safeRule;
		this.icon = builder.icon;
		this.crystalLimit = builder.crystalLimit;
		this.entrance = builder.entrance;
		this.safeguard = builder.safeguard;
		if (builder.safeguard != null)
		{
			// The six-hour warning is shown at the entrance; AreaTableTest checks a safeguarded boss has one.
			if (builder.entrance != null) builder.entrance.logoutBug();
			builder.safeguard.attach(this, builder.regionIds);
		}
		this.ownRegionIds = builder.regionIds;
		this.entranceRegionIds = builder.entrance != null ? builder.entrance.getRegionIds() : new int[0];
		this.regionIds = IntStream.concat(Arrays.stream(ownRegionIds), Arrays.stream(entranceRegionIds)).toArray();
		this.ownChunkIds = builder.warnChunkIds == null ? null : Set.copyOf(builder.warnChunkIds);
		this.entranceChunkIds = builder.entrance == null || builder.entrance.getWarnChunkIds() == null ? null
			: Set.copyOf(builder.entrance.getWarnChunkIds());
		this.excludedChunkIds = Arrays.stream(builder.excludedChunkIds).boxed().collect(Collectors.toUnmodifiableSet());
		Map<Integer, Integer> planeRules = new HashMap<>();
		for (AreaBuilder.PlaneRule rule : builder.planeRules)
		{
			int[] ruled = rule.getRegionIds().length > 0 ? rule.getRegionIds() : builder.regionIds;
			for (int regionId : ruled) planeRules.put(regionId, rule.getPlane());
		}
		this.planeRules = Map.copyOf(planeRules);
		this.instancePlanes = builder.instancePlanes == null ? null
			: Arrays.stream(builder.instancePlanes).boxed().collect(Collectors.toUnmodifiableSet());
	}

	/** True while the area is considered: it has no quest, or its quest is not among these completed ones. */
	public boolean isConsidered(Set<Quest> completedQuests)
	{
		return untilQuest == null || !completedQuests.contains(untilQuest);
	}

	/** Which part of an area a place is in. */
	enum Part { OWN, ENTRANCE }

	/**
	 * The part of the area the place is in with every one of its rules met: its region, chunk, floor and scene
	 * floor rules. Null when it is in neither.
	 */
	Part partAt(Place place)
	{
		if (instancePlanes != null && !instancePlanes.contains(place.getInstancePlane())) return null;
		Integer plane = planeRules.get(place.getRegionId());
		if (plane != null && plane != place.getPlane()) return null;
		int chunkId = place.getChunkId();
		if (contains(ownRegionIds, place.getRegionId()))
		{
			if (excludedChunkIds.contains(chunkId)) return null;
			return ownChunkIds == null || ownChunkIds.contains(chunkId) ? Part.OWN : null;
		}
		if (contains(entranceRegionIds, place.getRegionId()))
		{
			return entranceChunkIds == null || entranceChunkIds.contains(chunkId) ? Part.ENTRANCE : null;
		}
		return null;
	}

	/**
	 * What this area alone says about the place, for this selection, before any other area is considered:
	 * <ul>
	 * <li>{@link AreaResult#NONE} outside it, with any of its rules unmet, or once its quest is completed.</li>
	 * <li>{@link AreaResult#SAFE} while its safe rule holds, whatever the settings select; and for a
	 * group-hardcore-only area, for an account its deaths do not cost when the selection makes those safe.</li>
	 * <li>Otherwise nothing unless the settings select its type and it is dangerous for the account. Then
	 * {@link AreaResult#ENTRANCE} where only its entrance warns: in a lobby that does not warn, or outside an
	 * instanced boss's instance; and {@link AreaResult#DANGEROUS} everywhere else in it.</li>
	 * </ul>
	 */
	public AreaResult resultAt(Place place, AreaSelection selection, Predicate<AreaSafeRule> safeNow)
	{
		return resultAt(place, selection, safeNow, false);
	}

	/**
	 * As {@link #resultAt}, but as if every area type were switched on: where this area's entrances warn, which the
	 * area type settings do not change.
	 */
	public AreaResult entranceResultAt(Place place, AreaSelection selection, Predicate<AreaSafeRule> safeNow)
	{
		return resultAt(place, selection, safeNow, true);
	}

	private AreaResult resultAt(Place place, AreaSelection selection, Predicate<AreaSafeRule> safeNow, boolean everyType)
	{
		if (!selection.considers(this)) return AreaResult.NONE;
		Part part = partAt(place);
		if (part == null) return AreaResult.NONE;
		if (safeRule != null && safeNow.test(safeRule)) return AreaResult.SAFE;
		if (!deathType.countsFor(selection.getAccountType()))
		{
			return selection.isSafeForRegularHardcore() ? AreaResult.SAFE : AreaResult.NONE;
		}
		if (!everyType && !selection.selectsType(this)) return AreaResult.NONE;
		if (part == Part.ENTRANCE && entrance.isOnlyEntranceWarns()) return AreaResult.ENTRANCE;
		if (entrance != null && entrance.isBossInstanced() && !place.isInstanced()) return AreaResult.ENTRANCE;
		return AreaResult.DANGEROUS;
	}

	private static boolean contains(int[] ids, int id)
	{
		for (int each : ids) if (each == id) return true;
		return false;
	}

	/** The entrance's regions, outside the area's own. */
	public Set<Integer> getEntranceRegionIdSet()
	{
		return Arrays.stream(entranceRegionIds).boxed().collect(Collectors.toUnmodifiableSet());
	}

	/** Chunks of the area's own regions where it never applies. */
	Set<Integer> getExcludedChunkIds()
	{
		return excludedChunkIds;
	}

	/** The floors of the scene where the area applies, or null for all. */
	Set<Integer> getInstancePlanes()
	{
		return instancePlanes;
	}

	/** The only chunks of this region of the area where it applies, or null for all of them or outside it. */
	Set<Integer> chunkRule(int regionId)
	{
		if (contains(ownRegionIds, regionId)) return ownChunkIds;
		if (contains(entranceRegionIds, regionId)) return entranceChunkIds;
		return null;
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
