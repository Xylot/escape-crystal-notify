package com.escapecrystalnotify.differential;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Differences made on purpose, read from {@code expected-differences.txt}. Each line is
 * {@code scenario glob | key glob | reason}, optionally followed by {@code | value glob}, which must match the
 * candidate's value. The scenario part may end in {@code @ step glob} to match only some steps. Globs use
 * {@code *} for any text. Lines starting with {@code #} are comments.
 */
public final class ExpectedDifferences
{
	private static final class Rule
	{
		final Pattern scenario;
		final Pattern step;
		final Pattern key;
		final Pattern candidateValue;
		final String reason;
		final String text;
		int matches;

		Rule(String scenario, String key, String reason, String candidateValue)
		{
			int at = scenario.indexOf(" @ ");
			this.scenario = glob(at < 0 ? scenario : scenario.substring(0, at));
			this.step = glob(at < 0 ? "*" : scenario.substring(at + 3));
			this.key = glob(key);
			this.reason = reason;
			this.text = scenario + " | " + key + " | " + reason + (candidateValue == null ? "" : " | " + candidateValue);
			this.candidateValue = candidateValue == null ? null : glob(candidateValue);
		}
	}

	private final List<Rule> rules = new ArrayList<>();

	public static ExpectedDifferences load()
	{
		ExpectedDifferences expected = new ExpectedDifferences();
		try (InputStream in = ExpectedDifferences.class.getResourceAsStream("expected-differences.txt"))
		{
			// Missing, every intended change would be reported as a regression: say why rather than list them all.
			if (in == null) throw new IllegalStateException("expected-differences.txt is not next to " + ExpectedDifferences.class.getName());
			BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			String line;
			while ((line = reader.readLine()) != null)
			{
				line = line.trim();
				if (line.isEmpty() || line.startsWith("#")) continue;
				String[] parts = line.split("\\s*\\|\\s*");
				if (parts.length < 3) throw new IllegalArgumentException("Expected 'scenario | key | reason': " + line);
				// A '|' inside a glob would split it, cutting the value glob short and leaving a rule that matches
				// more than it says, so a line with more parts is a mistake.
				if (parts.length > 4) throw new IllegalArgumentException("A rule has at most four parts; a glob cannot contain '|': " + line);
				expected.rules.add(new Rule(parts[0], parts[1], parts[2], parts.length > 3 ? parts[3] : null));
			}
		}
		catch (IOException e)
		{
			throw new IllegalStateException(e);
		}
		return expected;
	}

	/** Marks each difference a rule covers as expected. */
	public void apply(List<Differ.Difference> differences)
	{
		for (Differ.Difference difference : differences)
		{
			for (Rule rule : rules)
			{
				if (!rule.scenario.matcher(difference.scenario).matches() || !rule.key.matcher(difference.key).matches()) continue;
				if (!rule.step.matcher(difference.label).matches()) continue;
				if (rule.candidateValue != null && !rule.candidateValue.matcher(difference.candidate).matches()) continue;
				difference.expectedBecause = rule.reason;
				rule.matches++;
				break;
			}
		}
		KnownChanges.apply(differences);
	}

	/** Rules that matched nothing in this run, which may be stale. */
	public List<String> unused()
	{
		List<String> unused = new ArrayList<>();
		for (Rule rule : rules) if (rule.matches == 0) unused.add(rule.text);
		return unused;
	}

	private static Pattern glob(String glob)
	{
		StringBuilder regex = new StringBuilder();
		for (String part : glob.split("\\*", -1))
		{
			if (regex.length() > 0) regex.append(".*");
			regex.append(Pattern.quote(part));
		}
		return Pattern.compile(regex.toString(), Pattern.DOTALL);
	}
}
