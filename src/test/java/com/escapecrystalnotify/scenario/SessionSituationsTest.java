package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.scenario.simulation.FakeGame;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.gameval.AnimationID;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Situations over a session that no single rule names: the crystal used or only moved during a teleport, another
 * account or settings profile taking over, and the plugin restarting part way through a countdown.
 */
public class SessionSituationsTest
{
	static final Config TELEPORT_NPC = Config.DEFAULTS.set("enableTeleportNpc", true);

	/**
	 * Using the crystal shows the teleport NPC, and the crystal gone from the inventory raises nothing while the
	 * player is still where they used it: "missing" is raised on entering, not on losing the crystal inside.
	 */
	@Test
	public void usingTheCrystalShowsTheTeleportNpcAndRaisesNothing() throws Exception
	{
		try (Game game = Game.start(Player.HC_ACTIVE_NO_QUESTS, TELEPORT_NPC))
		{
			game.loginAt(Places.CERBERUS).ticks(3);
			int used = game.now();
			game.animation(AnimationID.HUMAN_CASTTELEPORT).frame();
			assertFalse("before the crystal goes", game.drew("TeleportNpcOverlay"));
			game.crystal(Crystal.MISSING).frame();
			assertTrue("once the crystal goes", game.drew("TeleportNpcOverlay"));
			game.ticks(3);
			assertEquals(List.of(), game.sentAfter(used));
		}
	}

	/**
	 * Moving the crystal from the inventory to the worn items during a teleport, even mid-fight, is not using it:
	 * the teleport NPC stays hidden and nothing is raised.
	 */
	@Test
	public void movingTheCrystalIsNotUsingIt() throws Exception
	{
		try (Game game = Game.start(Player.HC_ACTIVE_NO_QUESTS, TELEPORT_NPC))
		{
			game.loginAt(Places.CERBERUS).fight().ticks(3);
			int moved = game.now();
			game.animation(AnimationID.HUMAN_CASTTELEPORT).frame();
			game.crystal(Crystal.EQUIPPED).frame();
			assertFalse(game.drew("TeleportNpcOverlay"));
			game.ticks(3);
			assertEquals(List.of(), game.sentAfter(moved));
		}
	}

	/**
	 * Another account logging in where the player stands is read afresh: a regular account is left alone with
	 * "hardcore only" on, and the Fight Caves warn only a group hardcore account.
	 */
	@Test
	public void anotherAccountLoggingInIsReadAfresh() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS))
		{
			game.loginAt(Places.CERBERUS).ticks(3);
			StringBuilder journey = new StringBuilder("HC at Cerberus " + game.sentAfter(0));
			for (Account account : List.of(Account.REGULAR, Account.HARDCORE))
			{
				int since = game.now();
				game.switchAccount(account).ticks(3);
				journey.append("; ").append(account).append(" at Cerberus ").append(game.sentAfter(since));
			}
			game.teleportTo(Places.FIGHT_CAVES).ticks(3);
			for (Account account : List.of(Account.GROUP_HARDCORE, Account.HARDCORE))
			{
				int since = game.now();
				game.switchAccount(account).ticks(3);
				journey.append("; ").append(account).append(" at the Fight Caves ").append(game.sentAfter(since));
			}
			assertEquals("HC at Cerberus [missing, inactive]; main at Cerberus []; HC at Cerberus [missing, inactive]; "
				+ "HCGIM at the Fight Caves [missing, inactive]; HC at the Fight Caves []", journey.toString());
		}
	}

	/**
	 * Switching to a settings profile with other settings applies them at once: here one that warns in raids, while
	 * standing in one, and one with a lower crystal limit, while standing at the boss's entrance.
	 */
	@Test
	public void anotherSettingsProfileAppliesAtOnce() throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS.without(com.escapecrystalnotify.location.areas.AreaType.RAID)))
		{
			game.loginAt(Places.THEATRE_OF_BLOOD).ticks(3);
			assertEquals("raids off", List.of(), game.sentAfter(0));
			int switched = game.now();
			game.switchProfile("raids", Map.of("displayRaids", true)).ticks(3);
			assertEquals("raids on", List.of(Notice.MISSING, Notice.INACTIVE), game.sentAfter(switched));
		}

		AreaTable table = new AreaTable(List.of(EntranceSituationsTest.boss("limited", SyntheticAreas.FIRST_SPARE_REGION,
			EntranceDefinition.object(61001))));
		// The crystal is set to 3 seconds.
		Config config = EntranceSituationsTest.CONFIG.set("maximumSeconds_limited", 10);
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(EntrancesTest.UNDER_LIMIT), config, table))
		{
			game.loginAt(EntranceSituationsTest.standing("by the entrance", EntranceSituationsTest.MIDDLE));
			game.spawn("door", FakeGame.Kind.GAME_OBJECT, 61001, EntranceSituationsTest.MIDDLE.dx(2)).ticks(2);
			assertEquals("limit 10 seconds", Map.of(), game.entranceHighlights());
			game.switchProfile("strict", Map.of("maximumSeconds_limited", 2)).tick();
			assertEquals("limit 2 seconds", Map.of("door", EntranceSituationsTest.HIGH_FILL), game.entranceHighlights());
		}
	}

	/** Restarting the plugin part way through a countdown sends the time-remaining warning when it would have anyway. */
	@Test
	public void restartingMidCountdownKeepsTheCountdown() throws Exception
	{
		Player player = Player.HC_ACTIVE_NO_QUESTS.with(Crystal.ACTIVE.delay(20));
		Config config = Config.DEFAULTS.timeRemaining(5, InactivityTimeFormat.GAME_TICKS);
		List<String> uninterrupted;
		try (Game game = Game.start(player, config))
		{
			game.loginAt(Places.CERBERUS).ticks(30);
			uninterrupted = timesRemaining(game);
		}
		try (Game game = Game.start(player, config))
		{
			game.loginAt(Places.CERBERUS).ticks(8).restartPlugin().ticks(22);
			assertEquals(uninterrupted, timesRemaining(game));
		}
		assertEquals("the uninterrupted game warns once", 1, uninterrupted.size());
	}

	private static List<String> timesRemaining(Game game)
	{
		return game.sent().stream().filter(s -> s.notice == Notice.TIME_REMAINING).map(Game.Sent::toString)
			.collect(Collectors.toList());
	}
}
