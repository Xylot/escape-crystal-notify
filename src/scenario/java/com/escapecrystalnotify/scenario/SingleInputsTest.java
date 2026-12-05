package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.scenario.Place.Area;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The inputs that only reach one rule, each tested once on its own instead of crossed with everything: where the
 * crystal is, the time-remaining threshold's format and the crystal's delay, input restarting the countdown, the
 * combat grace period, each area quest, and the session events. See docs/scenario-tests-plan.md, Part 4.
 */
public class SingleInputsTest
{
	static final AreaTable TABLE = SyntheticAreas.table(NotificationSendingTest.DANGEROUS);
	static final Place WARNS = NotificationSendingTest.WARNS;

	// ---- Where the crystal is ----

	/** Each place the crystal can be reads as with the player or not, active or not, left click or not. */
	@Test
	public void eachCrystalLocation() throws Exception
	{
		List<String> failures = new ArrayList<>();
		for (Crystal crystal : Crystal.NAMED)
		{
			Player player = Player.of(Account.HARDCORE).with(crystal);
			try (Game game = Game.start(player, Config.DEFAULTS, TABLE))
			{
				List<String> actual = game.arriveAndWait(WARNS, RealAreasTest.TICKS_AT_EACH_PLACE);
				List<String> expected = Rules.onArrival(player, Config.DEFAULTS, WARNS, RealAreasTest.TICKS_AT_EACH_PLACE);
				if (!actual.equals(expected)) failures.add(crystal + ": expected " + expected + ", got " + actual);
			}
		}
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}

	// ---- The time-remaining threshold ----

	/** A threshold of half the delay, the whole delay, and twice it, in ticks; entered in each format's own unit. */
	static List<Config> timeRemainingConfigs(int delayTicks)
	{
		List<Config> configs = new ArrayList<>();
		for (InactivityTimeFormat format : InactivityTimeFormat.values())
		{
			for (int ticks : new int[]{delayTicks / 2, delayTicks, delayTicks * 2})
			{
				int entered = format == InactivityTimeFormat.GAME_TICKS ? ticks : (int) Math.round(ticks * 0.6);
				configs.add(Config.DEFAULTS.timeRemaining(entered, format));
			}
		}
		return configs;
	}

	static final int[] DELAYS = {10, 100, 300};

	/**
	 * Each format × a 6 s, 60 s and 180 s delay × a threshold below, at and above it: the warning comes on the
	 * tick the time left falls to the threshold, once, naming the threshold as entered.
	 */
	@Test
	public void timeRemainingForEachFormatDelayAndThreshold() throws Exception
	{
		List<String> failures = new ArrayList<>();
		for (int delay : DELAYS)
		{
			Player player = Player.of(Account.HARDCORE).with(Crystal.ACTIVE.delay(delay));
			for (Config config : timeRemainingConfigs(delay))
			{
				int crossing = Rules.timeRemainingTick(player.crystal, config);
				try (Game game = Game.start(player, config, TABLE))
				{
					List<String> actual = game.arriveAndWait(WARNS, crossing + 3);
					List<String> expected = Rules.sent(true, player, config, crossing + 3);
					String message = game.sent().stream().filter(s -> s.notice == Notice.TIME_REMAINING).map(s -> s.message)
						.findFirst().orElse(null);
					if (!actual.equals(expected) || !Rules.timeRemainingMessage(config).equals(message))
					{
						failures.add(player.crystal + " | " + config + ": expected " + expected + " \"" + Rules.timeRemainingMessage(config)
							+ "\", got " + actual + " \"" + message + "\"");
					}
				}
			}
		}
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}

	/** Input sets the countdown back to the whole delay, so the warning comes again when it next falls to the threshold. */
	@Test
	public void inputRestartsTheCountdown() throws Exception
	{
		Player player = Player.of(Account.HARDCORE).with(Crystal.ACTIVE.delay(10));
		Config config = Config.DEFAULTS.timeRemaining(4, InactivityTimeFormat.GAME_TICKS);
		try (Game game = Game.start(player, config, TABLE))
		{
			game.loginAt(WARNS);
			int arrival = game.now();
			game.ticks(8).input().ticks(10);
			assertEquals(List.of("time-remaining@6", "time-remaining@15"), game.since(arrival));
		}
	}

	/** A warning waiting for combat is dropped by input, and not sent when combat starts before the countdown falls again. */
	@Test
	public void inputDropsAWarningWaitingForCombat() throws Exception
	{
		Player player = Player.of(Account.HARDCORE).with(Crystal.ACTIVE.delay(10)).with(Player.Combat.OUT_OF_COMBAT);
		Config config = Config.DEFAULTS.timeRemaining(4, InactivityTimeFormat.GAME_TICKS);
		try (Game game = Game.start(player, config, TABLE))
		{
			game.loginAt(WARNS);
			int arrival = game.now();
			game.ticks(8).input().tick().fight().ticks(8);
			assertEquals(List.of("time-remaining@15"), game.since(arrival));
		}
	}

	// ---- The combat grace period ----

	/** Each grace period in seconds, with gaps in ticks either side of its edge. */
	static final int[][] GRACES_AND_GAPS = {{0, 2}, {10, 15}, {10, 16}, {10, 17}, {10, 18}, {60, 99}, {60, 100}, {60, 101}, {60, 102}};

	/** Each notification is sent only while the seconds since combat, rounded, are within the grace period. */
	static List<String> expectedAfterGap(int grace, int gap)
	{
		List<String> expected = new ArrayList<>();
		boolean open = Math.round(gap * 0.6) <= grace;
		if (open) expected.add("missing@1");
		if (open && Math.round((gap + 1) * 0.6) <= grace) expected.add("inactive@2");
		return expected;
	}

	/**
	 * Leaving after combat and coming back this many ticks after it was last seen: each notification is sent only
	 * while the seconds since combat, rounded, are within the grace period. Each period is tested either side of
	 * its edge.
	 */
	@Test
	public void combatGracePeriodEdges() throws Exception
	{
		List<String> failures = new ArrayList<>();
		for (int[] each : GRACES_AND_GAPS)
		{
			int grace = each[0];
			int gap = each[1];
			try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS.grace(grace), TABLE))
			{
				game.loginAt(WARNS).ticks(2);
				int lastCombat = game.now();
				game.stopFighting().teleportTo(Places.NOWHERE).ticks(gap - 1).teleportTo(WARNS);
				int before = game.now();
				game.ticks(3);
				List<String> expected = expectedAfterGap(grace, gap);
				List<String> actual = game.since(before);
				if (!actual.equals(expected))
				{
					failures.add("grace " + grace + "s, back " + gap + " ticks after combat (last at tick " + lastCombat + "): expected "
						+ expected + ", got " + actual);
				}
			}
		}
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}

	// ---- Each area quest ----

	/** Two made-up areas, each removed by a different quest, for each of the four quest states. */
	@Test
	public void eachQuestRemovesOnlyItsOwnArea() throws Exception
	{
		int first = SyntheticAreas.FIRST_SPARE_REGION;
		Area untilArm = Area.boss("until Arm").untilQuest(Player.Quests.ARM);
		Area untilFinalDawn = Area.boss("until The Final Dawn").untilQuest(Player.Quests.FINAL_DAWN);
		AreaTable table = new AreaTable(List.of(SyntheticAreas.build(untilArm, first, first + 10),
			SyntheticAreas.build(untilFinalDawn, first + 1, first + 11)));
		List<Place> places = List.of(Place.region("until Arm", first, untilArm), Place.region("until The Final Dawn", first + 1, untilFinalDawn));
		List<String> failures = new ArrayList<>();
		for (Player.Quests quests : Player.Quests.values())
		{
			Player player = Player.HC_NO_CRYSTAL.with(quests);
			try (Game game = Game.start(player, Config.DEFAULTS, table))
			{
				for (Place place : places)
				{
					List<String> actual = game.arriveAndWait(place, RealAreasTest.TICKS_AT_EACH_PLACE);
					List<String> expected = Rules.onArrival(player, Config.DEFAULTS, place, RealAreasTest.TICKS_AT_EACH_PLACE);
					if (!actual.equals(expected)) failures.add(quests + " at " + place + ": expected " + expected + ", got " + actual);
				}
			}
		}
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}

	// ---- Session events ----

	/** Hopping worlds inside is the same account with the same crystal: nothing is sent again. */
	@Test
	public void hoppingInsideDoesNotNotifyAgain() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS, TABLE))
		{
			game.loginAt(WARNS).ticks(3);
			int hopped = game.now();
			game.hop().ticks(3);
			assertEquals(List.of(), game.since(hopped));
		}
	}

	/** Logging out and in inside counts as arriving. */
	@Test
	public void loggingInAgainInsideNotifiesAgain() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS, TABLE))
		{
			game.loginAt(WARNS).ticks(3);
			int again = game.now();
			game.logout().login().ticks(3);
			assertEquals(List.of("missing@1", "inactive@2"), game.since(again));
		}
	}

	/** The plugin heard nothing while off, so wherever the player is when it starts counts as just entered. */
	@Test
	public void restartingThePluginInsideNotifiesAgain() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS, TABLE))
		{
			game.loginAt(WARNS).ticks(3);
			int restarted = game.now();
			game.restartPlugin().ticks(3);
			assertEquals(List.of("missing@1", "inactive@2"), game.since(restarted));
		}
	}
}
