package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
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

	@Test
	public void matchesBaseline() throws Exception
	{
		long start = System.currentTimeMillis();
		Trace reference = Suite.reference(scenario);
		if (reference == null)
		{
			Report.add(new Report.Result(scenario.name, List.of(), Set.of(), "no golden trace", 0));
			Assume.assumeTrue("No golden trace for " + scenario.name + "; record one with recordDifferentialGolden", false);
		}
		Trace candidate = Runner.run(Suite.CANDIDATE, scenario);

		Set<String> unstable = new TreeSet<>();
		if (!scenario.sweep)
		{
			unstable.addAll(Differ.unstableKeys(candidate, Runner.run(Suite.CANDIDATE, scenario)));
			if (Suite.live()) unstable.addAll(Differ.unstableKeys(reference, Runner.run(Suite.BASELINE, scenario)));
		}

		List<Differ.Difference> differences = Differ.compare(reference, candidate);
		differences.removeIf(d -> unstable.contains(d.key));
		Suite.EXPECTED.apply(differences);
		Report.Result result = new Report.Result(scenario.name, differences, unstable, null, System.currentTimeMillis() - start);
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
		Report.write();
	}
}
