package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.runelite.api.GameState;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

/**
 * Random event sequences around the entrances in the tables. Hand-written scenarios only cover the orderings
 * someone thought of; these mix moves, reloads, spawns and despawns, crystal and account changes, settings and
 * menus in any order. Every choice is made from the seed when the scenario is built, so both versions replay
 * exactly the same steps, and a failing seed is rerun with {@code -Ponly="fuzz seed N"}.
 */
final class Fuzzer
{
	static final int SEEDS = Integer.getInteger("differential.fuzzSeeds", 40);
	private static final int STEPS = 80;
	private static final String[] TOGGLES = {"displayBosses", "displayEntranceOverlay", "deprioritizeEntranceEnterOption",
		"showSetCrystalMaximumOption", "requireHardcoreAccountType", "enableInfoBox", "excludeSafeForRegularHardcoreRegions"};

	private Fuzzer()
	{
	}

	static List<Scenario> all(Catalog catalog)
	{
		List<Catalog.Entrance> entrances = new ArrayList<>(catalog.entrances.values());
		List<Scenario> scenarios = new ArrayList<>();
		for (int seed = 1; seed <= SEEDS; seed++) scenarios.add(scenario(seed, entrances));
		return scenarios;
	}

	/** One entity the generator believes is spawned, so despawns, changes and menus only name real ones. */
	private static final class Placed
	{
		final String name;
		final FakeGame.Kind kind;
		final int id;

		Placed(String name, FakeGame.Kind kind, int id)
		{
			this.name = name;
			this.kind = kind;
			this.id = id;
		}
	}

	static Scenario scenario(int seed, List<Catalog.Entrance> entrances)
	{
		Random random = new Random(seed * 7919L);
		Scenario.Account account = Sweeps.ACCOUNTS[random.nextInt(Sweeps.ACCOUNTS.length)];
		Scenario scenario = Scenario.sweep("fuzz seed " + seed + " " + account)
			.account(account)
			.startAt(Sweeps.NEUTRAL.getX(), Sweeps.NEUTRAL.getY(), 0)
			.before(g ->
			{
				g.setHealthScale(30);
				g.setContainer(InventoryID.INV, ItemID.TOB_TELEPORT);
				g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, 1);
				g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, 50);
			});

		Catalog.Entrance entrance = entrances.get(random.nextInt(entrances.size()));
		WorldPoint anchor = anchor(entrance, random);
		List<Placed> placed = new ArrayList<>();
		int nextName = 1;
		boolean instanced = false;

		for (int step = 0; step < STEPS; step++)
		{
			int roll = random.nextInt(100);
			if (roll < 25)
			{
				scenario.tick();
			}
			else if (roll < 38)
			{
				WorldPoint to = near(anchor, random, 3);
				scenario.step("walk to " + describe(to), d ->
				{
					d.walk(to);
					d.tick();
				});
			}
			else if (roll < 46)
			{
				// Another entrance, or back to the same one, reloading the scene on the way.
				if (random.nextInt(3) == 0)
				{
					entrance = entrances.get(random.nextInt(entrances.size()));
					anchor = anchor(entrance, random);
				}
				WorldPoint to = near(anchor, random, 2);
				placed.clear();
				int how = random.nextInt(4);
				boolean instance = how == 3;
				int rotation = random.nextInt(4);
				if (how == 2)
				{
					List<Driver.Spawn> spawns = new ArrayList<>();
					String name = "e" + nextName++;
					FakeGame.Kind kind = kind(entrance, random);
					int id = entrance.ids.get(random.nextInt(entrance.ids.size()));
					spawns.add(new Driver.Spawn(name, kind, id, anchor));
					placed.add(new Placed(name, kind, id));
					scenario.step("load " + describe(to) + " with " + kind + " " + id + " spawned while loading", d ->
					{
						d.arriveLoading(to, spawns);
						d.tick();
					});
				}
				else
				{
					boolean leaveInstance = instanced && !instance;
					scenario.step((instance ? "enter instance rotation " + rotation + " at " : "arrive at ") + describe(to), d ->
					{
						if (instance || leaveInstance) d.instance(instance, rotation, to);
						else d.arrive(to);
						d.tick();
					});
				}
				instanced = instance;
			}
			else if (roll < 56)
			{
				String name = "e" + nextName++;
				FakeGame.Kind kind = kind(entrance, random);
				int id = entrance.ids.get(random.nextInt(entrance.ids.size()));
				WorldPoint at = random.nextInt(4) == 0 ? near(anchor, random, 2) : anchor;
				placed.add(new Placed(name, kind, id));
				scenario.step("spawn " + name + " " + kind + " " + id + " at " + describe(at),
					d -> d.spawn(name, kind, id, at, FakeGame.TOP_VIEW));
			}
			else if (roll < 61 && !placed.isEmpty())
			{
				Placed gone = placed.remove(random.nextInt(placed.size()));
				scenario.despawn(gone.name);
			}
			else if (roll < 63 && !placed.isEmpty())
			{
				Placed changing = placed.get(random.nextInt(placed.size()));
				if (changing.kind == FakeGame.Kind.NPC)
				{
					int newId = changing.id + 1 + random.nextInt(3);
					scenario.step("change " + changing.name + " to " + newId, d -> d.changeNpc(changing.name, newId));
				}
			}
			else if (roll < 71)
			{
				List<Scenario.MenuSpec> menu = new ArrayList<>();
				menu.add(Scenario.MenuSpec.cancel());
				menu.add(Scenario.MenuSpec.walkHere());
				if (!placed.isEmpty())
				{
					Placed target = placed.get(random.nextInt(placed.size()));
					menu.add(target.kind == FakeGame.Kind.NPC ? Scenario.MenuSpec.npc("Enter", target.name, target.id)
						: Scenario.MenuSpec.object("Enter", target.id));
				}
				else
				{
					menu.add(Scenario.MenuSpec.widget("Logout"));
				}
				Scenario.MenuSpec[] entries = menu.toArray(new Scenario.MenuSpec[0]);
				if (random.nextInt(3) == 0) scenario.rightClick("menu", entries);
				else scenario.hover("menu", entries);
			}
			else if (roll < 77)
			{
				int what = random.nextInt(5);
				if (what == 0) scenario.step("crystal teleport off", d -> d.varbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, 0));
				else if (what == 1) scenario.step("crystal teleport on", d -> d.varbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, 1));
				else if (what == 2)
				{
					int delay = 2 + random.nextInt(120);
					scenario.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, delay);
				}
				else if (what == 3) scenario.step("drop crystal", d -> d.inventory());
				else scenario.step("pick crystal up", d -> d.inventory(ItemID.TOB_TELEPORT));
			}
			else if (roll < 81)
			{
				String key = TOGGLES[random.nextInt(TOGGLES.length)];
				boolean value = random.nextBoolean();
				scenario.change(key, value);
			}
			else if (roll < 84)
			{
				Scenario.Account next = Sweeps.ACCOUNTS[random.nextInt(Sweeps.ACCOUNTS.length)];
				scenario.step("account becomes " + next, d -> d.account(next));
			}
			else if (roll < 88)
			{
				scenario.step("input", d ->
				{
					d.input();
					d.tick();
				});
			}
			else if (roll < 91)
			{
				int idle = 1 + random.nextInt(30);
				scenario.step("idle " + idle + " ticks", d ->
				{
					for (int i = 0; i < idle; i++) d.tick();
				});
			}
			else if (roll < 94)
			{
				placed.clear();
				GameState[] path = random.nextBoolean()
					? new GameState[]{GameState.HOPPING, GameState.LOADING, GameState.LOGGED_IN}
					: new GameState[]{GameState.LOGIN_SCREEN, GameState.LOGGING_IN, GameState.LOADING, GameState.LOGGED_IN};
				scenario.step(path[0] == GameState.HOPPING ? "hop" : "log out and in", d ->
				{
					for (GameState state : path) d.gameState(state);
					for (FakeGame.Entity entity : d.game.entities()) d.game.remove(entity);
					d.session.named.clear();
					d.tick();
				});
			}
			else if (roll < 97)
			{
				scenario.step("reload with the scene kept", d ->
				{
					d.reloadKeepingScene();
					d.tick();
				});
			}
			else
			{
				scenario.step("frames", d ->
				{
					d.clientTick();
					d.clientTick();
				});
			}
		}
		return scenario;
	}

	private static FakeGame.Kind kind(Catalog.Entrance entrance, Random random)
	{
		switch (entrance.type)
		{
			case "NPC": return FakeGame.Kind.NPC;
			case "ANY": return random.nextBoolean() ? FakeGame.Kind.NPC : FakeGame.Kind.GAME_OBJECT;
			default: return random.nextInt(4) == 0 ? FakeGame.Kind.WALL_OBJECT : FakeGame.Kind.GAME_OBJECT;
		}
	}

	/** Where the entrance is: one of its chunks, else one of its regions, on its floor. */
	private static WorldPoint anchor(Catalog.Entrance entrance, Random random)
	{
		int[] tile;
		if (!entrance.chunks.isEmpty())
		{
			List<Integer> chunks = new ArrayList<>(entrance.chunks);
			tile = Catalog.chunkCentre(chunks.get(random.nextInt(chunks.size())));
		}
		else
		{
			List<Integer> regions = new ArrayList<>(entrance.regions);
			tile = Catalog.regionCentre(regions.get(random.nextInt(regions.size())));
		}
		return new WorldPoint(tile[0], tile[1], Math.max(entrance.plane, 0));
	}

	private static WorldPoint near(WorldPoint point, Random random, int distance)
	{
		return new WorldPoint(point.getX() + random.nextInt(distance * 2 + 1) - distance,
			point.getY() + random.nextInt(distance * 2 + 1) - distance, point.getPlane());
	}

	private static String describe(WorldPoint point)
	{
		return point.getX() + "," + point.getY() + "," + point.getPlane();
	}
}
