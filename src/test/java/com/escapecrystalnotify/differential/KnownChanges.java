package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Intended entrance changes that carry through every later step of a random sequence, so a text rule in
 * expected-differences.txt cannot describe them. Each is checked in one direction only: the candidate may
 * differ from the baseline only the way the change intends.
 *
 * <ul>
 * <li>An entrance recorded twice by the baseline is recorded once (5a82c6e).</li>
 * <li>An NPC entrance whose ID changed is dropped straight away, in every region (9a323db).</li>
 * <li>Every NPC entrance still in view is rechecked after a load, wherever the player was before it, so the
 * candidate may list an NPC entrance the baseline lost at a load (9a323db for the Yama throne, fix 1a for the
 * rest). Only entrances whose ID is an NPC entrance's in the sample space count; any extra object entrance is
 * still a difference.</li>
 * <li>An entrance that despawns, respawns in place or is ended by an NPC leaves the valid list at once, not at
 * the next tick. The candidate's valid list may then be the baseline's without entrances the candidate no longer
 * has as possible ones on that step, and nothing else.</li>
 * <li>Text the candidate renamed, in {@link #RENAMED_TEXT}: a menu or output is expected when renaming the
 * baseline's text gives exactly the candidate's, so anything else that changed there is still a difference.</li>
 * </ul>
 *
 * A difference in something that follows from the entrances, such as the nearby bosses, the menu or the
 * entrance drawing, is expected on a step whose entrance differences were all such changes.
 */
final class KnownChanges
{
	static final String REASON = "Known entrance change: duplicates recorded once (5a82c6e), changed NPCs dropped "
		+ "at once (9a323db), and NPC entrances kept through a load by the recheck (9a323db, fix 1a)";
	static final String FOLLOWS = "Follows from a known entrance change on the same step";
	static final String LEFT_AT_ONCE = "An entrance that goes leaves the valid list at once, not at the next tick";
	/** IDs of entrances that can be NPCs, from the sample space. */
	private static final Set<String> NPC_ENTRANCE_IDS = npcEntranceIds();
	private static final Set<String> ENTRANCE_KEYS = Set.of("entrances.possible", "entrances.valid");
	static final String RENAMED = "The crystal maximum is called the crystal limit";
	/** Player-facing text renamed in the candidate: the baseline's text, then the candidate's. */
	private static final Map<String, String> RENAMED_TEXT = Map.of(
		"Set crystal maximum|", "Set crystal limit|",
		": maximum crystal setting (whole seconds", ": crystal limit (whole seconds");
	private static final Set<String> RENAMED_TEXT_KEYS = Set.of("menu", "out");

	private KnownChanges()
	{
	}

	static void apply(List<Differ.Difference> differences)
	{
		for (Differ.Difference difference : differences)
		{
			if (!difference.expected() && RENAMED_TEXT_KEYS.contains(difference.key)
				&& renamed(difference.baseline).equals(difference.candidate))
			{
				difference.expectedBecause = RENAMED;
			}
		}
		Map<String, Boolean> stepIsKnown = new LinkedHashMap<>();
		for (Differ.Difference difference : differences)
		{
			if (difference.expected() || !ENTRANCE_KEYS.contains(difference.key)) continue;
			boolean known = explains(difference.baseline, difference.candidate);
			if (known) difference.expectedBecause = REASON;
			else if (leftAtOnce(difference))
			{
				known = true;
				difference.expectedBecause = LEFT_AT_ONCE;
			}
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

	/** The baseline's value with the renamed text replaced by the candidate's. */
	static String renamed(String baseline)
	{
		String value = baseline;
		for (Map.Entry<String, String> rename : RENAMED_TEXT.entrySet()) value = value.replace(rename.getKey(), rename.getValue());
		return value;
	}

	private static boolean follows(String key)
	{
		return key.equals("entrances.nearbyBosses") || key.equals("menu") || key.startsWith("panel.") || key.startsWith("render.EntranceOverlay")
			|| key.startsWith("render.SixHourEntranceOverlay") || key.startsWith("pixels.");
	}

	/**
	 * True when the candidate's entrances are the baseline's after the intended changes. Which region an entrance
	 * was filed under is left out: the baseline keeps possible entrances by region and the candidate in one list
	 * (fix 1b), and the entrances themselves name where they are.
	 */
	static boolean explains(String baseline, String candidate)
	{
		Map<String, List<String>> before = parse(baseline);
		Map<String, List<String>> after = parse(candidate);
		if (before == null || after == null) return false;
		List<String> expected = new ArrayList<>();
		for (String entry : flatten(before)) if (!entry.contains(" hasChangedTargetId")) expected.add(entry);
		List<String> actual = new ArrayList<>();
		for (String entry : flatten(after))
		{
			if (isNpcEntrance(entry) && !expected.contains(entry)) continue;
			actual.add(entry);
		}
		java.util.Collections.sort(expected);
		java.util.Collections.sort(actual);
		return expected.equals(actual);
	}

	/**
	 * True when the candidate's valid entrances are the baseline's with some removed and none added, and each one
	 * removed is no longer among the candidate's possible entrances on that step.
	 */
	static boolean leftAtOnce(Differ.Difference difference)
	{
		if (!difference.key.equals("entrances.valid") || difference.candidateStep == null) return false;
		Map<String, List<String>> before = parse(difference.baseline);
		Map<String, List<String>> after = parse(difference.candidate);
		Map<String, List<String>> possible = parse(difference.candidateStep.getOrDefault("entrances.possible", "[]"));
		if (before == null || after == null || possible == null) return false;
		List<String> removed = new ArrayList<>(flatten(before));
		for (String entry : flatten(after))
		{
			if (!removed.remove(entry)) return false;
		}
		if (removed.isEmpty()) return false;
		Set<String> stillPossible = new java.util.HashSet<>();
		for (String entry : flatten(possible)) stillPossible.add(where(entry));
		for (String entry : removed) if (stillPossible.contains(where(entry))) return false;
		return true;
	}

	/** An entry's ID and tile, such as "26504 at 2908,5268,0". */
	private static String where(String entry)
	{
		String[] parts = entry.split(" ", 4);
		return parts.length < 3 ? entry : parts[0] + " " + parts[1] + " " + parts[2];
	}

	/** Every entry once, whichever region it was filed under. */
	private static List<String> flatten(Map<String, List<String>> byRegion)
	{
		Set<String> entries = new LinkedHashSet<>();
		byRegion.values().forEach(entries::addAll);
		return new ArrayList<>(entries);
	}

	/** True for an entry whose ID is an NPC entrance's, which only a spawn or the load recheck can add. */
	private static boolean isNpcEntrance(String entry)
	{
		return NPC_ENTRANCE_IDS.contains(entry.substring(0, entry.indexOf(' ')));
	}

	private static Set<String> npcEntranceIds()
	{
		Set<String> ids = new java.util.HashSet<>();
		for (Catalog.Entrance entrance : Suite.CATALOG.entrances.values())
		{
			if (!entrance.type.equals("GAME_OBJECT")) for (int id : entrance.ids) ids.add(String.valueOf(id));
		}
		return ids;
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
