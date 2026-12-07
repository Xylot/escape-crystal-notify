package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * What the working tree should do in the {@link EdgeCases}, checked through the fake game, so these tests read
 * only what the plugin shows and does and survive any restructure. The tests marked {@link KnownBug} describe
 * bugs that are not fixed yet; each one passes only while its bug can still be seen.
 */
public class KnownBugTest
{
	@Rule
	public final KnownBug.Rule knownBugs = new KnownBug.Rule();

	// ---- Bug 1: NPC entrances lost after a region load (fixed) ----

	/** The control: in the lobby itself, the existing reload recheck finds the NPC again. */
	@Test
	public void theNightmareEntryIsFoundAgainAfterAReloadInTheLobby() throws Exception
	{
		Trace trace = play(Scenarios.nightmare());
		assertNotEquals("[]", value(trace, "tick 1/2", "entrances.valid"));
	}

	@Test
	public void theNightmareEntryIsKeptThroughALoadFromNextDoor() throws Exception
	{
		Trace trace = play(EdgeCases.nightmareEntryKeptThroughALoadFromNextDoor());
		assertNotEquals("No valid entrance after the load", "[]", value(trace, "tick", 3, "entrances.valid"));
		assertWarned(trace, "hover entry");
	}

	@Test
	public void theWhispererIsKeptThroughAReload() throws Exception
	{
		Trace trace = play(EdgeCases.whispererKeptThroughAReload());
		assertNotEquals("No valid entrance after the reload", "[]", value(trace, "tick", 3, "entrances.valid"));
		assertWarned(trace, "hover whisperer");
	}

	// ---- Bug 2: one copy's despawn removes every copy with its ID (fixed) ----

	@Test
	public void theOtherDoorwayStaysWhenOneDespawns() throws Exception
	{
		Trace trace = play(EdgeCases.oneDoorwayDespawns());
		assertNotEquals("The remaining doorway was dropped", "[]", value(trace, "tick", 3, "entrances.valid"));
		assertWarned(trace, "hover the doorway still there");
	}

	// ---- Bug 3: menu entries matched to entrances by ID alone (fixed) ----

	/** The control: the entrance itself is warned about. */
	@Test
	public void theInfernoEntranceIsWarnedAbout() throws Exception
	{
		assertWarned(play(EdgeCases.groundItemWithAnEntrancesId()), "hover the entrance");
	}

	@Test
	public void aGroundItemIsNotWarnedAbout() throws Exception
	{
		Trace trace = play(EdgeCases.groundItemWithAnEntrancesId());
		assertNotWarned(trace, "hover the item");
		assertFalse("Set crystal limit was offered on the item",
			value(trace, "right-click the item", "menu").contains("Set crystal limit"));
	}

	@Test
	public void theDagannothKingsLadderIsWarnedAbout() throws Exception
	{
		assertWarned(play(EdgeCases.anotherLadderWithTheEntrancesId()), "hover the entrance ladder");
	}

	@Test
	public void anotherLadderWithTheSameIdIsNotWarnedAbout() throws Exception
	{
		Trace trace = play(EdgeCases.anotherLadderWithTheEntrancesId());
		assertNotWarned(trace, "hover the other ladder");
		assertFalse("Set crystal limit was offered on the other ladder",
			value(trace, "right-click the other ladder", "menu").contains("Set crystal limit"));
	}

	/** Another object in front of the entrance takes the left-click slot; the warning still goes on top. */
	@Test
	public void anEntranceBehindAnotherObjectIsWarnedAbout() throws Exception
	{
		Trace trace = play(EdgeCases.entranceBehindAnotherObject());
		assertWarned(trace, "hover the other object over the entrance");
		assertTrue(value(trace, "right-click the other object over the entrance", "menu").contains("Set crystal limit"));
		assertNotWarned(trace, "hover the other object alone");
	}

	// ---- Bug 4: "Switch" entries without a widget (fixed) ----

	/** The control: with logout blocked, a world switcher entry is moved below Cancel. */
	@Test
	public void aWorldSwitcherEntryIsMovedDown() throws Exception
	{
		String menu = value(play(EdgeCases.switchEntries()), "hover world switcher entry", "menu");
		assertTrue(menu, top(menu).startsWith("Cancel|"));
	}

	@Test
	public void aSwitchOptionOnAnObjectDoesNotThrow() throws Exception
	{
		Trace trace = play(EdgeCases.switchEntries());
		Trace.Record record = record(trace, "hover switch on an object", 1);
		List<String> errors = new ArrayList<>();
		record.values.forEach((key, value) -> { if (key.startsWith("error.")) errors.add(key + ": " + value); });
		assertTrue(String.valueOf(errors), errors.isEmpty());
		assertTrue(top(record.values.get("menu")).startsWith("Switch|"));
	}

	// ---- Bug 5: the six-hour warning counts ticks, not time (fixed) ----

	/** The control: a normal session shows the warning once the warning time has passed, and not before. */
	@Test
	public void theSixHourWarningFollowsANormalSession() throws Exception
	{
		Trace trace = play(EdgeCases.sixHourWarningEarlyInASession());
		assertFalse("Six-hour warning shown straight after login: " + panel(trace, "tick 2/2", 1), sixHourShown(trace, "tick 2/2"));
		assertTrue("No six-hour warning once the warning time passed: " + panel(trace, "idle past the warning time", 1),
			sixHourShown(trace, "idle past the warning time"));
	}

	@Test
	public void theSixHourWarningCountsTimeSpentDisconnected() throws Exception
	{
		assertTrue("No six-hour warning after the lost connection",
			sixHourShown(play(EdgeCases.sixHourWarningAfterALostConnection()), "tick", 2));
	}

	/** Started part way through a login, the plugin counts from its own start; RuneLite gives no login time. */
	@Test
	public void theSixHourWarningCountsFromPluginStartWhenStartedMidSession() throws Exception
	{
		Trace trace = play(EdgeCases.sixHourWarningWhenStartedMidSession());
		assertFalse("Shown straight after the plugin started", sixHourShown(trace, "tick 2/2"));
		assertTrue("No six-hour warning once the warning time passed after the plugin started",
			sixHourShown(trace, "idle past the warning time"));
	}

	// ---- Reading traces ----

	static Trace play(Scenario scenario) throws Exception
	{
		return Runner.run(Suite.CANDIDATE, scenario);
	}

	static String value(Trace trace, String label, String key)
	{
		return value(trace, label, 1, key);
	}

	/** The value at the nth step with this label, counting from 1. */
	static String value(Trace trace, String label, int occurrence, String key)
	{
		String value = record(trace, label, occurrence).values.get(key);
		// Not an assertion: a missing key is a mistake in the test, which must not pass as a known bug.
		if (value == null) throw new IllegalStateException("No " + key + " at " + label);
		return value;
	}

	static Trace.Record record(Trace trace, String label, int occurrence)
	{
		int seen = 0;
		for (Trace.Record record : trace.records)
		{
			if (record.label.equals(label) && ++seen == occurrence) return record;
		}
		throw new IllegalArgumentException("No step '" + label + "' #" + occurrence + " in " + trace.records.size() + " steps");
	}

	/** The left-click entry: the last one in the menu. */
	static String top(String menu)
	{
		int last = menu.lastIndexOf(" / ");
		return last < 0 ? menu : menu.substring(last + 3);
	}

	/**
	 * The plugin put a warning on top: an entry of type CANCEL carrying the warning text, above the entry the
	 * player hovered. The menu's own Cancel entry is at the bottom and reads just "Cancel".
	 */
	static void assertWarned(Trace trace, String label)
	{
		String menu = value(trace, label, "menu");
		String top = top(menu);
		assertTrue("No warning on top of: " + menu, top.contains("|CANCEL|") && !top.startsWith("Cancel|"));
	}

	static void assertNotWarned(Trace trace, String label)
	{
		String menu = value(trace, label, "menu");
		String top = top(menu);
		assertFalse("A warning was added on top of: " + menu, top.contains("|CANCEL|"));
	}

	static boolean sixHourShown(Trace trace, String label)
	{
		return sixHourShown(trace, label, 1);
	}

	static boolean sixHourShown(Trace trace, String label, int occurrence)
	{
		return panel(trace, label, occurrence).contains("6-hour");
	}

	/** The text the safeguard panel drew at that step, or an empty string when it drew nothing. */
	static String panel(Trace trace, String label, int occurrence)
	{
		return record(trace, label, occurrence).values.getOrDefault("render.SafeguardPanel.text", "");
	}
}
