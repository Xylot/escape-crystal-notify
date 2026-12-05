package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.scenario.Place.Area;
import java.util.ArrayList;
import java.util.List;

/**
 * What the plugin should notify, worked out from the player, the settings and the hand-written description of the
 * place, never from the area table: so a mistake in the table or in the code that reads it shows up as a
 * difference. See docs/scenario-tests-plan.md, Part 2.
 */
public final class Oracle
{
	/** What the area table alone says about a place, strongest first when several apply. */
	public enum TableResult { NONE, ENTRANCE, SAFE, DANGEROUS }

	private Oracle()
	{
	}

	/**
	 * The notifications on arriving at the place, each with the tick it comes on, counted from the arrival:
	 * "missing@1, inactive@2". The missing, inactive and time-remaining notifications share one slot per tick, so
	 * a missing crystal's inactive notification follows a tick later.
	 */
	public static List<String> onArrival(Player player, Config config, Place place)
	{
		List<String> expected = new ArrayList<>();
		if (!accountEnabled(player, config) || !warns(player, config, place)) return expected;
		if (config.requireCombat && player.combat == Player.Combat.OUT_OF_COMBAT) return expected;
		Crystal crystal = player.crystal;
		boolean missing = !crystal.withPlayer && config.notifyMissing;
		boolean inactive = !crystal.active && config.notifyInactive;
		boolean leftClick = crystal.withPlayer && !crystal.leftClickTeleport && config.notifyLeftClick;
		if (missing) expected.add(Notice.MISSING + "@1");
		else if (inactive) expected.add(Notice.INACTIVE + "@1");
		if (leftClick) expected.add(Notice.LEFT_CLICK + "@1");
		if (missing && inactive) expected.add(Notice.INACTIVE + "@2");
		return expected;
	}

	/** False when the plugin is limited to hardcore accounts and this one is not. */
	public static boolean accountEnabled(Player player, Config config)
	{
		return !config.requireHardcore || player.account.isHardcore();
	}

	/** True where being here warns: the player's own region settings over what the table says. */
	public static boolean warns(Player player, Config config, Place place)
	{
		int region = place.regionId();
		if (config.excluded.contains(region)) return false;
		if (config.included.contains(region)) return true;
		TableResult table = table(player, config, place);
		if (table == TableResult.DANGEROUS) return true;
		if (table == TableResult.SAFE) return false;
		return config.everywhere;
	}

	/** What the area that applies at the place says, for this player and these settings. */
	public static TableResult table(Player player, Config config, Place place)
	{
		Area area = place.area;
		if (area == null) return TableResult.NONE;
		if (area.quest != null && player.quests == Player.Quests.ALL) return TableResult.NONE;
		if (area.zulrahDiarySafe && config.excludeZulrahWithDiary && player.diary == Player.Diary.ELITE_REVIVE_UNUSED)
		{
			return TableResult.SAFE;
		}
		if (area.groupHardcoreOnly && player.account.group() != Account.Group.GROUP_HARDCORE)
		{
			return config.groupHardcoreRegionsSafe ? TableResult.SAFE : TableResult.NONE;
		}
		if (!config.types.contains(area.type) && !(config.teleportDisabled && area.teleportDisabled)) return TableResult.NONE;
		if (place.entrancePart && area.onlyEntranceWarns) return TableResult.ENTRANCE;
		if (area.onlyInInstance && !place.instanced) return TableResult.ENTRANCE;
		return TableResult.DANGEROUS;
	}
}
