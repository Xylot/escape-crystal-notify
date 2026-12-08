package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaBuilder;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.areas.AreaType;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.scenario.Place.Area;
import com.escapecrystalnotify.scenario.Place.SafeRule;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.VarbitID;

/**
 * Made-up areas, built with the plugin's own {@link AreaBuilder} from a {@link Place.Area} description, so every
 * combination of area rules can be tested, not only the ones the real table happens to use.
 */
public final class SyntheticAreas
{
	/** The made-up area's own region, and its entrance's. Neither is the {@link Places#NOWHERE} the game starts in. */
	public static final int OWN_REGION = 10282;
	public static final int ENTRANCE_REGION = 10283;
	/** The first of a run of free regions, for tables of several made-up areas. */
	public static final int FIRST_SPARE_REGION = 10284;

	private static int nextEntranceId = 60000;

	private SyntheticAreas()
	{
	}

	/**
	 * Every kind of area: 5 types × group hardcore only or not × teleport disabled or not × removed by a quest or
	 * not × 4 safe rules × only dangerous in an instance or not × no entrance, an entrance, or an entrance whose
	 * region only warns about it. 960 kinds.
	 */
	public static List<Area> allKinds()
	{
		List<Area> kinds = new ArrayList<>();
		for (AreaType type : AreaType.values())
		for (boolean groupHardcoreOnly : new boolean[]{false, true})
		for (boolean teleportDisabled : new boolean[]{false, true})
		for (boolean quest : new boolean[]{false, true})
		for (SafeRule safe : SafeRule.values())
		for (boolean onlyInInstance : new boolean[]{false, true})
		for (int entrance = 0; entrance < 3; entrance++)
		{
			Area area = new Area("made-up " + (kinds.size() + 1), type);
			area.groupHardcoreOnly = groupHardcoreOnly;
			area.teleportDisabled = teleportDisabled;
			area.quest = quest ? Player.Quests.ARM : null;
			area.safe = safe;
			area.onlyInInstance = onlyInInstance;
			area.hasEntrance = entrance > 0;
			area.onlyEntranceWarns = entrance == 2;
			kinds.add(area);
		}
		return kinds;
	}

	/** The area as the plugin's table would hold it, covering these regions; the entrance's is unused without one. */
	public static AreaDefinition build(Area area, int ownRegion, int entranceRegion)
	{
		return build(area, ownRegion, entranceRegion, nextEntranceId(), e -> e);
	}

	/**
	 * As above, with the entrance an object of this ID, given any further rules by {@code entranceRules}: such as
	 * prioritized, the crystal not working past it, or a side that counts as already inside.
	 */
	public static AreaDefinition build(Area area, int ownRegion, int entranceRegion, int entranceId,
		java.util.function.UnaryOperator<EntranceDefinition> entranceRules)
	{
		AreaBuilder builder;
		switch (area.type)
		{
			case BOSS: builder = AreaBuilder.boss(area.name); break;
			case RAID: builder = AreaBuilder.raid(area.name); break;
			case DUNGEON: builder = AreaBuilder.dungeon(area.name); break;
			case AREA: builder = AreaBuilder.area(area.name); break;
			default: builder = AreaBuilder.minigame(area.name); break;
		}
		builder.regions(ownRegion);
		if (area.groupHardcoreOnly) builder.groupHardcoreOnly();
		if (area.teleportDisabled) builder.teleportDisabled();
		if (area.quest != null) builder.untilQuestCompleted(area.quest);
		if (area.onlyInInstance) builder.onlyInInstance();
		Map<Integer, Integer> reviveUnused = Map.of(VarbitID.WESTERN_DIARY_ELITE_COMPLETE, 1, VarbitID.ZULRAH_REVIVE, 0);
		switch (area.safe)
		{
			case ALWAYS: builder.safe(); break;
			case WHILE_REVIVE_UNUSED: builder.safeWhileVarbits(reviveUnused); break;
			case WHILE_REVIVE_UNUSED_WITH_SETTING:
				builder.safeWhileVarbits(reviveUnused).onlyWithSetting(EscapeCrystalNotifyConfig::excludeZulrahWithEliteDiary);
				break;
			default: break;
		}
		EntranceDefinition entrance = null;
		if (area.hasEntrance)
		{
			entrance = EntranceDefinition.object(entranceId).regions(entranceRegion);
			if (area.onlyEntranceWarns) entrance.onlyEntranceWarns();
			entrance = entranceRules.apply(entrance);
		}
		return builder.build(area.name, entrance, null);
	}

	/** A table holding only this area, in {@link #OWN_REGION} and, with an entrance, {@link #ENTRANCE_REGION}. */
	public static AreaTable table(Area area)
	{
		return new AreaTable(List.of(build(area, OWN_REGION, ENTRANCE_REGION)));
	}

	/** Where to stand in the made-up area of {@link #table}: its own region or its entrance's, in an instance or not. */
	public static Place place(Area area, boolean entrancePart, boolean instanced)
	{
		Place place = Place.region(area.name + (entrancePart ? " entrance" : ""), entrancePart ? ENTRANCE_REGION : OWN_REGION, area);
		if (entrancePart) place = place.entrancePart();
		return instanced ? place.instanced() : place;
	}

	private static synchronized int nextEntranceId()
	{
		return nextEntranceId++;
	}
}
