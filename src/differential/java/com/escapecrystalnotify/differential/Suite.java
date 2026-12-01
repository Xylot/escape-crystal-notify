package com.escapecrystalnotify.differential;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * How this run compares: against a live baseline build (the default), or against golden traces recorded from
 * one earlier. Recording writes the baseline's traces and sample space so later runs need no baseline at all.
 */
final class Suite
{
	static final PluginVersion CANDIDATE = PluginVersion.candidate();
	static final PluginVersion BASELINE = PluginVersion.baseline();
	/** Where golden traces are read from when there is no baseline. */
	static final Path GOLDEN = Paths.get(System.getProperty("differential.golden", "src/differential/golden"));
	/** Where to write the baseline's traces, or null to not record. */
	static final Path RECORD = System.getProperty("differential.record", "").isEmpty() ? null : Paths.get(System.getProperty("differential.record"));
	static final ExpectedDifferences EXPECTED = ExpectedDifferences.load();
	static final Catalog CATALOG = catalog();
	private static List<Scenario> scenarios;

	private Suite()
	{
	}

	static boolean live()
	{
		return BASELINE != null;
	}

	static String mode()
	{
		if (live()) return RECORD != null ? "live, recording golden traces" : "live";
		return "golden";
	}

	static String baselineName()
	{
		return live() ? BASELINE.name() : "golden traces in " + GOLDEN;
	}

	/**
	 * The sample space the sweeps and fuzz runs draw from. Both modes use the catalog saved with the golden
	 * traces, so a fuzz seed plays the same steps live and against golden traces, and editing the region table
	 * never changes what is played until the traces are recorded again. Only a full recording builds a new
	 * one, from both versions' tables; a recording limited with -Ponly or -PskipSweeps keeps the saved one, so
	 * the traces it leaves alone still match it.
	 */
	private static Catalog catalog()
	{
		try
		{
			Path saved = GOLDEN.resolve("catalog.txt");
			boolean partial = !System.getProperty("differential.only", "").isEmpty() || Boolean.getBoolean("differential.skipSweeps");
			Catalog catalog;
			if (RECORD != null && !(partial && Files.exists(saved))) catalog = Catalog.union(Catalog.of(BASELINE), Catalog.of(CANDIDATE));
			else if (Files.exists(saved)) catalog = Catalog.read(saved);
			else if (live()) catalog = Catalog.union(Catalog.of(BASELINE), Catalog.of(CANDIDATE));
			else catalog = Catalog.of(CANDIDATE);
			if (RECORD != null) catalog.write(RECORD.resolve("catalog.txt"));
			return catalog;
		}
		catch (IOException e)
		{
			throw new IllegalStateException(e);
		}
	}

	static synchronized List<Scenario> scenarios()
	{
		if (scenarios != null) return scenarios;
		List<Scenario> all = new ArrayList<>();
		all.addAll(Tables.all());
		all.addAll(Scenarios.all());
		all.addAll(EdgeCases.all());
		if (!Boolean.getBoolean("differential.skipSweeps"))
		{
			all.addAll(Sweeps.all(CATALOG));
			all.addAll(Fuzzer.all(CATALOG));
		}
		String only = System.getProperty("differential.only", "");
		if (!only.isEmpty()) all.removeIf(s -> !s.name.contains(only));
		scenarios = all;
		return scenarios;
	}

	/** The baseline's trace: played live, or read from the golden file. Null when there is no golden file. */
	static Trace reference(Scenario scenario) throws Exception
	{
		if (live())
		{
			Trace trace = Runner.run(BASELINE, scenario);
			if (RECORD != null) trace.write(RECORD.resolve(Trace.fileName(scenario)));
			return trace;
		}
		Path file = GOLDEN.resolve(Trace.fileName(scenario));
		return Files.exists(file) ? Trace.read(file) : null;
	}
}
