package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.location.areas.AreaResult;
import com.escapecrystalnotify.scenario.Place.Area;
import java.util.ArrayList;
import java.util.List;

/**
 * What the plugin should do, written out from the spec rather than taken from the plugin, in the three steps the
 * plugin decides in (see docs/scenario-tests-plan.md, Part 4):
 * <ol>
 * <li>{@link #area}, {@link #strongest} and {@link #warns}: does being at this place warn?</li>
 * <li>{@link #accountEnabled}: is the plugin switched on for this account?</li>
 * <li>{@link #sent}: what gets sent, given only whether steps 1 and 2 both said yes.</li>
 * </ol>
 * Each step reads only its own inputs, which is what lets the tests cross each step's inputs fully on their own.
 */
public final class Rules
{
	private Rules()
	{
	}

	// ---- Step 1: does being here warn? ----

	/**
	 * What one area says about a place in it. Its rules are checked in this order, and the first that applies
	 * decides: its quest done, its safe rule, group hardcore only, its type switched off, only its entrance
	 * warning, only dangerous in an instance. {@code everyType} works out where its entrances warn, which the area
	 * type settings do not change.
	 */
	public static AreaResult area(Area area, boolean entrancePart, boolean instanced, Player player, Config config,
		boolean everyType)
	{
		if (area.quest != null && player.quests.done(area.quest)) return AreaResult.NONE;
		if (safeRuleHolds(area.safe, player, config)) return AreaResult.SAFE;
		if (area.groupHardcoreOnly && !player.account.atRiskInGroupHardcoreAreas())
		{
			return config.groupHardcoreRegionsSafe ? AreaResult.SAFE : AreaResult.NONE;
		}
		boolean selected = everyType || config.types.contains(area.type) || config.teleportDisabled && area.teleportDisabled;
		if (!selected) return AreaResult.NONE;
		if (entrancePart && area.onlyEntranceWarns) return AreaResult.ENTRANCE;
		if (area.onlyInInstance && !instanced) return area.hasEntrance ? AreaResult.ENTRANCE : AreaResult.NONE;
		return AreaResult.DANGEROUS;
	}

	public static boolean safeRuleHolds(Place.SafeRule rule, Player player, Config config)
	{
		switch (rule)
		{
			case ALWAYS: return true;
			case WHILE_REVIVE_UNUSED: return player.diary.reviveAvailable();
			case WHILE_REVIVE_UNUSED_WITH_SETTING: return config.excludeZulrahWithDiary && player.diary.reviveAvailable();
			default: return false;
		}
	}

	/** Where several areas apply, the strongest result: dangerous, then safe, then entrance, then none. */
	public static AreaResult strongest(AreaResult... results)
	{
		List<AreaResult> order = List.of(AreaResult.DANGEROUS, AreaResult.SAFE, AreaResult.ENTRANCE);
		for (AreaResult each : order)
		{
			for (AreaResult result : results) if (result == each) return each;
		}
		return AreaResult.NONE;
	}

	/** True when a teleport-disabled area still considered (its quest not done) applies at the place. */
	public static boolean teleportDisabledHere(Area area, Player player)
	{
		return area.teleportDisabled && !(area.quest != null && player.quests.done(area.quest));
	}

	/**
	 * The player's own settings over the table: an excluded region never warns, an included one always does,
	 * then dangerous warns, safe does not, and anything else warns only with Display Everywhere on.
	 */
	public static boolean warns(AreaResult table, int regionId, Config config)
	{
		if (config.excluded.contains(regionId)) return false;
		if (config.included.contains(regionId)) return true;
		if (table == AreaResult.DANGEROUS) return true;
		if (table == AreaResult.SAFE) return false;
		return config.everywhere;
	}

	/** What the area at a described place says, or NONE where there is none. */
	public static AreaResult table(Place place, Player player, Config config)
	{
		return place.area == null ? AreaResult.NONE : area(place.area, place.entrancePart, place.instanced, player, config, false);
	}

	public static boolean warns(Place place, Player player, Config config)
	{
		return warns(table(place, player, config), place.regionId(), config);
	}

	// ---- Step 2: is the plugin on for this account? ----

	public static boolean accountEnabled(Account account, Config config)
	{
		return !config.requireHardcore || account.isHardcore();
	}

	// ---- Step 3: what gets sent ----

	/**
	 * The notifications in the first {@code ticks} ticks after arriving, each as "notice@tick", counting the
	 * arrival tick as 1. {@code watching} is steps 1 and 2 together: the place warns and the account is on.
	 * <ul>
	 * <li>Nothing while combat is required and the player has not fought this session.</li>
	 * <li>Missing, inactive and time remaining share one slot a tick, in that order: each tick sends the first
	 * one raised and switched on. A raised one switched off stays raised and is never sent.</li>
	 * <li>Left click has its own slot, after the shared one.</li>
	 * </ul>
	 */
	public static List<String> sent(boolean watching, Player player, Config config, int ticks)
	{
		List<String> sent = new ArrayList<>();
		if (!watching) return sent;
		if (config.requireCombat && player.combat == Player.Combat.OUT_OF_COMBAT) return sent;
		Crystal crystal = player.crystal;
		boolean missing = !crystal.withPlayer();
		boolean inactive = !crystal.active;
		boolean leftClick = crystal.withPlayer() && !crystal.leftClickTeleport;
		int crossing = timeRemainingTick(crystal, config);
		boolean timeRemaining = false;
		for (int tick = 1; tick <= ticks; tick++)
		{
			if (tick == crossing) timeRemaining = true;
			if (missing && config.notifyMissing)
			{
				sent.add(Notice.MISSING + "@" + tick);
				missing = false;
			}
			else if (inactive && config.notifyInactive)
			{
				sent.add(Notice.INACTIVE + "@" + tick);
				inactive = false;
			}
			else if (timeRemaining && config.threshold != 0)
			{
				sent.add(Notice.TIME_REMAINING + "@" + tick);
				timeRemaining = false;
			}
			if (leftClick && config.notifyLeftClick)
			{
				sent.add(Notice.LEFT_CLICK + "@" + tick);
				leftClick = false;
			}
		}
		return sent;
	}

	/** Steps 1, 2 and 3 together, for a described place. */
	public static List<String> onArrival(Player player, Config config, Place place, int ticks)
	{
		return sent(accountEnabled(player.account, config) && warns(place, player, config), player, config, ticks);
	}

	/**
	 * The tick after arriving, counting the arrival as 1, on which the time left before the crystal teleports
	 * first falls to the threshold, with no input since logging in; or -1 when its inactivity teleport is not
	 * running. The server counts one idle tick per tick, so on tick k the time left is the delay less k.
	 */
	public static int timeRemainingTick(Crystal crystal, Config config)
	{
		if (!crystal.withPlayer() || !crystal.active) return -1;
		return Math.max(1, crystal.delayTicks - thresholdTicks(config));
	}

	/** The threshold in ticks: as entered for the ticks format, otherwise seconds rounded to the nearest tick. */
	public static int thresholdTicks(Config config)
	{
		return config.timeFormat == InactivityTimeFormat.GAME_TICKS ? config.threshold : (int) Math.round(config.threshold / 0.6);
	}

	/** The time-remaining notification's text: the threshold as entered, in ticks or seconds. */
	public static String timeRemainingMessage(Config config)
	{
		String unit = config.timeFormat == InactivityTimeFormat.GAME_TICKS ? "ticks" : "seconds";
		return "Your escape crystal will teleport you in " + config.threshold + " " + unit + "!";
	}
}
