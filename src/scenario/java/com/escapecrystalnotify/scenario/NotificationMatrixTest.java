package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.location.areas.AreaType;
import com.escapecrystalnotify.scenario.Player.Combat;
import com.escapecrystalnotify.scenario.Player.Diary;
import com.escapecrystalnotify.scenario.Player.Quests;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import static org.junit.Assert.assertTrue;

/**
 * Every player and settings profile, arriving at every place in {@link Places}, notified as {@link Oracle} says.
 * One test per player and settings pair: its session logs in afresh at each place, so nothing carries over from
 * the last, and waits three ticks. The sessions play in parallel before the first test reports.
 */
@RunWith(Parameterized.class)
public class NotificationMatrixTest
{
	/** Ticks waited at each place: a missing crystal's two notifications take two. */
	private static final int TICKS_AT_EACH_PLACE = 3;

	/** Quest and diary progress together: each value changes only Emissary Enforcer or Zulrah. */
	private static final List<Player> PROGRESS = List.of(
		Player.of(Account.REGULAR),
		Player.of(Account.REGULAR).with(Quests.ALL).with(Diary.ELITE_REVIVE_UNUSED),
		Player.of(Account.REGULAR).with(Diary.ELITE_REVIVE_USED));

	private static final List<Config> CONFIGS = List.of(
		Config.DEFAULTS.allowNonHardcore(),
		Config.DEFAULTS.without(AreaType.BOSS),
		Config.DEFAULTS.without(AreaType.RAID),
		Config.DEFAULTS.without(AreaType.DUNGEON),
		Config.DEFAULTS.without(AreaType.MINIGAME),
		Config.DEFAULTS.withoutTeleportDisabled(),
		Config.DEFAULTS.withoutAnyType(),
		Config.DEFAULTS.withoutAnyType().withoutTeleportDisabled(),
		Config.DEFAULTS.groupHardcoreRegionsNeutral(),
		Config.DEFAULTS.everywhere(),
		Config.DEFAULTS.groupHardcoreRegionsNeutral().everywhere(),
		Config.DEFAULTS.allowNonHardcore().everywhere(),
		Config.DEFAULTS.exclude(Places.CERBERUS),
		Config.DEFAULTS.exclude(Places.FIGHT_CAVES).everywhere(),
		Config.DEFAULTS.include(Places.NOWHERE),
		Config.DEFAULTS.include(Places.ZULRAH),
		Config.DEFAULTS.exclude(Places.NOWHERE).include(Places.NOWHERE).everywhere(),
		Config.DEFAULTS.zulrahAlwaysDangerous());

	private static final List<Config> NOTIFY_CONFIGS = List.of(
		Config.DEFAULTS.withoutNotify(Notice.MISSING),
		Config.DEFAULTS.withoutNotify(Notice.INACTIVE),
		Config.DEFAULTS.withoutNotify(Notice.LEFT_CLICK));

	private static final Map<String, Future<List<String>>> RESULTS = new ConcurrentHashMap<>();
	private static ExecutorService pool;

	private final Player player;
	private final Config config;

	public NotificationMatrixTest(String name, Player player, Config config)
	{
		this.player = player;
		this.config = config;
	}

	@Parameterized.Parameters(name = "{0}")
	public static Collection<Object[]> cases()
	{
		List<Object[]> cases = new ArrayList<>();
		for (Account account : Account.values())
		{
			for (Player progress : PROGRESS)
			{
				Player base = progress.with(Combat.IN_COMBAT);
				for (Crystal crystal : Crystal.values()) add(cases, as(base, account).with(crystal), Config.DEFAULTS);
				for (Config config : CONFIGS) add(cases, as(base, account).with(Crystal.MISSING), config);
			}
			for (Config config : NOTIFY_CONFIGS)
			{
				for (Crystal crystal : Crystal.values()) add(cases, Player.of(account).with(crystal), config);
			}
			Player resting = Player.of(account).with(Crystal.MISSING).with(Combat.OUT_OF_COMBAT);
			add(cases, resting, Config.DEFAULTS);
			add(cases, resting, Config.DEFAULTS.noCombatRequired());
		}
		start(cases);
		return cases;
	}

	@Test
	public void eachPlaceNotifiesAsExpected() throws Exception
	{
		List<String> mismatches = RESULTS.get(key(player, config)).get();
		assertTrue(mismatches.size() + " place(s) differ:\n  " + String.join("\n  ", mismatches), mismatches.isEmpty());
	}

	/** Plays one player and settings pair through every place; returns each place whose notifications differ. */
	static List<String> play(Player player, Config config) throws Exception
	{
		List<String> mismatches = new ArrayList<>();
		try (Game game = Game.start(player, config))
		{
			for (Place place : Places.ALL)
			{
				game.loginAt(place);
				int arrival = game.now();
				game.ticks(TICKS_AT_EACH_PLACE);
				List<String> actual = game.sent().stream().filter(s -> s.tick > arrival)
					.map(s -> s.notice + "@" + (s.tick - arrival)).collect(Collectors.toList());
				List<String> expected = Oracle.onArrival(player, config, place);
				if (!actual.equals(expected))
				{
					mismatches.add(place + ": expected " + expected + ", got " + actual
						+ " (table " + Oracle.table(player, config, place) + ")");
				}
			}
		}
		return mismatches;
	}

	private static Player as(Player progress, Account account)
	{
		Player player = Player.of(account).with(progress.quests).with(progress.diary).with(progress.combat);
		return player.with(progress.crystal);
	}

	private static void add(List<Object[]> cases, Player player, Config config)
	{
		cases.add(new Object[]{key(player, config), player, config});
	}

	private static String key(Player player, Config config)
	{
		return player + " | " + config;
	}

	/** Plays every case on a thread pool, so the tests only wait for their own. */
	private static synchronized void start(List<Object[]> cases)
	{
		if (pool != null) return;
		pool = Executors.newFixedThreadPool(Math.max(1, Runtime.getRuntime().availableProcessors()), runnable ->
		{
			Thread thread = new Thread(runnable, "scenario");
			thread.setDaemon(true);
			return thread;
		});
		for (Object[] each : cases)
		{
			Player player = (Player) each[1];
			Config config = (Config) each[2];
			RESULTS.computeIfAbsent((String) each[0], key -> pool.submit(() -> play(player, config)));
		}
		pool.shutdown();
	}
}
