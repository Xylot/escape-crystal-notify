package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.scenario.simulation.FakeGame;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaBuilder;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

/**
 * Situations in moving between places that no single rule names: areas that overlap, changing floor where only one
 * floor counts, and walking between regions the player excluded and included.
 */
public class PlaceSituationsTest
{
	static final int REGION = SyntheticAreas.OWN_REGION;
	static final Place HERE = Place.region("the shared region", REGION, null);
	static final List<Notice> ENTERED = List.of(Notice.MISSING, Notice.INACTIVE);

	/**
	 * Where a safe area and a dangerous one cover the same region, being there warns, whichever comes first in the
	 * table; where a safe area covers a region in which another only warns at its entrance, nothing warns, the
	 * entrance included.
	 */
	@Test
	public void overlappingAreasFollowTheStrongest() throws Exception
	{
		for (boolean safeFirst : new boolean[]{true, false})
		{
			AreaDefinition safe = AreaBuilder.boss("safe").regions(REGION).safe().build("safe", null, null);
			AreaDefinition dangerous = AreaBuilder.boss("dangerous").regions(REGION).build("dangerous", null, null);
			AreaTable table = new AreaTable(safeFirst ? List.of(safe, dangerous) : List.of(dangerous, safe));
			try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS, table))
			{
				game.loginAt(HERE).ticks(3);
				assertEquals("safe and dangerous, safe first " + safeFirst, ENTERED, game.sentAfter(0));
			}

			AreaDefinition lobby = AreaBuilder.boss("lobby boss").regions(SyntheticAreas.FIRST_SPARE_REGION)
				.build("lobby boss", EntranceDefinition.object(61001).regions(REGION).onlyEntranceWarns(), null);
			table = new AreaTable(safeFirst ? List.of(safe, lobby) : List.of(lobby, safe));
			try (Game game = Game.start(Player.HC_NO_CRYSTAL.with(Crystal.INACTIVE), EntranceSituationsTest.CONFIG, table))
			{
				game.loginAt(HERE);
				game.spawn("door", FakeGame.Kind.GAME_OBJECT, 61001, HERE.point.dx(2)).ticks(3);
				assertEquals("safe and entrance-only, safe first " + safeFirst, List.of(), game.sentAfter(0));
				assertEquals("safe and entrance-only, safe first " + safeFirst, Map.of(), game.entranceHighlights());
			}
		}
	}

	/** Where only the ground floor counts, going up and down stairs leaves and enters the area. */
	@Test
	public void changingFloorLeavesAndEntersAnAreaOnOneFloor() throws Exception
	{
		AreaTable table = new AreaTable(List.of(AreaBuilder.boss("ground floor").regions(REGION).onPlane(0)
			.build("ground floor", null, null)));
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, Config.DEFAULTS, table))
		{
			game.loginAt(HERE.onFloor(1)).ticks(3);
			assertEquals("upstairs", List.of(), game.sentAfter(0));
			int down = game.now();
			game.teleportTo(HERE).ticks(3);
			assertEquals("down", ENTERED, game.sentAfter(down));
			int up = game.now();
			game.teleportTo(HERE.onFloor(1)).ticks(3);
			assertEquals("up again", List.of(), game.sentAfter(up));
			int downAgain = game.now();
			game.teleportTo(HERE).ticks(3);
			assertEquals("down again", ENTERED, game.sentAfter(downAgain));
		}
	}

	/**
	 * Walking from a region the player excluded into one they included enters a warning region, and walking back
	 * leaves it; each return to the included region warns again.
	 */
	@Test
	public void walkingBetweenExcludedAndIncludedRegions() throws Exception
	{
		Place excluded = Places.CERBERUS;
		Place included = Place.region("west of Cerberus", Places.CERBERUS.regionId() - 256, null);
		Config config = Config.DEFAULTS.exclude(excluded).include(included);
		try (Game game = Game.start(Player.HC_NO_CRYSTAL, config))
		{
			game.loginAt(excluded).ticks(3);
			List<String> journey = new ArrayList<>();
			journey.add("excluded " + game.sentAfter(0));
			int walked = game.now();
			game.walkTo(included, 8).ticks(2);
			journey.add("included " + game.sentAfter(walked));
			walked = game.now();
			game.walkTo(excluded, 8).ticks(2);
			journey.add("excluded " + game.sentAfter(walked));
			walked = game.now();
			game.walkTo(included, 8).ticks(2);
			journey.add("included " + game.sentAfter(walked));
			assertEquals(List.of("excluded []", "included " + ENTERED, "excluded []", "included " + ENTERED), journey);
		}
	}
}
