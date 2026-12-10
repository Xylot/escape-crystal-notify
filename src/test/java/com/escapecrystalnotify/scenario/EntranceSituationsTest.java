package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.scenario.simulation.FakeGame;
import com.escapecrystalnotify.scenario.simulation.MenuSpec;
import com.escapecrystalnotify.location.entrances.EntranceDirection;
import com.escapecrystalnotify.util.Chunks;
import java.util.stream.Collectors;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaBuilder;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.testing.Tiles;
import java.util.List;
import java.util.Map;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Situations at entrances that no rule names but players meet: several entrances in sight at once, copies of one
 * entrance, entrances seen from the next region or inside an instance, and entrances coming and going as the scene
 * loads and NPCs change. Played through the plugin on made-up bosses, so each situation is exactly as written.
 */
public class EntranceSituationsTest
{
	/** The region every made-up boss's entrance is in, and where the player stands. */
	static final int ENTRANCE_REGION = SyntheticAreas.ENTRANCE_REGION;
	static final WorldPoint MIDDLE = Tiles.regionCentre(ENTRANCE_REGION);
	static final String FILL = DisplaysTest.hex(EntrancesTest.FILL);
	static final String HIGH_FILL = DisplaysTest.hex(EntrancesTest.HIGH_FILL);
	static final String PRIORITIZED_FILL = DisplaysTest.hex(EntrancesTest.PRIORITIZED_FILL);

	/** Every entrance warning switched on, each drawn in its own colour. */
	static final Config CONFIG = EntrancesTest.switches(Config.DEFAULTS, true);

	/** A made-up boss with its own region, entered through this entrance in {@link #ENTRANCE_REGION}. */
	static AreaDefinition boss(String name, int ownRegion, EntranceDefinition entrance)
	{
		return AreaBuilder.boss(name).regions(ownRegion).build(name, entrance.regions(ENTRANCE_REGION), null);
	}

	static Place standing(String name, WorldPoint point)
	{
		return SafeguardsTest.at(name, point);
	}

	/** Several bosses' entrances in one region are all highlighted, each for its own boss. */
	@Test
	public void everyBossEntranceInARegionIsHighlighted() throws Exception
	{
		AreaTable table = new AreaTable(List.of(
			boss("first", SyntheticAreas.FIRST_SPARE_REGION, EntranceDefinition.object(61001)),
			boss("second", SyntheticAreas.FIRST_SPARE_REGION + 1, EntranceDefinition.object(61002)),
			boss("third", SyntheticAreas.FIRST_SPARE_REGION + 2, EntranceDefinition.npc(61003))));
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG, table))
		{
			game.loginAt(standing("among the entrances", MIDDLE));
			game.spawn("first", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(-3))
				.spawn("second", FakeGame.Kind.GAME_OBJECT, 61002, MIDDLE.dx(3))
				.spawn("third", FakeGame.Kind.NPC, 61003, MIDDLE.dy(3)).ticks(2);
			assertEquals(Map.of("first", FILL, "second", FILL, "third", FILL), game.entranceHighlights());
		}
	}

	/** Bosses side by side warn by their own limits: one set above the crystal, one below it. */
	@Test
	public void entrancesSideBySideWarnByTheirOwnLimits() throws Exception
	{
		AreaTable table = new AreaTable(List.of(
			boss("strict", SyntheticAreas.FIRST_SPARE_REGION, EntranceDefinition.object(61001)),
			boss("lenient", SyntheticAreas.FIRST_SPARE_REGION + 1, EntranceDefinition.object(61002))));
		// The crystal is set to 3 seconds.
		Config config = CONFIG.set("maximumSeconds_strict", 2).set("maximumSeconds_lenient", 10);
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(EntrancesTest.UNDER_LIMIT), config, table))
		{
			game.loginAt(standing("between them", MIDDLE));
			game.spawn("strict", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(-1))
				.spawn("lenient", FakeGame.Kind.GAME_OBJECT, 61002, MIDDLE.dx(1)).ticks(2);
			assertEquals(Map.of("strict", HIGH_FILL), game.entranceHighlights());
		}
	}

	/** Every copy of an entrance is highlighted, unless it is marked closest: then only the nearest, as the player moves. */
	@Test
	public void copiesOfAnEntranceAreAllHighlightedUnlessOnlyTheClosestCounts() throws Exception
	{
		for (boolean closest : new boolean[]{false, true})
		{
			EntranceDefinition door = EntranceDefinition.object(61001);
			if (closest) door.closest();
			AreaTable table = new AreaTable(List.of(boss("doors", SyntheticAreas.FIRST_SPARE_REGION, door)));
			try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG, table))
			{
				game.loginAt(standing("west of the middle", MIDDLE.dx(-1)));
				game.spawn("west door", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(-2))
					.spawn("east door", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(2)).ticks(2);
				assertEquals("closest " + closest + ", near the west door",
					closest ? Map.of("west door", FILL) : Map.of("west door", FILL, "east door", FILL), game.entranceHighlights());
				game.walkTo(standing("east of the middle", MIDDLE.dx(1)), 2).tick();
				assertEquals("closest " + closest + ", near the east door",
					closest ? Map.of("east door", FILL) : Map.of("west door", FILL, "east door", FILL), game.entranceHighlights());
			}
		}
	}

	/**
	 * One object ID that is two bosses' entrance, each found in its own chunk, is matched by where it stands: each
	 * copy warns by its own boss's limit and offers that boss's limit.
	 */
	@Test
	public void anIdSharedByTwoBossesIsMatchedByWhereItStands() throws Exception
	{
		// The middle is the first tile of its chunk, so these two are in neighbouring chunks.
		WorldPoint west = MIDDLE.dx(-2), east = MIDDLE.dx(2);
		AreaTable table = new AreaTable(List.of(
			boss("west boss", SyntheticAreas.FIRST_SPARE_REGION, EntranceDefinition.object(61001).foundInChunks(Chunks.id(west))),
			boss("east boss", SyntheticAreas.FIRST_SPARE_REGION + 1, EntranceDefinition.object(61001).foundInChunks(Chunks.id(east)))));
		Config config = CONFIG.set("maximumSeconds_west boss", 2).set("maximumSeconds_east boss", 10);
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(EntrancesTest.UNDER_LIMIT), config, table))
		{
			game.loginAt(standing("between them", MIDDLE));
			game.spawn("west copy", FakeGame.Kind.GAME_OBJECT, 61001, west)
				.spawn("east copy", FakeGame.Kind.GAME_OBJECT, 61001, east).ticks(2);
			assertEquals(Map.of("west copy", HIGH_FILL), game.entranceHighlights());
			assertEquals(List.of("Set crystal limit west boss"), limitOptions(game.rightClick(MenuSpec.cancel(), MenuSpec.walkHere(),
				MenuSpec.objectNamed("Enter", 61001, "west copy"))));
			assertEquals(List.of("Set crystal limit east boss"), limitOptions(game.rightClick(MenuSpec.cancel(), MenuSpec.walkHere(),
				MenuSpec.objectNamed("Enter", 61001, "east copy"))));
		}
	}

	/**
	 * Two entrances in the region the player stands in: the one limited to that region is highlighted, the one
	 * limited to another region is not, though the player's region warns for both.
	 */
	@Test
	public void anEntranceLimitedToRegionsIsHighlightedOnlyWhileThePlayerIsInThem() throws Exception
	{
		AreaTable table = new AreaTable(List.of(
			boss("here", SyntheticAreas.FIRST_SPARE_REGION, EntranceDefinition.object(61001).onlyInRegions(ENTRANCE_REGION)),
			boss("elsewhere", SyntheticAreas.FIRST_SPARE_REGION + 1,
				EntranceDefinition.object(61002).onlyInRegions(SyntheticAreas.FIRST_SPARE_REGION + 5))));
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG, table))
		{
			game.loginAt(standing("by both", MIDDLE));
			game.spawn("here", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(-3))
				.spawn("elsewhere", FakeGame.Kind.GAME_OBJECT, 61002, MIDDLE.dx(3)).ticks(2);
			assertEquals(Map.of("here", FILL), game.entranceHighlights());
		}
	}

	/** Only the entrances the player is not already past warn. */
	@Test
	public void onlyTheEntrancesAheadWarn() throws Exception
	{
		AreaTable table = new AreaTable(List.of(
			boss("behind", SyntheticAreas.FIRST_SPARE_REGION, EntranceDefinition.object(61001).insideWhen(EntranceDirection.EASTWARD)),
			boss("ahead", SyntheticAreas.FIRST_SPARE_REGION + 1, EntranceDefinition.object(61002).insideWhen(EntranceDirection.EASTWARD))));
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG, table))
		{
			game.loginAt(standing("between them", MIDDLE));
			game.spawn("behind", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(-3))
				.spawn("ahead", FakeGame.Kind.GAME_OBJECT, 61002, MIDDLE.dx(3)).ticks(2);
			assertEquals(Map.of("ahead", FILL), game.entranceHighlights());
		}
	}

	/** An entrance inside an instance is matched on the real map, and highlighted. */
	@Test
	public void anEntranceInsideAnInstanceIsHighlighted() throws Exception
	{
		AreaTable table = new AreaTable(List.of(boss("instanced", SyntheticAreas.FIRST_SPARE_REGION, EntranceDefinition.object(61001))));
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG, table))
		{
			game.loginAt(standing("in the instance", MIDDLE).instanced());
			game.spawn("door", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(3)).ticks(2);
			assertEquals(Map.of("door", FILL), game.entranceHighlights());
		}
	}

	/**
	 * A door standing just over the border, in the boss's own region, is highlighted from the entrance's region only
	 * when it is marked to match from any region.
	 */
	@Test
	public void aDoorOverTheBorderIsHighlightedOnlyWhenItMatchesFromAnyRegion() throws Exception
	{
		// The boss's own region is directly south of the entrance's.
		int ownRegion = ENTRANCE_REGION - 1;
		WorldPoint border = new WorldPoint(MIDDLE.getX(), (ENTRANCE_REGION & 0xFF) * 64, 0);
		for (boolean anyRegion : new boolean[]{false, true})
		{
			EntranceDefinition door = EntranceDefinition.object(61001);
			if (anyRegion) door.fromAnyRegion();
			AreaTable table = new AreaTable(List.of(boss("over the border", ownRegion, door)));
			try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG, table))
			{
				game.loginAt(standing("north of the border", border.dy(1)));
				game.spawn("door", FakeGame.Kind.GAME_OBJECT, 61001, border.dy(-2)).ticks(2);
				assertEquals("from any region " + anyRegion, anyRegion ? Map.of("door", FILL) : Map.of(), game.entranceHighlights());
			}
		}
	}

	/**
	 * An entrance that needs an item, as Skotizo's altar needs a full dark totem, only counts while the player
	 * carries it: before they pick it up, and once it is used up, the entrance is not highlighted.
	 */
	@Test
	public void anEntranceNeedingAnItemOnlyCountsWhileThePlayerCarriesIt() throws Exception
	{
		int totem = 61009;
		AreaTable table = new AreaTable(List.of(
			boss("altar boss", SyntheticAreas.FIRST_SPARE_REGION, EntranceDefinition.object(61001).whenCarrying(totem))));
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG, table))
		{
			game.loginAt(standing("by the altar", MIDDLE));
			game.spawn("altar", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(2)).ticks(2);
			assertEquals("without the item", Map.of(), game.entranceHighlights());
			game.pickUp(totem).ticks(2);
			assertEquals("carrying it", Map.of("altar", FILL), game.entranceHighlights());
			game.drop(totem).ticks(2);
			assertEquals("used up", Map.of(), game.entranceHighlights());
		}
	}

	/** Entrances stay highlighted through a scene reload, NPCs included, though NPCs still standing send no spawn. */
	@Test
	public void entrancesStayHighlightedThroughASceneReload() throws Exception
	{
		AreaTable table = new AreaTable(List.of(
			boss("object boss", SyntheticAreas.FIRST_SPARE_REGION, EntranceDefinition.object(61001)),
			boss("npc boss", SyntheticAreas.FIRST_SPARE_REGION + 1, EntranceDefinition.npc(61002))));
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG, table))
		{
			game.loginAt(standing("by the entrances", MIDDLE));
			game.spawn("object", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(-3))
				.spawn("npc", FakeGame.Kind.NPC, 61002, MIDDLE.dx(3)).ticks(2);
			assertEquals("before", Map.of("object", FILL, "npc", FILL), game.entranceHighlights());
			game.reloadScene().ticks(2);
			assertEquals("after", Map.of("object", FILL, "npc", FILL), game.entranceHighlights());
		}
	}

	/** An NPC entrance that changes into something else, or whose boss's fight starts, stops being highlighted. */
	@Test
	public void anEntranceEndsWhenItsNpcChangesOrItsFightStarts() throws Exception
	{
		AreaTable table = new AreaTable(List.of(
			boss("changing", SyntheticAreas.FIRST_SPARE_REGION, EntranceDefinition.npc(61001).goneWhenChanged()),
			boss("fighting", SyntheticAreas.FIRST_SPARE_REGION + 1, EntranceDefinition.object(61002).goneWhenNpcSpawns(61003))));
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), CONFIG, table))
		{
			game.loginAt(standing("by the entrances", MIDDLE));
			game.spawn("changing", FakeGame.Kind.NPC, 61001, MIDDLE.dx(-3))
				.spawn("fighting", FakeGame.Kind.GAME_OBJECT, 61002, MIDDLE.dx(3)).ticks(2);
			assertEquals("before", Map.of("changing", FILL, "fighting", FILL), game.entranceHighlights());
			game.changeNpc("changing", 61009).tick();
			assertEquals("changed", Map.of("fighting", FILL), game.entranceHighlights());
			game.spawn("boss", FakeGame.Kind.NPC, 61003, MIDDLE.dy(6)).tick();
			assertEquals("fight started", Map.of(), game.entranceHighlights());
		}
	}

	/**
	 * With several entrances in sight, hovering each "Enter" shows that entrance's own warning, and right-clicking
	 * offers each boss's limit once, however many copies of its entrance are in the menu.
	 */
	@Test
	public void eachEnterInAMenuGetsItsOwnWarningAndEachBossOneLimit() throws Exception
	{
		AreaTable table = new AreaTable(List.of(
			boss("strict", SyntheticAreas.FIRST_SPARE_REGION, EntranceDefinition.object(61001)),
			boss("lenient", SyntheticAreas.FIRST_SPARE_REGION + 1, EntranceDefinition.object(61002))));
		// The crystal is set to 6 seconds: above both limits.
		Config config = CONFIG.set("maximumSeconds_strict", 2).set("maximumSeconds_lenient", 4);
		try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.ACTIVE.delay(10)), config, table))
		{
			game.loginAt(standing("by the entrances", MIDDLE));
			game.spawn("strict", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(-3))
				.spawn("strict copy", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(-4))
				.spawn("lenient", FakeGame.Kind.GAME_OBJECT, 61002, MIDDLE.dx(3)).ticks(2);
			assertEquals("Crystal setting too high (6s > 2s)", EntrancesTest.plain(game.hover(MenuSpec.cancel(), MenuSpec.walkHere(),
				MenuSpec.objectNamed("Enter", 61002, "lenient"), MenuSpec.objectNamed("Enter", 61001, "strict")).get(0)));
			assertEquals("Crystal setting too high (6s > 4s)", EntrancesTest.plain(game.hover(MenuSpec.cancel(), MenuSpec.walkHere(),
				MenuSpec.objectNamed("Enter", 61001, "strict"), MenuSpec.objectNamed("Enter", 61002, "lenient")).get(0)));
			List<String> menu = game.rightClick(MenuSpec.cancel(), MenuSpec.walkHere(), MenuSpec.objectNamed("Enter", 61001, "strict copy"),
				MenuSpec.objectNamed("Enter", 61002, "lenient"), MenuSpec.objectNamed("Enter", 61001, "strict"));
			assertEquals(List.of("Set crystal limit lenient", "Set crystal limit strict"),
				limitOptions(menu).stream().sorted().collect(Collectors.toList()));
		}
	}

	/** A debug entrance whose ID is a table entrance's keeps the table's rules: here, a prioritized entrance stays so. */
	@Test
	public void aDebugEntranceWithATableIdKeepsTheTablesRules() throws Exception
	{
		AreaTable table = new AreaTable(List.of(boss("prioritized", SyntheticAreas.FIRST_SPARE_REGION,
			EntranceDefinition.object(61001).prioritized())));
		for (boolean listed : new boolean[]{false, true})
		{
			Config config = CONFIG.set("enableDebugMode", true).set("debugEntranceObjects", listed ? "61001" : "").developerMode();
			try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), config, table))
			{
				game.loginAt(standing("by the entrance", MIDDLE));
				game.spawn("door", FakeGame.Kind.GAME_OBJECT, 61001, MIDDLE.dx(3)).ticks(2);
				assertEquals("listed " + listed, Map.of("door", PRIORITIZED_FILL), game.entranceHighlights());
				String top = EntrancesTest.plain(game.hover(MenuSpec.cancel(), MenuSpec.walkHere(), MenuSpec.object("Enter", 61001)).get(0));
				assertTrue("listed " + listed + ": " + top, top.startsWith("Enter"));
			}
		}
	}

	private static List<String> limitOptions(List<String> menu)
	{
		return menu.stream().map(EntrancesTest::plain).filter(entry -> entry.startsWith("Set crystal limit"))
			.collect(Collectors.toList());
	}
}
