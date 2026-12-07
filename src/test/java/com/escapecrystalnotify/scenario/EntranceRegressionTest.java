package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.scenario.simulation.MenuSpec;
import com.escapecrystalnotify.testing.Tiles;
import java.util.List;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import org.junit.Test;
import static com.escapecrystalnotify.scenario.simulation.FakeGame.Kind.GAME_OBJECT;
import static com.escapecrystalnotify.scenario.simulation.FakeGame.Kind.NPC;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EntranceRegressionTest
{
	private static final Config CONFIG = Config.DEFAULTS.set("deprioritizedMenuText", "Crystal off");

	@Test
	public void nightmareAndWhispererWarnOnFirstHoverAfterReload() throws Exception
	{
		WorldPoint nightmare = Tiles.inChunk(974019, 4, 4);
		WorldPoint southOfLobby = new WorldPoint(nightmare.getX() + 1, (nightmare.getY() & ~63) - 4, 0);
		assertNpcReload(NpcID.NIGHTMARE_ENTRY_READY, "Enter", nightmare, southOfLobby, nightmare.dy(-2));
		WorldPoint arena = Tiles.regionCentre(10595);
		assertNpcReload(NpcID.WHISPERER_SPAWN, "Disturb", arena.dx(2), arena, arena);
	}

	private static void assertNpcReload(int id, String option, WorldPoint entrance, WorldPoint start, WorldPoint end) throws Exception
	{
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG))
		{
			game.loginAt(SafeguardsTest.at("approach", start)).spawn("entrance", NPC, id, entrance).tick();
			game.reloadAt(end).tick();
			List<String> menu = game.hover(MenuSpec.cancel(), MenuSpec.walkHere(), MenuSpec.npc(option, "entrance", id));
			assertTrue(menu.toString(), menu.get(0).contains("Crystal off"));
		}
	}

	@Test
	public void infernoOffersTheLimitOnlyOnTheEntranceWithBossesOff() throws Exception
	{
		int id = ObjectID.INFERNO_ENTRANCE;
		WorldPoint entrance = Tiles.inChunk(637567, 4, 4);
		try (Game game = Game.start(Player.HCGIM_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG.set("displayBosses", false)))
		{
			game.loginAt(SafeguardsTest.at("Inferno", entrance.dx(1))).spawn("entrance", GAME_OBJECT, id, entrance).tick();
			MenuSpec jump = MenuSpec.objectNamed("Jump-in", id, "entrance");
			assertTrue(game.hover(MenuSpec.cancel(), jump).get(0).contains("Crystal off"));
			assertTrue(offersLimit(game, jump));
			assertFalse(offersLimit(game, MenuSpec.groundItem("Take", id)));
		}
	}

	@Test
	public void anotherLadderWithTheSameIdHasNoEntranceActions() throws Exception
	{
		int id = ObjectID.DAGEXP_BOSSROOMLADDER_DOWN;
		WorldPoint at = Tiles.inChunk(487969, 4, 4);
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG))
		{
			game.loginAt(SafeguardsTest.at("Dagannoth Kings", at.dx(1))).spawn("entry", GAME_OBJECT, id, at)
				.spawn("other", GAME_OBJECT, id, at.dx(16)).tick();
			MenuSpec entry = MenuSpec.objectNamed("Climb-down", id, "entry");
			MenuSpec other = MenuSpec.objectNamed("Climb-down", id, "other");
			assertTrue(game.hover(MenuSpec.cancel(), entry).get(0).contains("Crystal off"));
			assertFalse(game.hover(MenuSpec.cancel(), other).get(0).contains("Crystal off"));
			assertFalse(offersLimit(game, other));
		}
	}

	private static boolean offersLimit(Game game, MenuSpec target)
	{
		return game.rightClick(MenuSpec.cancel(), target).stream().anyMatch(entry -> entry.contains("Set crystal limit"));
	}
}
