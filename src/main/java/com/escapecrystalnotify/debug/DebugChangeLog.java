package com.escapecrystalnotify.debug;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;

/**
 * Compares each tick's debug snapshot with the one before and keeps the most recent changes, so a value that
 * flips for a single tick can still be seen. Values marked untracked, such as tick counters, are skipped. A group
 * of rows, such as one entrance, that appears or goes away is one change rather than one per row.
 */
public class DebugChangeLog
{
	public static final int MAX_ENTRIES = 250;

	@Value
	public static class Change
	{
		public enum Kind
		{
			ADDED,
			CHANGED,
			REMOVED
		}

		int tick;
		Instant time;
		/** The section's title without its count, such as "Valid Entrances". */
		String section;
		String key;
		Kind kind;
		String before;
		String after;

		public String describe()
		{
			switch (kind)
			{
				case ADDED: return after == null ? key + " appeared" : key + ": " + after + " (new)";
				case REMOVED: return key + " went away";
				default: return key + ": " + before + " → " + after;
			}
		}
	}

	/** A tracked row as indexed for comparison. */
	@Value
	private static class Row
	{
		String section;
		String group;
		String key;
		String value;
	}

	private final Deque<Change> changes = new ArrayDeque<>();
	private Map<String, Row> previous;

	/** Records what changed since the last snapshot and returns those changes, oldest first. */
	public synchronized List<Change> record(DebugSnapshot snapshot)
	{
		Map<String, Row> current = index(snapshot);
		List<Change> found = new ArrayList<>();
		if (previous != null)
		{
			Map<String, Row> previousGroups = groups(previous);
			Map<String, Row> currentGroups = groups(current);
			for (Map.Entry<String, Row> group : currentGroups.entrySet())
			{
				if (!previousGroups.containsKey(group.getKey())) found.add(groupChange(snapshot, group.getValue(), true));
			}
			for (Map.Entry<String, Row> group : previousGroups.entrySet())
			{
				if (!currentGroups.containsKey(group.getKey())) found.add(groupChange(snapshot, group.getValue(), false));
			}
			for (Map.Entry<String, Row> entry : current.entrySet())
			{
				Row now = entry.getValue();
				Row before = previous.get(entry.getKey());
				if (before == null)
				{
					if (now.group == null || previousGroups.containsKey(groupId(now)))
					{
						found.add(new Change(snapshot.getTick(), snapshot.getTime(), now.section, now.key, Change.Kind.ADDED, null, now.value));
					}
				}
				else if (!before.value.equals(now.value))
				{
					found.add(new Change(snapshot.getTick(), snapshot.getTime(), now.section, now.key, Change.Kind.CHANGED, before.value, now.value));
				}
			}
			for (Map.Entry<String, Row> entry : previous.entrySet())
			{
				Row before = entry.getValue();
				if (current.containsKey(entry.getKey())) continue;
				if (before.group == null || currentGroups.containsKey(groupId(before)))
				{
					found.add(new Change(snapshot.getTick(), snapshot.getTime(), before.section, before.key, Change.Kind.REMOVED, before.value, null));
				}
			}
		}
		previous = current;
		for (Change change : found)
		{
			changes.addFirst(change);
			if (changes.size() > MAX_ENTRIES) changes.removeLast();
		}
		return found;
	}

	/** The recorded changes, newest first. */
	public synchronized List<Change> getChanges()
	{
		return new ArrayList<>(changes);
	}

	public synchronized void clear()
	{
		changes.clear();
	}

	/** Forgets the last snapshot, so the next one starts fresh instead of reporting every row as new. */
	public synchronized void reset()
	{
		previous = null;
	}

	private static Change groupChange(DebugSnapshot snapshot, Row row, boolean appeared)
	{
		return new Change(snapshot.getTick(), snapshot.getTime(), row.section, row.group,
			appeared ? Change.Kind.ADDED : Change.Kind.REMOVED, null, null);
	}

	private static String groupId(Row row)
	{
		return row.section + "|" + row.group;
	}

	/** One row per group, keyed by section and group. */
	private static Map<String, Row> groups(Map<String, Row> rows)
	{
		Map<String, Row> groups = new LinkedHashMap<>();
		for (Row row : rows.values())
		{
			if (row.group != null) groups.putIfAbsent(groupId(row), row);
		}
		return groups;
	}

	/** Each tracked panel row, by a key unique within the snapshot, in the order shown. */
	private static Map<String, Row> index(DebugSnapshot snapshot)
	{
		Map<String, Row> rows = new LinkedHashMap<>();
		for (DebugSection section : snapshot.getSections())
		{
			String title = sectionName(section.getTitle());
			for (DebugLine line : section.getLines())
			{
				if (line.isNote() || !line.isTracked() || !line.isOnPanel()) continue;
				rows.put(section.getTopic() + "|" + line.key(), new Row(title, line.getGroup(), line.key(), line.getValue()));
			}
		}
		return rows;
	}

	/** The title without a trailing count, such as "Valid Entrances" for "Valid Entrances (2)". */
	public static String sectionName(String title)
	{
		int count = title.lastIndexOf(" (");
		return count > 0 && title.endsWith(")") ? title.substring(0, count) : title;
	}
}
