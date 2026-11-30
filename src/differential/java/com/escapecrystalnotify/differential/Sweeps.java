package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

/**
 * Scenarios generated from the region tables, so every region, chunk and entrance either version lists is
 * visited by both: the player stands in each one, and each entrance is spawned and approached from every side.
 */
final class Sweeps
{
	static final Scenario.Account[] ACCOUNTS = {
		Scenario.Account.REGULAR, Scenario.Account.HARDCORE, Scenario.Account.GROUP_HARDCORE, Scenario.Account.HARDCORE_MAIN};
	/** Where the player waits between samples: open sea, region 10280, which no table lists. */
	static final WorldPoint NEUTRAL = new WorldPoint(2592, 2592, 0);
	/** The tiles around an entrance the player stands on: on it, then one step to each side. */
	private static final int[][] SIDES = {{0, 0}, {-1, 0}, {1, 0}, {0, -1}, {0, 1}};

	private Sweeps()
	{
	}

	static List<Scenario> all(Catalog catalog)
	{
		List<Scenario> scenarios = new ArrayList<>();
		for (Scenario.Account account : ACCOUNTS)
		{
			scenarios.add(regions(catalog, account, false));
		}
		scenarios.add(regions(catalog, Scenario.Account.HARDCORE, true));
		scenarios.add(regionsWithEveryTypeOff(catalog));
		for (Scenario.Account account : ACCOUNTS)
		{
			for (Arrival arrival : Arrival.values()) scenarios.add(entrances(catalog, account, arrival));
		}
		return scenarios;
	}

	/** Stands in every listed region and chunk, on each floor that matters, with no crystal. The variant flips the region exclusions. */
	static Scenario regions(Catalog catalog, Scenario.Account account, boolean alternate)
	{
		Scenario scenario = Scenario.sweep("sweep regions " + account + (alternate ? " alternate settings" : ""))
			.account(account)
			.before(g -> g.setHealthScale(30))
			.startAt(NEUTRAL.getX(), NEUTRAL.getY(), NEUTRAL.getPlane());
		if (alternate)
		{
			// Every region type is shown by default, so the variant flips the two exclusions instead.
			scenario.setting("excludeSafeForRegularHardcoreRegions", false);
			scenario.setting("excludeZulrahWithEliteDiary", true);
			scenario.before(g -> g.setVarbit(net.runelite.api.Varbits.DIARY_WESTERN_ELITE, 1));
		}
		Set<Integer> regions = new TreeSet<>(catalog.regions);
		regions.addAll(catalog.unlistedRegions(40, 20261129L));
		for (int region : regions)
		{
			List<int[]> tiles = new ArrayList<>();
			tiles.add(Catalog.regionCentre(region));
			for (int chunk : catalog.chunks)
			{
				int[] centre = Catalog.chunkCentre(chunk);
				if (Catalog.regionOf(centre[0], centre[1]) == region) tiles.add(centre);
			}
			Set<Integer> floors = new LinkedHashSet<>();
			floors.add(0);
			for (int floor : catalog.planes.getOrDefault(region, Set.of()))
			{
				floors.add(floor);
				floors.add((floor + 1) % 4);
			}
			for (int[] tile : tiles)
			{
				for (int floor : floors)
				{
					WorldPoint point = new WorldPoint(tile[0], tile[1], floor);
					scenario.quietly("leave", d ->
					{
						d.arrive(NEUTRAL);
						d.tick();
					});
					scenario.step("region " + region + " at " + tile[0] + "," + tile[1] + "," + floor, d ->
					{
						d.arrive(point);
						d.tick();
					});
				}
			}
		}
		return scenario;
	}

	/** How the player reaches each entrance in an entrance sweep. */
	enum Arrival
	{
		/** The region loads, then the entrance spawns. */
		LOADED(""),
		/** The entrance spawns while the region is still loading, as the client sends it. */
		DURING_LOADING(" spawned while loading"),
		/** The entrance is inside a rotated instance. */
		INSTANCE(" in instance");

		final String suffix;

		Arrival(String suffix)
		{
			this.suffix = suffix;
		}
	}

	/** Every region type turned off: nothing should warn anywhere unless a region is added by ID. */
	static Scenario regionsWithEveryTypeOff(Catalog catalog)
	{
		Scenario visits = regions(catalog, Scenario.Account.HARDCORE, false);
		Scenario scenario = Scenario.sweep("sweep regions HARDCORE every type off").account(Scenario.Account.HARDCORE)
			.startAt(NEUTRAL.getX(), NEUTRAL.getY(), NEUTRAL.getPlane())
			.before(g -> g.setHealthScale(30));
		for (String key : List.of("displayBosses", "displayRaids", "displayDungeons", "displayMinigames", "displayTeleportDisabled"))
		{
			scenario.setting(key, false);
		}
		scenario.steps.addAll(visits.steps);
		return scenario;
	}

	/**
	 * Spawns every entrance where the tables say it is and walks the player around it, with an active crystal set
	 * higher than any warning threshold, hovering the entrance's menu at each spot.
	 */
	static Scenario entrances(Catalog catalog, Scenario.Account account, Arrival arrival)
	{
		boolean instanced = arrival == Arrival.INSTANCE;
		Scenario scenario = Scenario.sweep("sweep entrances " + account + arrival.suffix)
			.account(account)
			.startAt(NEUTRAL.getX(), NEUTRAL.getY(), NEUTRAL.getPlane())
			.before(g ->
			{
				g.setHealthScale(30);
				g.setContainer(InventoryID.INV, ItemID.TOB_TELEPORT);
				g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, 1);
				g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, 50);
			});
		for (Catalog.Entrance entrance : catalog.entrances.values())
		{
			Set<Integer> ids = new LinkedHashSet<>();
			ids.add(entrance.ids.get(0));
			ids.add(entrance.ids.get(entrance.ids.size() - 1));
			List<FakeGame.Kind> kinds = new ArrayList<>();
			if (!entrance.type.equals("NPC")) kinds.add(FakeGame.Kind.GAME_OBJECT);
			if (entrance.type.equals("GAME_OBJECT")) kinds.add(FakeGame.Kind.WALL_OBJECT);
			if (!entrance.type.equals("GAME_OBJECT")) kinds.add(FakeGame.Kind.NPC);
			for (int[] tile : tiles(entrance))
			{
				int floor = entrance.plane >= 0 ? entrance.plane
					: catalog.planes.getOrDefault(Catalog.regionOf(tile[0], tile[1]), Set.of(0)).iterator().next();
				WorldPoint at = new WorldPoint(tile[0], tile[1], floor);
				for (int id : ids)
				{
					for (FakeGame.Kind kind : kinds)
					{
						String what = entrance.owner + " " + kind + " " + id + " at " + at.getX() + "," + at.getY() + "," + floor;
						scenario.quietly("load " + what, d ->
						{
							if (arrival == Arrival.DURING_LOADING)
							{
								d.arriveLoading(at, List.of(new Driver.Spawn("entrance", kind, id, at)));
								return;
							}
							if (instanced) d.instance(true, 1, at);
							else d.arrive(at);
							d.spawn("entrance", kind, id, at, FakeGame.TOP_VIEW);
						});
						for (int[] side : SIDES)
						{
							WorldPoint standing = new WorldPoint(at.getX() + side[0], at.getY() + side[1], floor);
							Scenario.MenuSpec enter = kind == FakeGame.Kind.NPC
								? Scenario.MenuSpec.npc("Enter", "entrance", id)
								: Scenario.MenuSpec.object("Enter", id);
							scenario.step(what + " player " + side[0] + "," + side[1], d ->
							{
								d.walk(standing);
								d.tick();
								d.hover(Scenario.MenuSpec.cancel(), Scenario.MenuSpec.walkHere(), enter);
							});
						}
					}
				}
			}
			if (instanced)
			{
				scenario.quietly("leave instance", d -> d.instance(false, 0, NEUTRAL));
			}
		}
		return scenario;
	}

	/** Up to two places an entrance can be: its chunks, else its regions. */
	private static List<int[]> tiles(Catalog.Entrance entrance)
	{
		List<int[]> tiles = new ArrayList<>();
		for (int chunk : entrance.chunks)
		{
			if (tiles.size() == 2) break;
			tiles.add(Catalog.chunkCentre(chunk));
		}
		for (int region : entrance.regions)
		{
			if (tiles.size() == 2) break;
			if (tiles.isEmpty() || entrance.chunks.isEmpty()) tiles.add(Catalog.regionCentre(region));
		}
		return tiles;
	}
}
