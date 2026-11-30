package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.NpcID;

/**
 * Intended entrance changes that carry through every later step of a random sequence, so a text rule in
 * expected-differences.txt cannot describe them. Each is checked in one direction only: the candidate may
 * differ from the baseline only the way the change intends.
 *
 * <ul>
 * <li>An entrance recorded twice by the baseline is recorded once (5a82c6e).</li>
 * <li>An NPC entrance whose ID changed is dropped straight away, in every region (9a323db).</li>
 * <li>The Yama throne is rechecked after a load in region 5789 too, so the candidate may list it there when
 * the baseline does not (9a323db).</li>
 * </ul>
 *
 * A difference in something that follows from the entrances, such as the nearby bosses, the menu or the
 * entrance drawing, is expected on a step whose entrance differences were all such changes.
 */
final class KnownChanges
{
	static final String REASON = "Known entrance change: duplicates recorded once (5a82c6e), changed NPCs dropped "
		+ "at once and the Yama throne rechecked in region 5789 (9a323db)";
	static final String FOLLOWS = "Follows from a known entrance change on the same step";
	private static final String YAMA_THRONE = NpcID.YAMA_THRONE_OCCUPIED + " at ";
	private static final int YAMA_RECHECK_REGION = 5789;
	private static final Set<String> ENTRANCE_KEYS = Set.of("entrances.possible", "entrances.valid");

	private KnownChanges()
	{
	}

	static void apply(List<Differ.Difference> differences)
	{
		Map<String, Boolean> stepIsKnown = new LinkedHashMap<>();
		for (Differ.Difference difference : differences)
		{
			if (difference.expected() || !ENTRANCE_KEYS.contains(difference.key)) continue;
			boolean known = explains(difference.baseline, difference.candidate);
			if (known) difference.expectedBecause = REASON;
			stepIsKnown.merge(difference.scenario + "#" + difference.step, known, Boolean::logicalAnd);
		}
		for (Differ.Difference difference : differences)
		{
			if (difference.expected() || ENTRANCE_KEYS.contains(difference.key) || !follows(difference.key)) continue;
			if (Boolean.TRUE.equals(stepIsKnown.get(difference.scenario + "#" + difference.step)))
			{
				difference.expectedBecause = FOLLOWS;
			}
		}
	}

	private static boolean follows(String key)
	{
		return key.equals("entrances.nearbyBosses") || key.equals("menu") || key.startsWith("panel.") || key.startsWith("render.EntranceOverlay")
			|| key.startsWith("render.SixHourEntranceOverlay") || key.startsWith("pixels.");
	}

	/** True when the candidate's entrances are the baseline's after the intended changes. */
	static boolean explains(String baseline, String candidate)
	{
		Map<String, List<String>> before = parse(baseline);
		Map<String, List<String>> after = parse(candidate);
		if (before == null || after == null) return false;
		Map<String, List<String>> expected = new LinkedHashMap<>();
		before.forEach((region, entries) ->
		{
			List<String> kept = new ArrayList<>();
			for (String entry : new LinkedHashSet<>(entries)) if (!entry.contains(" hasChangedTargetId")) kept.add(entry);
			if (!kept.isEmpty()) expected.put(region, kept);
		});
		Map<String, List<String>> actual = new LinkedHashMap<>();
		after.forEach((region, entries) ->
		{
			List<String> kept = new ArrayList<>();
			List<String> baselineEntries = before.getOrDefault(region, List.of());
			for (String entry : entries)
			{
				if (isYamaRecheck(entry) && !baselineEntries.contains(entry)) continue;
				kept.add(entry);
			}
			if (!kept.isEmpty()) actual.put(region, kept);
		});
		return expected.equals(actual);
	}

	private static boolean isYamaRecheck(String entry)
	{
		if (!entry.startsWith(YAMA_THRONE)) return false;
		String[] point = entry.substring(YAMA_THRONE.length()).split(" ")[0].split(",");
		return Catalog.regionOf(Integer.parseInt(point[0]), Integer.parseInt(point[1])) == YAMA_RECHECK_REGION;
	}

	/** "{region: [a, b]; ...}" by region, or "[a, b]" under one empty key; null for anything else. */
	private static Map<String, List<String>> parse(String value)
	{
		Map<String, List<String>> lists = new LinkedHashMap<>();
		if (value.startsWith("[")) lists.put("", entries(value));
		else if (value.startsWith("{") && value.endsWith("}"))
		{
			String inner = value.substring(1, value.length() - 1);
			if (inner.isEmpty()) return lists;
			for (String part : inner.split("; "))
			{
				int colon = part.indexOf(": ");
				if (colon < 0) return null;
				lists.put(part.substring(0, colon), entries(part.substring(colon + 2)));
			}
		}
		else return null;
		return lists;
	}

	private static List<String> entries(String list)
	{
		String inner = list.substring(1, list.length() - 1);
		List<String> entries = new ArrayList<>();
		if (!inner.isEmpty()) for (String entry : inner.split(", ")) entries.add(entry);
		return entries;
	}
}
