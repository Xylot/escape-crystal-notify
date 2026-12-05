package com.escapecrystalnotify.differential;

import org.junit.Test;
import static com.escapecrystalnotify.differential.KnownBugTest.play;
import static com.escapecrystalnotify.differential.KnownBugTest.top;
import static com.escapecrystalnotify.differential.KnownBugTest.value;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * What the working tree does in the edge cases found before consolidating the entrance warnings, the account
 * gate and the notifications, read only from what the plugin shows and sends, so these checks hold whatever
 * the code behind them looks like.
 */
public class ConsolidationPinsTest
{
	private static final String SIX_HOUR = "6 hour logout";

	private static Safeguards.Boss boss(String key)
	{
		return Safeguards.all().stream().filter(boss -> boss.key.equals(key)).findFirst().orElseThrow();
	}

	/**
	 * A crystal warning comes before the six-hour one in the menu, as on the overlay. Where the crystal warning
	 * is switched off, in a PvP world or for an account the plugin is off for, the six-hour warning still shows.
	 */
	@Test
	public void theCrystalWarningComesBeforeTheSixHourOne() throws Exception
	{
		for (Scenario.Account account : new Scenario.Account[]{Scenario.Account.REGULAR, Scenario.Account.HARDCORE})
		{
			for (Scenarios.Crystal crystal : new Scenarios.Crystal[]{Scenarios.Crystal.INACTIVE, Scenarios.Crystal.ACTIVE})
			{
				Trace trace = play(EdgeCases.stackedEntranceWarnings(boss("leviathan"), account, crystal));
				boolean hardcore = account == Scenario.Account.HARDCORE;
				for (String label : new String[]{"hover entrance", "hover entrance without the entrance overlay"})
				{
					String top = top(value(trace, label, "menu"));
					String context = account + " " + crystal + " " + label + ": " + top;
					assertTrue(context, top.contains("|CANCEL|"));
					assertEquals(context, !hardcore, top.contains(SIX_HOUR));
				}
				for (String label : new String[]{"hover entrance without deprioritizing", "hover entrance in a pvp world"})
				{
					String top = top(value(trace, label, "menu"));
					assertTrue(account + " " + crystal + " " + label + ": " + top, top.contains(SIX_HOUR));
				}
			}
		}
	}

	/** Without the six-hour warning, the crystal warning applies, but only to an account the plugin is on for. */
	@Test
	public void theCrystalWarningFollowsTheAccountGate() throws Exception
	{
		String hardcore = top(value(play(EdgeCases.stackedEntranceWarnings(boss("leviathan"), Scenario.Account.HARDCORE,
			Scenarios.Crystal.INACTIVE)), "hover entrance without the six-hour warning", "menu"));
		assertTrue(hardcore, hardcore.contains("|CANCEL|") && !hardcore.startsWith("Cancel|"));
		String tooHigh = top(value(play(EdgeCases.stackedEntranceWarnings(boss("leviathan"), Scenario.Account.HARDCORE,
			Scenarios.Crystal.ACTIVE)), "hover entrance without the six-hour warning", "menu"));
		assertTrue(tooHigh, tooHigh.contains("too high"));
		String regular = top(value(play(EdgeCases.stackedEntranceWarnings(boss("leviathan"), Scenario.Account.REGULAR,
			Scenarios.Crystal.INACTIVE)), "hover entrance without the six-hour warning", "menu"));
		assertFalse(regular, regular.contains("|CANCEL|"));
	}

	/** The Inferno's entrance warns, and its crystal limit can be set, with bosses switched off. */
	@Test
	public void theInfernoLimitCanBeSetWithBossesSwitchedOff() throws Exception
	{
		Trace trace = play(EdgeCases.tzhaarEntranceOutsideTheSelectedRegions());
		assertTrue("The area type settings do not hide entrances", top(value(trace, "hover the entrance", "menu")).contains("|CANCEL|"));
		assertTrue(value(trace, "right-click the entrance", "menu").contains("Set crystal limit"));
		assertTrue(top(value(trace, "hover the entrance with bosses on", "menu")).contains("|CANCEL|"));
	}

	@Test
	public void aNotificationSwitchedOffWaitsUntilItIsSwitchedOn() throws Exception
	{
		Trace trace = play(EdgeCases.notificationsHeldWhileSwitchedOff());
		assertFalse(value(trace, "tick", 1, "out").contains("missing"));
		assertTrue(value(trace, "tick 1/2", 2, "out").contains("You are missing an escape crystal!"));
	}

	@Test
	public void notificationsWaitForCombat() throws Exception
	{
		Trace trace = play(EdgeCases.notificationsHeldUntilCombat());
		assertEquals("", value(trace, "tick", 1, "out"));
		assertTrue(value(trace, "tick 1/3", "out").contains("missing"));
		assertTrue(value(trace, "tick 2/3", "out").contains("inactive"));
	}

	@Test
	public void missingIsSentBeforeInactiveOneATick() throws Exception
	{
		Trace trace = play(EdgeCases.missingAndInactiveOnTheSameTick());
		assertEquals("notify You are missing an escape crystal!", value(trace, "tick", 1, "out"));
		assertEquals("notify Your escape crystal is inactive!", value(trace, "tick 1/3", "out"));
	}
}
