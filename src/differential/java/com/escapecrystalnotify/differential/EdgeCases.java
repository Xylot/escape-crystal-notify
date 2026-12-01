package com.escapecrystalnotify.differential;

import java.util.List;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.widgets.InterfaceID;
import static com.escapecrystalnotify.differential.FakeGame.Kind.GAME_OBJECT;
import static com.escapecrystalnotify.differential.FakeGame.Kind.NPC;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.cancel;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.groundItem;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.npc;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.object;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.objectNamed;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.walkHere;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.widget;

/**
 * Edge cases found in review: region loads that keep NPCs, entrance IDs shared by several objects or by menu
 * entries that are not entrances, menu entries without a widget, lost connections and starting mid-session.
 * They play like any other scenario, so both versions are compared on them. {@link KnownBugTest} also plays
 * them through the working tree and checks what it should do, which for some is not yet what it does.
 */
final class EdgeCases
{
	/** The Nightmare entrance NPC, in region 15256. */
	static final int[] NIGHTMARE_ENTRY = Catalog.chunkCentre(974019);
	/** The Dagannoth Kings ladder, the only one of its ID that is an entrance. */
	static final int[] DKS_LADDER = Catalog.chunkCentre(487969);
	static final int[] WHISPERER_ARENA = Catalog.regionCentre(10595);
	static final int[] COX_LOBBY = Catalog.regionCentre(12889);
	static final int[] INFERNO = Catalog.chunkCentre(637567);
	static final int[] LEVIATHAN_LOBBY = Catalog.chunkCentre(525092);
	static final int[] LEVIATHAN_FIGHT = Catalog.regionCentre(8291);
	/** A small six-hour warning time, so a few ticks reach it. */
	static final int WARNING_TICKS = 100;
	/** A world on the world switcher, whose entries the logout safeguard moves down. */
	static final int WORLD_SWITCHER_ENTRY = (InterfaceID.WORLD_SWITCHER << 16) | 18;

	private EdgeCases()
	{
	}

	static List<Scenario> all()
	{
		return List.of(nightmareEntryKeptThroughALoadFromNextDoor(), whispererKeptThroughAReload(),
			oneDoorwayDespawns(), groundItemWithAnEntrancesId(), anotherLadderWithTheEntrancesId(),
			switchEntries(), sixHourWarningAfterALostConnection(), sixHourWarningWhenStartedMidSession(),
			sixHourWarningEarlyInASession());
	}

	private static Scenario base(String name, Scenario.Account account, Scenarios.Crystal crystal)
	{
		return Scenario.named("edge " + name).account(account).startAt(Sweeps.NEUTRAL.getX(), Sweeps.NEUTRAL.getY(), 0)
			.before(Scenarios.crystal(crystal)).before(g -> g.setHealthScale(30));
	}

	/**
	 * The player stands just south of the Nightmare lobby with its entrance NPC in view, then walks north far
	 * enough that a new scene loads. On the last tick before the load the player was in region 15255, not the
	 * lobby. The NPC stays in the scene and sends no spawn event.
	 */
	static Scenario nightmareEntryKeptThroughALoadFromNextDoor()
	{
		int x = NIGHTMARE_ENTRY[0];
		int y = NIGHTMARE_ENTRY[1];
		int southOfLobby = (y & ~63) - 4;
		return base("nightmare entry kept through a load from next door", Scenario.Account.HARDCORE, Scenarios.Crystal.INACTIVE)
			.arrive(x + 1, southOfLobby, 0)
			.spawn("entry", NPC, NpcID.NIGHTMARE_ENTRY_READY, x, y, 0)
			.tick()
			.step("walk into the lobby, loading a new scene", d -> d.reloadAround(new WorldPoint(x + 1, y - 2, 0)))
			.tick()
			.hover("entry", cancel(), walkHere(), npc("Enter", "entry", NpcID.NIGHTMARE_ENTRY_READY));
	}

	/** The Whisperer's entrance NPC has no reload recheck; the scene reloads with it still there. */
	static Scenario whispererKeptThroughAReload()
	{
		int[] arena = WHISPERER_ARENA;
		return base("whisperer kept through a reload", Scenario.Account.HARDCORE, Scenarios.Crystal.INACTIVE)
			.arrive(arena[0], arena[1], 0)
			.spawn("whisperer", NPC, NpcID.WHISPERER_SPAWN, arena[0] + 2, arena[1], 0)
			.tick()
			.step("scene reloads with the NPC still there", Driver::reloadKeepingScene)
			.tick()
			.hover("whisperer", cancel(), walkHere(), npc("Disturb", "whisperer", NpcID.WHISPERER_SPAWN));
	}

	/** Two raid doorways share an ID and a region; one despawns and the other is still there. */
	static Scenario oneDoorwayDespawns()
	{
		int[] lobby = COX_LOBBY;
		int id = ObjectID.RAIDS_DOORWAY;
		return base("one doorway of two despawns", Scenario.Account.GROUP_HARDCORE, Scenarios.Crystal.ACTIVE)
			.arrive(lobby[0], lobby[1], 0)
			.spawn("near", GAME_OBJECT, id, lobby[0] + 2, lobby[1], 0)
			.spawn("far", GAME_OBJECT, id, lobby[0] + 9, lobby[1], 0)
			.tick()
			.despawn("far")
			.tick()
			.hover("the doorway still there", cancel(), walkHere(), objectNamed("Pass", id, "near"));
	}

	/** An item on the ground whose item ID equals the Inferno entrance's object ID. */
	static Scenario groundItemWithAnEntrancesId()
	{
		int[] inferno = INFERNO;
		// The Inferno only costs group hardcore and Hardcore Main accounts their status.
		return base("ground item with an entrance's id", Scenario.Account.GROUP_HARDCORE, Scenarios.Crystal.INACTIVE)
			.arrive(inferno[0] + 1, inferno[1], 0)
			.spawn("inferno", GAME_OBJECT, ObjectID.INFERNO_ENTRANCE, inferno[0], inferno[1], 0)
			.tick()
			.hover("the entrance", cancel(), walkHere(), object("Jump-in", ObjectID.INFERNO_ENTRANCE))
			.hover("the item", cancel(), walkHere(), groundItem("Take", ObjectID.INFERNO_ENTRANCE))
			.rightClick("the item", cancel(), walkHere(), groundItem("Take", ObjectID.INFERNO_ENTRANCE));
	}

	/**
	 * The Dagannoth Kings entrance is one ladder of an ID that other ladders nearby share. Only the one in the
	 * entrance's chunk is an entrance; the next one along is not.
	 */
	static Scenario anotherLadderWithTheEntrancesId()
	{
		int[] ladder = DKS_LADDER;
		int id = ObjectID.DAGEXP_BOSSROOMLADDER_DOWN;
		return base("another ladder with the entrance's id", Scenario.Account.HARDCORE, Scenarios.Crystal.INACTIVE)
			.arrive(ladder[0] + 1, ladder[1], 0)
			.spawn("entrance", GAME_OBJECT, id, ladder[0], ladder[1], 0)
			.spawn("other", GAME_OBJECT, id, ladder[0] + 16, ladder[1], 0)
			.tick()
			.hover("the entrance ladder", cancel(), walkHere(), objectNamed("Climb-down", id, "entrance"))
			.hover("the other ladder", cancel(), walkHere(), objectNamed("Climb-down", id, "other"))
			.rightClick("the other ladder", cancel(), walkHere(), objectNamed("Climb-down", id, "other"));
	}

	/**
	 * Logout is blocked in the Leviathan fight. A world switcher entry called "Switch" is moved down; a "Switch"
	 * option that is not on an interface, such as one on an object, has no widget at all.
	 */
	static Scenario switchEntries()
	{
		int[] fight = LEVIATHAN_FIGHT;
		return base("switch entries", Scenario.Account.HARDCORE, Scenarios.Crystal.ACTIVE)
			.setting("leviathanLogoutSafeguardMode", "ALWAYS")
			.arrive(fight[0], fight[1], 0)
			.hover("world switcher entry", cancel(), widget("Switch", WORLD_SWITCHER_ENTRY))
			.hover("switch on an object", cancel(), walkHere(), object("Switch", ObjectID.INFERNO_ENTRANCE + 1));
	}

	/**
	 * The connection drops for longer than the warning time and comes back. The server counted that time
	 * towards the six-hour logout, but the client received no ticks while it was gone.
	 */
	static Scenario sixHourWarningAfterALostConnection()
	{
		int[] lobby = LEVIATHAN_LOBBY;
		return base("six-hour warning after a lost connection", Scenario.Account.HARDCORE, Scenarios.Crystal.ACTIVE)
			.setting("leviathanSixHourWarningTicks", WARNING_TICKS)
			.arrive(lobby[0], lobby[1], 0)
			.ticks(2)
			.step("connection lost and back", d -> d.connectionLost(WARNING_TICKS * 2))
			.tick();
	}

	/**
	 * The plugin starts while the player has been logged in for a time it cannot know, then the warning time
	 * passes.
	 */
	static Scenario sixHourWarningWhenStartedMidSession()
	{
		int[] lobby = LEVIATHAN_LOBBY;
		return base("six-hour warning when started mid-session", Scenario.Account.HARDCORE, Scenarios.Crystal.ACTIVE)
			.startedWhileLoggedIn()
			.startAt(lobby[0], lobby[1], 0)
			.setting("leviathanSixHourWarningTicks", WARNING_TICKS)
			.ticks(2)
			.step("idle past the warning time", d ->
			{
				for (int i = 0; i < WARNING_TICKS; i++) d.tick();
			});
	}

	/** A normal login: the warning stays hidden until the warning time has passed. */
	static Scenario sixHourWarningEarlyInASession()
	{
		int[] lobby = LEVIATHAN_LOBBY;
		return base("six-hour warning early in a session", Scenario.Account.HARDCORE, Scenarios.Crystal.ACTIVE)
			.setting("leviathanSixHourWarningTicks", WARNING_TICKS)
			.arrive(lobby[0], lobby[1], 0)
			.ticks(2)
			.step("idle past the warning time", d ->
			{
				for (int i = 0; i < WARNING_TICKS; i++) d.tick();
			});
	}
}
