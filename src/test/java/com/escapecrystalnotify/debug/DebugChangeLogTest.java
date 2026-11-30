package com.escapecrystalnotify.debug;

import java.awt.Color;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;
import static org.junit.Assert.*;

public class DebugChangeLogTest
{
	private static DebugLine row(String group, String label, String value)
	{
		return new DebugLine(DebugLine.Kind.ROW, group, label, value, Color.WHITE, DebugLine.Scope.BOTH, true);
	}

	private static DebugSnapshot snapshot(int tick, DebugLine... lines)
	{
		return new DebugSnapshot(tick, Instant.EPOCH, List.of(
			new DebugSection(DebugTopic.VALID_ENTRANCES, "Valid Entrances (" + lines.length + ")", List.of(lines))));
	}

	private static List<String> describe(List<DebugChangeLog.Change> changes)
	{
		return changes.stream().map(DebugChangeLog.Change::describe).collect(Collectors.toList());
	}

	@Test
	public void firstSnapshotOnlySetsTheBaseline()
	{
		DebugChangeLog log = new DebugChangeLog();
		assertTrue(log.record(snapshot(1, row(null, "Active:", "true"))).isEmpty());
		assertTrue(log.getChanges().isEmpty());
	}

	@Test
	public void reportsChangedValuesNewestFirst()
	{
		DebugChangeLog log = new DebugChangeLog();
		log.record(snapshot(1, row(null, "Active:", "true")));
		log.record(snapshot(2, row(null, "Active:", "false")));
		log.record(snapshot(3, row(null, "Active:", "true")));

		List<DebugChangeLog.Change> changes = log.getChanges();
		assertEquals(List.of("Active: false → true", "Active: true → false"), describe(changes));
		assertEquals(3, changes.get(0).getTick());
		assertEquals("Valid Entrances", changes.get(0).getSection());
	}

	@Test
	public void untrackedRowsAndNotesAreSkipped()
	{
		DebugChangeLog log = new DebugChangeLog();
		DebugLine tick1 = new DebugLine(DebugLine.Kind.ROW, null, "Game Tick:", "1", Color.WHITE, DebugLine.Scope.BOTH, false);
		DebugLine tick2 = new DebugLine(DebugLine.Kind.ROW, null, "Game Tick:", "2", Color.WHITE, DebugLine.Scope.BOTH, false);
		DebugLine overlayOnly = new DebugLine(DebugLine.Kind.ROW, null, "Wide:", "a", Color.WHITE, DebugLine.Scope.OVERLAY, true);
		DebugLine overlayOnly2 = new DebugLine(DebugLine.Kind.ROW, null, "Wide:", "b", Color.WHITE, DebugLine.Scope.OVERLAY, true);
		log.record(snapshot(1, tick1, overlayOnly));
		assertTrue(log.record(snapshot(2, tick2, overlayOnly2)).isEmpty());
	}

	@Test
	public void aGroupComingOrGoingIsOneChange()
	{
		DebugChangeLog log = new DebugChangeLog();
		log.record(snapshot(1));
		List<DebugChangeLog.Change> appeared = log.record(snapshot(2,
			row("Valid 123", "Valid Chunk:", "true"), row("Valid 123", "Moved:", "false")));
		assertEquals(List.of("Valid 123 appeared"), describe(appeared));

		List<DebugChangeLog.Change> changed = log.record(snapshot(3,
			row("Valid 123", "Valid Chunk:", "true"), row("Valid 123", "Moved:", "true")));
		assertEquals(List.of("Valid 123 / Moved: false → true"), describe(changed));

		assertEquals(List.of("Valid 123 went away"), describe(log.record(snapshot(4))));
	}

	@Test
	public void resetStartsANewBaselineAndTheLogIsBounded()
	{
		DebugChangeLog log = new DebugChangeLog();
		for (int tick = 0; tick < DebugChangeLog.MAX_ENTRIES + 20; tick++)
		{
			log.record(snapshot(tick, row(null, "Value:", String.valueOf(tick))));
		}
		assertEquals(DebugChangeLog.MAX_ENTRIES, log.getChanges().size());

		log.reset();
		assertTrue(log.record(snapshot(1000, row(null, "Value:", "x"))).isEmpty());
		log.clear();
		assertTrue(log.getChanges().isEmpty());
	}

	@Test
	public void snapshotTextListsPanelLinesWithoutColons()
	{
		DebugLine overlayOnly = new DebugLine(DebugLine.Kind.NOTE, null, "- 123 at (long overlay line)", null, Color.WHITE, DebugLine.Scope.OVERLAY, false);
		String text = snapshot(1, row(null, "Active:", "true"), overlayOnly).toText();
		assertEquals("== Valid Entrances (2) ==\n  Active: true\n\n", text);
	}
}
