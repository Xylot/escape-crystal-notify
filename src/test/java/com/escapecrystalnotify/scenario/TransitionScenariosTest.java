package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.scenario.Player.Combat;
import com.escapecrystalnotify.util.Chunks;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * What changes over time rather than with where the player stands: walking in, staying, leaving and coming back,
 * moving between warning regions, and notifications held until combat. See docs/scenario-tests-plan.md, Part 2 C.
 */
public class TransitionScenariosTest
{
	/** The region west of Cerberus's lair, where no area applies. */
	private static final Place WEST_OF_CERBERUS = Place.region("west of Cerberus", Places.CERBERUS.regionId() - 256, null);

	@Test
	public void enablingMissingWhileInsideDeliversThePendingWarningOnce() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS.set("notifyMissing", false)))
		{
			game.login().teleportTo(Places.CERBERUS).ticks(3);
			assertTrue(game.sent().stream().noneMatch(sent -> sent.notice == Notice.MISSING));
			int before = game.now();
			game.change("notifyMissing", true).ticks(3);
			assertEquals(List.of(Notice.MISSING), game.sentAfter(before));
		}
	}

	@Test
	public void theRegionWestOfCerberusIsInNoArea()
	{
		com.escapecrystalnotify.location.areas.Place where = new com.escapecrystalnotify.location.areas.Place(
			WEST_OF_CERBERUS.regionId(), Chunks.id(WEST_OF_CERBERUS.point), 0, 0, false);
		assertTrue(AreaTable.supported().getDefinitions().stream().noneMatch(area -> area.partAt(where, id -> 0) != null));
	}

	/** Walking 64 tiles east over 8 ticks crosses into Cerberus's region on the fourth. */
	@Test
	public void walkingInNotifiesOnTheFirstTickInside() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS))
		{
			game.loginAt(WEST_OF_CERBERUS).tick();
			int start = game.now();
			game.walkTo(Places.CERBERUS, 8);
			assertEquals(List.of("missing@4", "inactive@5"), relative(game, start));
		}
	}

	@Test
	public void stayingNotifiesOnlyOnce() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS))
		{
			game.loginAt(Places.CERBERUS).ticks(50);
			assertEquals(List.of(Notice.MISSING, Notice.INACTIVE), game.sentAfter(0));
		}
	}

	@Test
	public void leavingAndComingBackNotifiesAgain() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS))
		{
			game.loginAt(Places.CERBERUS).ticks(3);
			int left = game.now();
			game.walkTo(WEST_OF_CERBERUS, 4).walkTo(Places.CERBERUS, 4).ticks(2);
			assertEquals(List.of(Notice.MISSING, Notice.INACTIVE), game.sentAfter(left));
		}
	}

	@Test
	public void movingBetweenWarningRegionsDoesNotNotifyAgain() throws Exception
	{
		try (Game game = Game.start(Player.HCGIM_NO_CRYSTAL, Config.DEFAULTS))
		{
			game.loginAt(Places.FIGHT_CAVES).ticks(3);
			int moved = game.now();
			game.teleportTo(Places.INFERNO).ticks(3);
			assertEquals(List.of(), game.sentAfter(moved));
		}
	}

	/** For a hardcore account the Fight Caves are safe, so going there counts as leaving. */
	@Test
	public void aSafeRegionBetweenWarningRegionsCountsAsLeaving() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS))
		{
			game.loginAt(Places.CERBERUS).ticks(3);
			int left = game.now();
			game.teleportTo(Places.FIGHT_CAVES).ticks(3);
			assertEquals("in the Fight Caves", List.of(), game.sentAfter(left));
			game.teleportTo(Places.CERBERUS).ticks(3);
			assertEquals(List.of(Notice.MISSING, Notice.INACTIVE), game.sentAfter(left));
		}
	}

	@Test
	public void notificationsWaitForCombat() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Combat.OUT_OF_COMBAT), Config.DEFAULTS))
		{
			game.loginAt(Places.CERBERUS).ticks(5);
			assertEquals("before combat", List.of(), game.sentAfter(0));
			int fought = game.now();
			game.fight().ticks(2);
			assertEquals(List.of("missing@1", "inactive@2"), relative(game, fought));
		}
	}

	@Test
	public void leavingBeforeCombatDropsWhatWasWaiting() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Combat.OUT_OF_COMBAT), Config.DEFAULTS))
		{
			game.loginAt(Places.CERBERUS).ticks(3);
			game.teleportTo(Places.NOWHERE).tick().fight().ticks(3);
			assertEquals(List.of(), game.sentAfter(0));
		}
	}

	/** Each notification since the tick, with how many ticks after it it came. */
	private static List<String> relative(Game game, int since)
	{
		return game.sent().stream().filter(s -> s.tick > since).map(s -> s.notice + "@" + (s.tick - since))
			.collect(java.util.stream.Collectors.toList());
	}
}
