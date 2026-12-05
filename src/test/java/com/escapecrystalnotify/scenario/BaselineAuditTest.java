package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.differential.PluginVersion;
import com.escapecrystalnotify.location.areas.AreaType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Plays the scenario tests' real-place scenarios through master's build and through this one, with the same steps,
 * and compares both with {@link Rules}. Master was written before {@code Rules}, so it is an independent check of
 * the expectations: where master differs, either the behaviour was changed on purpose since master or {@code Rules}
 * is wrong. Where this build differs, the audit's own steps are at fault, as the scenario tests already hold this
 * build to {@code Rules}.
 * <p>
 * Players arrive by teleporting from {@link #OUT}, as master only warned on entering a region, not on logging in
 * inside one. Run with {@code ./gradlew scenarioBaselineAudit}; it writes build/reports/scenarios/baseline-audit.md
 * and fails on nothing, as the differences are for reading. Skipped without a baseline build.
 */
public class BaselineAuditTest
{
	private static final int TICKS = 3;

	/**
	 * Where the player steps out between places: a region in no area, on every audited profile's exclude list, so
	 * it never warns, even with Display Everywhere on, and arriving anywhere from it counts as entering.
	 */
	static final Place OUT = Place.region("stepping-out spot", 10290, null);

	private static PluginVersion baseline;
	/** Each group's differences by pattern, with how often each came up and one example. */
	private static final Map<String, Map<String, Finding>> FINDINGS = new ConcurrentHashMap<>();
	private static final Map<String, AtomicInteger> PLAYED = new ConcurrentHashMap<>();

	static final class Finding
	{
		final AtomicInteger count = new AtomicInteger();
		/** The first example in sort order, so the report is the same on every run although cases play in parallel. */
		private String example;

		synchronized void offer(String candidate)
		{
			if (example == null || candidate.compareTo(example) < 0) example = candidate;
		}

		synchronized String example()
		{
			return example;
		}
	}

	@BeforeClass
	public static void loadBaseline()
	{
		baseline = PluginVersion.baseline();
		Assume.assumeNotNull(baseline);
	}

	@AfterClass
	public static void writeReport() throws IOException
	{
		if (baseline == null) return;
		String name = baseline.name();
		StringBuilder report = new StringBuilder("# Scenario expectations against " + name + "\n\n"
			+ "Each scenario is played through " + name + " and this build with the same steps. Each line gives what Rules expects,\n"
			+ "what this build sent and what " + name + " sent. The combat grace period is not audited: " + name + " timed combat on\n"
			+ "the wall clock, which the fake game does not move.\n\n"
			+ "Where only " + name + " differs, check the change against the intended ones: src/test/resources/com/escapecrystalnotify/differential/expected-differences.txt,\n"
			+ "and the include list beating the table's safe rules (docs/scenario-tests-plan.md, Part 4).\n\n");
		for (String group : new TreeMap<>(PLAYED).keySet())
		{
			Map<String, Finding> found = FINDINGS.getOrDefault(group, Map.of());
			int differing = found.values().stream().mapToInt(f -> f.count.get()).sum();
			report.append("## ").append(group).append(": ").append(differing).append(" of ").append(PLAYED.get(group)).append(" differ\n\n");
			for (Map.Entry<String, Finding> each : new TreeMap<>(found).entrySet())
			{
				report.append("- **").append(each.getValue().count).append(" ×** ").append(each.getKey()).append("\n  e.g. ")
					.append(each.getValue().example()).append("\n");
			}
			report.append("\n");
		}
		Path out = Paths.get("build", "reports", "scenarios", "baseline-audit.md");
		Files.createDirectories(out.getParent());
		Files.writeString(out, report);
	}

	/** Every account type, quest and diary state at every real place, across the settings step 1 reads. */
	@Test
	public void whereItWarns() throws Exception
	{
		List<EnumSet<AreaType>> typeSets = new ArrayList<>();
		typeSets.add(EnumSet.allOf(AreaType.class));
		typeSets.add(EnumSet.noneOf(AreaType.class));
		for (AreaType off : AreaType.values())
		{
			EnumSet<AreaType> types = EnumSet.allOf(AreaType.class);
			types.remove(off);
			typeSets.add(types);
		}
		List<NotificationSendingTest.Case> cases = new ArrayList<>();
		for (Account account : List.of(Account.REGULAR, Account.HARDCORE, Account.GROUP_HARDCORE, Account.HARDCORE_MAIN))
		for (Player.Quests quests : Player.Quests.values())
		for (Player.Diary diary : Player.Diary.values())
		for (EnumSet<AreaType> types : typeSets)
		for (int flags = 0; flags < 32; flags++)
		{
			int f = flags;
			Player player = Player.of(account).with(Crystal.MISSING).with(quests).with(diary);
			Config config = Config.DEFAULTS.with("types " + types + ", TD " + ((f & 1) != 0) + ", GH-safe " + ((f & 2) != 0)
				+ ", Zulrah setting " + ((f & 4) != 0) + ", everywhere " + ((f & 8) != 0) + ", hardcore only " + ((f & 16) != 0), c ->
			{
				c.types = EnumSet.noneOf(AreaType.class);
				c.types.addAll(types);
				c.teleportDisabled = (f & 1) != 0;
				c.groupHardcoreRegionsSafe = (f & 2) != 0;
				c.excludeZulrahWithDiary = (f & 4) != 0;
				c.everywhere = (f & 8) != 0;
				c.requireHardcore = (f & 16) != 0;
			});
			cases.add(new NotificationSendingTest.Case(player, config));
		}
		play("1 where it warns", cases, Places.ALL);
	}

	/** The exclude and include lists and Display Everywhere at places the table gives each result. */
	@Test
	public void regionLists() throws Exception
	{
		List<Place> places = List.of(Places.CERBERUS, Places.FIGHT_CAVES, Places.WINTERTODT_DOOR, Places.ZULRAH, Places.NOWHERE);
		List<NotificationSendingTest.Case> cases = new ArrayList<>();
		for (Place place : places)
		for (PlayerSettingsTest.Lists lists : PlayerSettingsTest.Lists.values())
		for (boolean everywhere : new boolean[]{false, true})
		{
			Config config = Config.DEFAULTS;
			if (lists == PlayerSettingsTest.Lists.EXCLUDED || lists == PlayerSettingsTest.Lists.BOTH) config = config.exclude(place);
			if (lists == PlayerSettingsTest.Lists.INCLUDED || lists == PlayerSettingsTest.Lists.BOTH) config = config.include(place);
			if (everywhere) config = config.everywhere();
			cases.add(new NotificationSendingTest.Case(Player.HC_NO_CRYSTAL.with(Player.Diary.ELITE_REVIVE_UNUSED), config));
		}
		play("1 region lists", cases, places);
	}

	@Test
	public void accounts() throws Exception
	{
		play("2 accounts", AccountsTest.cases(), List.of(Places.CERBERUS, Places.FIGHT_CAVES, Places.NOWHERE));
	}

	/** Everything that decides what is sent, at Cerberus and somewhere no area applies. */
	@Test
	public void whatIsSent() throws Exception
	{
		play("3 what is sent", NotificationSendingTest.cases(), List.of(Places.CERBERUS, Places.NOWHERE));
	}

	@Test
	public void crystalLocations() throws Exception
	{
		List<NotificationSendingTest.Case> cases = new ArrayList<>();
		for (Crystal crystal : Crystal.NAMED) cases.add(new NotificationSendingTest.Case(Player.of(Account.HARDCORE).with(crystal), Config.DEFAULTS));
		play("single crystal locations", cases, List.of(Places.CERBERUS));
	}

	/** Each format, delay and threshold, arriving by logging in, as in {@link SingleInputsTest}; the message too. */
	@Test
	public void timeRemaining() throws Exception
	{
		String group = "single time remaining";
		PLAYED.computeIfAbsent(group, k -> new AtomicInteger());
		for (int delay : SingleInputsTest.DELAYS)
		{
			Player player = Player.of(Account.HARDCORE).with(Crystal.ACTIVE.delay(delay));
			for (Config config : SingleInputsTest.timeRemainingConfigs(delay))
			{
				int ticks = Rules.timeRemainingTick(player.crystal, config) + 3;
				String expected = Rules.sent(true, player, config, ticks).stream().filter(s -> s.startsWith("time"))
					.collect(Collectors.toList()) + " \"" + Rules.timeRemainingMessage(config) + "\"";
				String current = timeRemaining(PluginVersion.current(), player, config, ticks);
				String master = timeRemaining(baseline, player, config, ticks);
				PLAYED.get(group).incrementAndGet();
				if (!expected.equals(current) || !expected.equals(master))
				{
					record(group, config.timeFormat.name().toLowerCase() + ", delay " + delay + ": expected " + expected + "; this build "
						+ current + "; " + baseline.name() + " " + master, player.crystal + " | " + config);
				}
			}
		}
	}

	// ---- Plumbing ----

	private static String timeRemaining(PluginVersion version, Player player, Config config, int ticks) throws Exception
	{
		try (Game game = Game.start(version, player, config, null))
		{
			List<String> sent = game.arriveAndWait(Places.CERBERUS, ticks);
			String message = game.sent().stream().filter(s -> s.notice == Notice.TIME_REMAINING).map(s -> s.message)
				.findFirst().orElse("none");
			return sent.stream().filter(s -> s.startsWith("time")).collect(Collectors.toList()) + " \"" + message + "\"";
		}
	}

	private static void play(String group, List<NotificationSendingTest.Case> cases, List<Place> places) throws Exception
	{
		PLAYED.computeIfAbsent(group, k -> new AtomicInteger());
		List<String> errors = Parallel.run(cases, each ->
		{
			Config config = each.config.with("step out at " + OUT.regionId(), c -> c.excluded.add(OUT.regionId()));
			List<List<String>> current = visit(PluginVersion.current(), each.player, config, places);
			List<List<String>> master = visit(baseline, each.player, config, places);
			for (int i = 0; i < places.size(); i++)
			{
				Place place = places.get(i);
				List<String> expected = Rules.onArrival(each.player, config, place, TICKS);
				PLAYED.get(group).incrementAndGet();
				if (!expected.equals(current.get(i)) || !expected.equals(master.get(i)))
				{
					record(group, place + " (table " + Rules.table(place, each.player, config) + "): expected " + expected + "; this build "
						+ current.get(i) + "; " + baseline.name() + " " + master.get(i), each.toString());
				}
			}
			return List.of();
		});
		for (String error : errors) record(group, "threw", error);
	}

	/** Logs in at the stepping-out spot, then visits each place from it; returns what was sent at each. */
	private static List<List<String>> visit(PluginVersion version, Player player, Config config, List<Place> places) throws Exception
	{
		List<List<String>> sent = new ArrayList<>();
		try (Game game = Game.start(version, player, config, null))
		{
			game.loginAt(OUT).tick();
			for (Place place : places)
			{
				game.teleportTo(OUT).tick();
				int before = game.now();
				game.teleportTo(place).ticks(TICKS);
				sent.add(game.since(before));
			}
		}
		return sent;
	}

	private static void record(String group, String pattern, String example)
	{
		Finding finding = FINDINGS.computeIfAbsent(group, k -> new ConcurrentHashMap<>()).computeIfAbsent(pattern, k -> new Finding());
		finding.count.incrementAndGet();
		finding.offer(example);
	}
}
