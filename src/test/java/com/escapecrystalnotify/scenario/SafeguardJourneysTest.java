package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.scenario.simulation.FakeGame;
import com.escapecrystalnotify.scenario.simulation.MenuSpec;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Safeguards over a journey rather than at one spot: in and out of a fight and on to a second safeguarded boss, and
 * the six-hour warning coming due while the player waits in a lobby.
 */
public class SafeguardJourneysTest
{
	static final Player PLAYER = Player.of(Account.HARDCORE).with(SafeguardsTest.READY);

	/**
	 * Lobby, fight, lobby, then a second boss's lobby and fight: logout is blocked only in a fight, and by that
	 * boss's own setting, and each lobby shows its panel with the six-hour warning, by that boss's own setting.
	 */
	@Test
	public void lobbyFightLobbyThenASecondBoss() throws Exception
	{
		assertTrue("two safeguarded bosses to walk between", Bosses.ALL.size() >= 2);
		Bosses.Boss first = Bosses.ALL.get(0);
		Bosses.Boss second = Bosses.ALL.get(1);
		Config config = Config.DEFAULTS
			.set(first.key + "LogoutSafeguardMode", SafeguardAccountType.DISABLED)
			.set(first.key + "SixHourMode", SafeguardAccountType.ALWAYS)
			.set(first.key + "SixHourWarningTicks", 1)
			.set(second.key + "LogoutSafeguardMode", SafeguardAccountType.ALWAYS)
			.set(second.key + "SixHourMode", SafeguardAccountType.DISABLED)
			.set(second.key + "SixHourWarningTicks", 1);
		try (Game game = Game.start(PLAYER, config))
		{
			game.loginAt(Place.region("start", Places.NOWHERE.regionId(), null));
			List<String> journey = new ArrayList<>();
			lobby(game, first);
			journey.add(first.name + " lobby: " + seen(game));
			game.teleportTo(SafeguardsTest.at("fight", first.fight)).tick();
			journey.add(first.name + " fight: " + seen(game));
			lobby(game, first);
			journey.add(first.name + " lobby again: " + seen(game));
			lobby(game, second);
			journey.add(second.name + " lobby: " + seen(game));
			game.teleportTo(SafeguardsTest.at("fight", second.fight)).tick();
			journey.add(second.name + " fight: " + seen(game));
			assertEquals(List.of(
				first.name + " lobby: logout allowed, six-hour warning",
				first.name + " fight: logout allowed, no six-hour warning",
				first.name + " lobby again: logout allowed, six-hour warning",
				second.name + " lobby: logout allowed, no six-hour warning",
				second.name + " fight: logout blocked, no six-hour warning"), journey);
		}
	}

	/** Waiting in the lobby as the login reaches the warning time brings the six-hour warning up there and then. */
	@Test
	public void theSixHourWarningComesDueInTheLobby() throws Exception
	{
		Bosses.Boss boss = Bosses.ALL.get(0);
		Config config = Config.DEFAULTS
			.set(boss.key + "SixHourMode", SafeguardAccountType.ALWAYS)
			.set(boss.key + "SixHourWarningTicks", 10);
		try (Game game = Game.start(PLAYER, config))
		{
			game.loginAt(Place.region("start", Places.NOWHERE.regionId(), null));
			lobby(game, boss);
			List<String> waiting = new ArrayList<>();
			waiting.add("on arriving: " + seen(game) + ", " + entranceMenu(game, boss));
			game.ticks(10);
			waiting.add("after waiting: " + seen(game) + ", " + entranceMenu(game, boss));
			assertEquals(List.of(
				"on arriving: logout allowed, no six-hour warning, Enter",
				"after waiting: logout allowed, six-hour warning, " + SafeguardsTest.MESSAGE), waiting);
		}
	}

	@Test
	public void disconnectCountsTowardsTheLobbyWarning() throws Exception
	{
		Bosses.Boss boss = Bosses.ALL.get(0);
		Config config = Config.DEFAULTS.set(boss.key + "SixHourMode", SafeguardAccountType.ALWAYS)
			.set(boss.key + "SixHourWarningTicks", 10);
		try (Game game = Game.start(PLAYER, config))
		{
			game.login();
			lobby(game, boss);
			assertEquals("logout allowed, no six-hour warning", seen(game));
			game.reconnectAfter(20).tick();
			assertEquals("logout allowed, six-hour warning", seen(game));
		}
	}

	@Test
	public void disablingCrystalMenuWarningsLeavesTheSixHourWarning() throws Exception
	{
		Bosses.Boss boss = Bosses.ALL.stream().filter(b -> b.key.equals("leviathan")).findFirst().orElseThrow();
		Config config = Config.DEFAULTS.set("leviathanSixHourMode", SafeguardAccountType.ALWAYS)
			.set("leviathanSixHourWarningTicks", 1).set("deprioritizedMenuText", "Crystal off");
		try (Game game = Game.start(PLAYER.with(Crystal.INACTIVE), config))
		{
			game.login();
			lobby(game, boss);
			assertTrue(entranceMenu(game, boss).contains("Crystal off"));
			game.change("displayEntranceOverlay", false).tick();
			assertTrue(entranceMenu(game, boss).contains("Crystal off"));
			game.change("deprioritizeEntranceEnterOption", false).tick();
			assertEquals(SafeguardsTest.MESSAGE, entranceMenu(game, boss));
		}
	}

	/** Arrives in the boss's lobby, beside its entrance. */
	private static void lobby(Game game, Bosses.Boss boss)
	{
		game.teleportTo(SafeguardsTest.at("lobby", boss.entrance.dx(1)));
		game.spawn("entrance", boss.entranceIsNpc ? FakeGame.Kind.NPC : FakeGame.Kind.GAME_OBJECT, boss.entranceId, boss.entrance)
			.ticks(2);
	}

	private static String seen(Game game) throws ReflectiveOperationException
	{
		boolean warned = SafeguardsTest.panel(game.displays().get("SafeguardPanel")).contains(Rules.PanelPart.SIX_HOUR_WARNING);
		return (SafeguardsTest.logoutBlocked(game) ? "logout blocked" : "logout allowed")
			+ (warned ? ", six-hour warning" : ", no six-hour warning");
	}

	/** The top of the entrance's menu: "Enter", or what the safeguard put there. */
	private static String entranceMenu(Game game, Bosses.Boss boss)
	{
		MenuSpec enter = boss.entranceIsNpc ? MenuSpec.npc("Enter", boss.name, boss.entranceId) : MenuSpec.object("Enter", boss.entranceId);
		String top = EntrancesTest.plain(game.hover(MenuSpec.cancel(), MenuSpec.walkHere(), enter).get(0));
		return top.startsWith("Enter") ? "Enter" : top;
	}
}
