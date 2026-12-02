package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import static org.junit.Assert.fail;

/**
 * Plays every scenario through the baseline and the candidate and fails on any difference that
 * {@code expected-differences.txt} does not explain. Each version runs a hand-written scenario twice first;
 * keys that differ between those two runs are left out, since the harness cannot hold them still.
 */
@RunWith(Parameterized.class)
public class DifferentialTest
{
	private final Scenario scenario;

	public DifferentialTest(String name, Scenario scenario)
	{
		this.scenario = scenario;
	}

	@Parameterized.Parameters(name = "{0}")
	public static Collection<Object[]> scenarios()
	{
		List<Object[]> parameters = new ArrayList<>();
		for (Scenario scenario : Suite.scenarios()) parameters.add(new Object[]{scenario.name, scenario});
		return parameters;
	}

	/** The traces one scenario produced, played on a worker thread. */
	private static final class Played
	{
		Trace reference;
		Trace candidate;
		final Set<String> unstable = new TreeSet<>();
		long millis;
	}

	/** Threads that play scenarios ahead of the tests; -Pthreads=1 plays them one at a time. */
	private static final int THREADS = Integer.getInteger("differential.threads",
		Math.min(16, Runtime.getRuntime().availableProcessors()));
	/** How far ahead of the test being checked scenarios may be played, which bounds the traces held at once. */
	private static final int LOOK_AHEAD = THREADS * 2;
	private static final Map<String, Future<Played>> PLAYED = new ConcurrentHashMap<>();
	private static ExecutorService workers;
	private static int submitted;

	/**
	 * Every scenario has its own fake game and plugin, so the next few are played in parallel while earlier
	 * ones are compared. The tests compare and report one at a time, in order. Twice-run checks still run per
	 * scenario, so state leaking between parallel runs would show up as unstable keys.
	 */
	private static synchronized Future<Played> played(Scenario scenario)
	{
		if (workers == null)
		{
			workers = Executors.newFixedThreadPool(THREADS, task ->
			{
				Thread thread = new Thread(task, "differential");
				thread.setDaemon(true);
				return thread;
			});
		}
		List<Scenario> all = Suite.scenarios();
		int index = all.indexOf(scenario);
		while (submitted < all.size() && submitted <= index + LOOK_AHEAD)
		{
			Scenario next = all.get(submitted++);
			PLAYED.put(next.name, workers.submit(() -> play(next)));
		}
		return PLAYED.remove(scenario.name);
	}

	private static Played play(Scenario scenario) throws Exception
	{
		long start = System.currentTimeMillis();
		Played played = new Played();
		played.reference = Suite.reference(scenario);
		if (played.reference == null) return played;
		played.candidate = Runner.run(Suite.CANDIDATE, scenario);
		if (!scenario.sweep)
		{
			played.unstable.addAll(Differ.unstableKeys(played.candidate, Runner.run(Suite.CANDIDATE, scenario)));
			if (Suite.live()) played.unstable.addAll(Differ.unstableKeys(played.reference, Runner.run(Suite.BASELINE, scenario)));
		}
		played.millis = System.currentTimeMillis() - start;
		return played;
	}

	@Test
	public void matchesBaseline() throws Exception
	{
		Played played;
		try
		{
			played = played(scenario).get();
		}
		catch (ExecutionException e)
		{
			throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e;
		}
		Trace reference = played.reference;
		if (reference == null)
		{
			Report.add(new Report.Result(scenario.name, List.of(), Set.of(), "no golden trace", 0));
			Assume.assumeTrue("No golden trace for " + scenario.name + "; record one with recordDifferentialGolden", false);
		}
		Trace candidate = played.candidate;
		Set<String> unstable = played.unstable;

		List<Differ.Difference> differences = Differ.compare(reference, candidate);
		differences.removeIf(d -> unstable.contains(d.key));
		Suite.EXPECTED.apply(differences);
		Report.Result result = new Report.Result(scenario.name, differences, unstable, null, played.millis);
		result.activity = activity(candidate);
		Report.add(result);

		List<Differ.Difference> unexpected = result.unexpected();
		if (unexpected.isEmpty()) return;
		StringBuilder message = new StringBuilder();
		message.append(unexpected.size()).append(" unexpected difference(s) between ").append(Suite.baselineName())
			.append(" and the working tree in '").append(scenario.name).append("':\n");
		int shown = 0;
		for (Differ.Difference difference : unexpected)
		{
			if (shown++ == 25)
			{
				message.append("  ... ").append(unexpected.size() - 25).append(" more; see build/reports/differential/report.md\n");
				break;
			}
			message.append("  ").append(difference.describe()).append('\n');
		}
		fail(message.toString());
	}

	/**
	 * Recorded steps in a warning region, with a valid entrance, whose menu the plugin changed, and the
	 * notifications sent. Every hovered menu ends in a non-cancel entry, so a cancel entry on top was put there
	 * by the plugin, as an entrance warning or a blocked logout.
	 */
	static String activity(Trace trace)
	{
		int warning = 0;
		int entrances = 0;
		int menus = 0;
		int notifications = 0;
		for (Trace.Record record : trace.records)
		{
			if ("true".equals(record.values.get("location.atNotifyRegion"))) warning++;
			String valid = record.values.get("entrances.valid");
			if (valid != null && !valid.equals("[]")) entrances++;
			String menu = record.values.getOrDefault("menu", "");
			String top = menu.substring(menu.lastIndexOf(" / ") + 1);
			if (!menu.isEmpty() && top.contains("|CANCEL|") && menu.contains(" / ")) menus++;
			for (String output : record.values.getOrDefault("out", "").split(" \\| "))
			{
				if (output.startsWith("notify")) notifications++;
			}
		}
		return trace.records.size() + " steps: " + warning + " warning, " + entrances + " entrance, " + menus + " menu, "
			+ notifications + " notified";
	}

	@AfterClass
	public static void writeReport() throws Exception
	{
		if (workers != null) workers.shutdownNow();
		Report.write();
	}
}
