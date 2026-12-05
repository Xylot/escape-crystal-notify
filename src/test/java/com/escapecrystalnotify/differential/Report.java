package com.escapecrystalnotify.differential;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Collects every scenario's result and writes one Markdown report for the whole run. */
final class Report
{
	static final class Result
	{
		final String scenario;
		final Set<String> unstable;
		final String note;
		final long millis;
		/** How much the scenario exercised, so a sweep that silently did nothing shows up. */
		String activity = "";
		/**
		 * Only the unexpected differences are kept. The expected ones are counted by reason when the result is made:
		 * against a baseline far behind the working tree there are too many to hold for every scenario until the
		 * report is written.
		 */
		private final List<Differ.Difference> unexpected = new ArrayList<>();
		private final Map<String, Integer> expectedByReason = new TreeMap<>();
		private long expected;
		private long cosmetic;

		Result(String scenario, List<Differ.Difference> differences, Set<String> unstable, String note, long millis)
		{
			this.scenario = scenario;
			this.unstable = unstable;
			this.note = note;
			this.millis = millis;
			for (Differ.Difference d : differences)
			{
				if (d.expected())
				{
					expected++;
					expectedByReason.merge(d.expectedBecause, 1, Integer::sum);
				}
				else if (Report.cosmetic(d)) cosmetic++;
				else unexpected.add(d);
			}
		}

		List<Differ.Difference> unexpected()
		{
			return unexpected;
		}

		long expected()
		{
			return expected;
		}

		long cosmetic()
		{
			return cosmetic;
		}
	}

	/** Pixel hashes are reported but only fail the run when asked to, since small drawing changes are common. */
	static boolean cosmetic(Differ.Difference difference)
	{
		return difference.key.startsWith("pixels.") && !Boolean.getBoolean("differential.strictPixels");
	}

	private static final List<Result> RESULTS = new ArrayList<>();
	private static final int DETAIL_LIMIT = 40;

	private Report()
	{
	}

	static synchronized void add(Result result)
	{
		RESULTS.add(result);
	}

	static synchronized void write() throws IOException
	{
		String target = System.getProperty("differential.report");
		if (target == null || RESULTS.isEmpty()) return;
		StringBuilder md = new StringBuilder();
		long failing = RESULTS.stream().filter(r -> !r.unexpected().isEmpty()).count();
		md.append("# Differential test report\n\n");
		md.append("- Mode: ").append(Suite.mode()).append('\n');
		md.append("- Baseline: ").append(Suite.baselineName()).append('\n');
		md.append("- Candidate: ").append(Suite.CANDIDATE.name()).append('\n');
		md.append("- Sample space: ").append(Suite.CATALOG.summary()).append('\n');
		java.util.Set<String> unsampled = Catalog.of(Suite.CANDIDATE).missingFrom(Suite.CATALOG);
		if (!unsampled.isEmpty())
		{
			md.append("- Not sampled yet: ").append(unsampled.size())
				.append(" facts in the working tree's table are outside the saved sample space until the golden traces are recorded again: ")
				.append(String.join("; ", unsampled.stream().limit(10).collect(java.util.stream.Collectors.toList())))
				.append(unsampled.size() > 10 ? "; ..." : "").append('\n');
		}
		md.append("- Scenarios: ").append(RESULTS.size()).append(", with unexpected differences: ").append(failing).append("\n\n");

		md.append("Activity counts the candidate's recorded steps: in a warning region, with a valid entrance, "
			+ "with a menu warning the plugin added, and notifications sent.\n\n");
		md.append("| Scenario | Unexpected | Expected | Pixels | Unstable keys | Activity | Time |\n|---|---|---|---|---|---|---|\n");
		for (Result r : RESULTS)
		{
			md.append("| ").append(r.scenario).append(r.note == null ? "" : " (" + r.note + ")")
				.append(" | ").append(r.unexpected().size())
				.append(" | ").append(r.expected())
				.append(" | ").append(r.cosmetic())
				.append(" | ").append(r.unstable.isEmpty() ? "" : String.join(", ", r.unstable))
				.append(" | ").append(r.activity)
				.append(" | ").append(r.millis).append(" ms |\n");
		}

		md.append("\n## Unexpected differences\n");
		for (Result r : RESULTS)
		{
			List<Differ.Difference> unexpected = r.unexpected();
			if (unexpected.isEmpty()) continue;
			md.append("\n### ").append(r.scenario).append("\n\n");
			Map<String, Integer> byKey = new TreeMap<>();
			for (Differ.Difference d : unexpected) byKey.merge(d.key, 1, Integer::sum);
			md.append("Keys: ").append(byKey).append("\n\n```\n");
			int shown = 0;
			for (Differ.Difference d : unexpected)
			{
				if (shown++ == DETAIL_LIMIT)
				{
					md.append("... ").append(unexpected.size() - DETAIL_LIMIT).append(" more\n");
					break;
				}
				md.append(d.describe()).append('\n');
			}
			md.append("```\n");
		}

		md.append("\n## Expected differences, by reason\n\n");
		Map<String, Integer> reasons = new TreeMap<>();
		for (Result r : RESULTS) r.expectedByReason.forEach((reason, count) -> reasons.merge(reason, count, Integer::sum));
		if (reasons.isEmpty()) md.append("None.\n");
		reasons.forEach((reason, count) -> md.append("- ").append(reason).append(": ").append(count).append('\n'));
		List<String> unused = Suite.EXPECTED.unused();
		if (!unused.isEmpty())
		{
			md.append("\nRules that matched nothing (stale, or their scenario did not run):\n\n");
			for (String rule : unused) md.append("- `").append(rule).append("`\n");
		}

		Path path = Paths.get(target);
		Files.createDirectories(path.getParent());
		Files.write(path, md.toString().getBytes(StandardCharsets.UTF_8));
	}
}
