package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Compares two traces of one scenario, step by step and key by key. */
public final class Differ
{
	public static final class Difference
	{
		final String scenario;
		final int step;
		final String label;
		final String key;
		final String baseline;
		final String candidate;
		/** The reason from expected-differences.txt, or null when the difference is unexpected. */
		String expectedBecause;
		/** Everything the candidate recorded on this step, or null when it recorded nothing. */
		java.util.Map<String, String> candidateStep;

		Difference(String scenario, int step, String label, String key, String baseline, String candidate)
		{
			this.scenario = scenario;
			this.step = step;
			this.label = label;
			this.key = key;
			this.baseline = baseline;
			this.candidate = candidate;
		}

		boolean expected()
		{
			return expectedBecause != null;
		}

		/** The difference as one line, with set-like values shown as what was added and removed. */
		String describe()
		{
			return "step " + step + " [" + label + "] " + key + ": " + change(baseline, candidate);
		}
	}

	private Differ()
	{
	}

	public static List<Difference> compare(Trace baseline, Trace candidate)
	{
		List<Difference> differences = new ArrayList<>();
		int steps = Math.max(baseline.records.size(), candidate.records.size());
		for (int i = 0; i < steps; i++)
		{
			Trace.Record a = i < baseline.records.size() ? baseline.records.get(i) : null;
			Trace.Record b = i < candidate.records.size() ? candidate.records.get(i) : null;
			if (a == null || b == null)
			{
				differences.add(new Difference(baseline.scenario, i, a != null ? a.label : b.label, "(step)",
					a == null ? "missing" : "present", b == null ? "missing" : "present"));
				continue;
			}
			if (!a.label.equals(b.label))
			{
				differences.add(new Difference(baseline.scenario, i, a.label, "(label)", a.label, b.label));
			}
			Set<String> keys = new LinkedHashSet<>(a.values.keySet());
			keys.addAll(b.values.keySet());
			for (String key : keys)
			{
				String x = a.values.getOrDefault(key, "(absent)");
				String y = b.values.getOrDefault(key, "(absent)");
				if (x.equals(y)) continue;
				Difference difference = new Difference(baseline.scenario, i, a.label, key, x, y);
				difference.candidateStep = b.values;
				differences.add(difference);
			}
		}
		return differences;
	}

	/** Keys whose values differ between two runs of the same version: the harness is not deterministic there. */
	public static Set<String> unstableKeys(Trace first, Trace second)
	{
		Set<String> keys = new TreeSet<>();
		for (Difference difference : compare(first, second)) keys.add(difference.key);
		return keys;
	}

	static String change(String baseline, String candidate)
	{
		List<String> before = items(baseline);
		List<String> after = items(candidate);
		if (before != null && after != null && (before.size() + after.size()) > 4)
		{
			List<String> added = new ArrayList<>(after);
			added.removeAll(before);
			List<String> removed = new ArrayList<>(before);
			removed.removeAll(after);
			if (!added.isEmpty() || !removed.isEmpty())
			{
				return (removed.isEmpty() ? "" : "removed " + removed + " ") + (added.isEmpty() ? "" : "added " + added);
			}
		}
		return clip(baseline) + "  ->  " + clip(candidate);
	}

	/** The items of a "[a, b]" or "{k: v; ...}" value, or null for anything else. */
	private static List<String> items(String value)
	{
		if (value.length() < 2) return null;
		char open = value.charAt(0);
		char close = value.charAt(value.length() - 1);
		String inner = value.substring(1, value.length() - 1);
		if (open == '[' && close == ']') return inner.isEmpty() ? List.of() : List.of(inner.split(", "));
		if (open == '{' && close == '}') return inner.isEmpty() ? List.of() : List.of(inner.split("; "));
		return null;
	}

	private static String clip(String value)
	{
		return value.length() > 400 ? value.substring(0, 400) + "... (" + value.length() + " chars)" : value;
	}

	static Map<String, String> only(Map<String, String> values, String prefix)
	{
		Map<String, String> filtered = new java.util.LinkedHashMap<>();
		values.forEach((k, v) -> { if (k.startsWith(prefix)) filtered.put(k, v); });
		return filtered;
	}
}
