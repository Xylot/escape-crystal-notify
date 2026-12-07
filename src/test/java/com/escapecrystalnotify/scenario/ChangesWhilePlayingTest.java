package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.location.areas.AreaType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import net.runelite.api.Quest;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Things that change while the player is somewhere: the crystal (its varbits, where it is, Menu Entry Swapper),
 * input, combat, the player's settings, a quest finished and the Zulrah diary revive used. Each is played through
 * the plugin and checked against {@link Rules#timeline}, which works tick by tick from the notification rules.
 */
public class ChangesWhilePlayingTest
{
	/** A change, played in the game and applied to the model alike. */
	static final class Step implements Rules.Change
	{
		final String name;
		final Consumer<Game> play;
		final UnaryOperator<Rules.Moment> apply;
		final boolean input;

		Step(String name, Consumer<Game> play, UnaryOperator<Rules.Moment> apply, boolean input)
		{
			this.name = name;
			this.play = play;
			this.apply = apply;
			this.input = input;
		}

		@Override
		public Rules.Moment apply(Rules.Moment moment)
		{
			return apply.apply(moment);
		}

		@Override
		public boolean input()
		{
			return input;
		}

		@Override
		public String toString()
		{
			return name;
		}
	}

	static Step crystal(Crystal crystal)
	{
		return new Step(crystal.toString(), g -> g.crystal(crystal), m -> new Rules.Moment(m.player.with(crystal), m.config, m.place), false);
	}

	static final Step INPUT = new Step("input", Game::input, m -> m, true);
	static final Step FIGHT = new Step("fight", Game::fight, m -> new Rules.Moment(m.player.with(Player.Combat.IN_COMBAT), m.config, m.place), false);

	static Step move(Place place)
	{
		return new Step("go to " + place, g -> g.teleportTo(place), m -> new Rules.Moment(m.player, m.config, place), false);
	}

	/** A setting changed in the settings panel: its key and value for the game, and the same change for the model. */
	static Step setting(String key, Object value, UnaryOperator<Config> change)
	{
		return new Step(key + " " + value, g -> g.change(key, value), m -> new Rules.Moment(m.player, change.apply(m.config), m.place), false);
	}

	static Step finish(Quest quest)
	{
		return new Step("finish " + quest.getName(), g -> g.finish(quest), m ->
		{
			boolean arm = m.player.quests.done(Player.Quests.ARM) || quest == Player.Quests.ARM;
			boolean dawn = m.player.quests.done(Player.Quests.FINAL_DAWN) || quest == Player.Quests.FINAL_DAWN;
			Player.Quests done = arm && dawn ? Player.Quests.ALL : arm ? Player.Quests.ARM_ONLY : dawn ? Player.Quests.FINAL_DAWN_ONLY : Player.Quests.NONE;
			return new Rules.Moment(m.player.with(done), m.config, m.place);
		}, false);
	}

	static final Step USE_ZULRAH_REVIVE = new Step("Zulrah revive used", g -> g.varbit(VarbitID.ZULRAH_REVIVE, 1),
		m -> new Rules.Moment(m.player.with(Player.Diary.ELITE_REVIVE_USED), m.config, m.place), false);

	static final int TICKS = 14;

	/** Plays the changes, each before the tick it is keyed by; returns what failed to match the model, if anything. */
	static List<String> check(Player player, Config config, Place place, Map<Integer, List<Rules.Change>> changes)
	{
		List<String> expected = new Timeline(player, config, place, changes).expected();
		try (Game game = Game.start(player, config))
		{
			game.loginAt(place);
			int arrival = game.now();
			for (int tick = 1; tick <= TICKS; tick++)
			{
				for (Rules.Change change : changes.getOrDefault(tick, List.of())) ((Step) change).play.accept(game);
				game.tick();
			}
			List<String> actual = game.since(arrival);
			if (actual.equals(expected)) return List.of();
			return List.of("at " + place + " for " + player + " | " + config + ", " + changes + ": expected " + expected + ", got " + actual);
		}
		catch (Exception e)
		{
			throw new IllegalStateException(e);
		}
	}

	static Map<Integer, List<Rules.Change>> at(Object... tickThenStep)
	{
		Map<Integer, List<Rules.Change>> changes = new TreeMap<>();
		for (int i = 0; i < tickThenStep.length; i += 2)
		{
			changes.computeIfAbsent((Integer) tickThenStep[i], k -> new ArrayList<>()).add((Rules.Change) tickThenStep[i + 1]);
		}
		return changes;
	}

	/** Every named crystal and one close to teleporting. */
	static final List<Crystal> CRYSTALS;

	static
	{
		List<Crystal> crystals = new ArrayList<>(Crystal.NAMED);
		crystals.add(Crystal.ACTIVE.delay(8));
		crystals.add(Crystal.ACTIVE_NO_LEFT_CLICK.active(false));
		CRYSTALS = List.copyOf(crystals);
	}

	/** One scenario: a player and settings logged in somewhere, and what changes on which tick. */
	static final class Timeline
	{
		final Player player;
		final Config config;
		final Place place;
		final Map<Integer, List<Rules.Change>> changes;

		Timeline(Player player, Config config, Place place, Map<Integer, List<Rules.Change>> changes)
		{
			this.player = player;
			this.config = config;
			this.place = place;
			this.changes = changes;
		}

		List<String> expected()
		{
			return Rules.timeline(new Rules.Moment(player, config, place), changes, TICKS);
		}
	}

	/**
	 * Every crystal changing into every other, while the player stands in a warning region: before anything raised
	 * on entering is sent (tick 2), and after (tick 6); in combat, and out of combat until a fight on tick 9, so
	 * what was raised on entering is sent then. With and without the time-remaining warning.
	 */
	static List<Timeline> crystalChanges()
	{
		List<Timeline> cases = new ArrayList<>();
		for (Crystal from : CRYSTALS)
		for (Crystal to : CRYSTALS)
		for (int when : new int[]{2, 6})
		for (boolean fightLater : new boolean[]{false, true})
		for (boolean threshold : new boolean[]{false, true})
		{
			if (from == to) continue;
			Player player = Player.of(Account.HARDCORE).with(from).with(fightLater ? Player.Combat.OUT_OF_COMBAT : Player.Combat.IN_COMBAT);
			Config config = threshold ? Config.DEFAULTS.timeRemaining(4, InactivityTimeFormat.GAME_TICKS) : Config.DEFAULTS;
			cases.add(new Timeline(player, config, Places.CERBERUS, fightLater ? at(when, crystal(to), 9, FIGHT) : at(when, crystal(to))));
		}
		return cases;
	}

	/**
	 * The place itself changing while the player stays: the player's settings making it warn or not, a quest that
	 * removes its area being finished, the Zulrah revive being used, and leaving and coming back. Each in combat,
	 * and out of combat with a fight on tick 8, after the change, so what the change drops or raises is seen.
	 */
	static List<Timeline> placeChanges()
	{
		Place cerberus = Places.CERBERUS;
		List<Object[]> changes = new ArrayList<>();
		changes.add(new Object[]{cerberus, Config.DEFAULTS, at(3, setting("excludeRegionIds", cerberus.regionId(), c -> c.exclude(cerberus)))});
		changes.add(new Object[]{cerberus, Config.DEFAULTS.exclude(cerberus), at(3, setting("excludeRegionIds", "", c -> c.with("exclude none", x -> x.excluded.clear())))});
		changes.add(new Object[]{cerberus, Config.DEFAULTS, at(3, setting("displayBosses", false, c -> c.without(AreaType.BOSS)), 6, setting("displayBosses", true, c -> c.with("bosses again", x -> x.types.add(AreaType.BOSS))))});
		changes.add(new Object[]{Places.NOWHERE, Config.DEFAULTS, at(3, setting("displayEverywhere", true, Config::everywhere))});
		changes.add(new Object[]{Places.NOWHERE, Config.DEFAULTS, at(3, setting("includeRegionIds", Places.NOWHERE.regionId(), c -> c.include(Places.NOWHERE)))});
		changes.add(new Object[]{cerberus, Config.DEFAULTS, at(3, setting("requireHardcoreAccountType", false, Config::allowNonHardcore))});
		changes.add(new Object[]{Places.EMISSARY_ENFORCER, Config.DEFAULTS, at(3, finish(Player.Quests.FINAL_DAWN))});
		changes.add(new Object[]{Places.ZULRAH, Config.DEFAULTS, at(3, USE_ZULRAH_REVIVE)});
		changes.add(new Object[]{Places.ZULRAH, Config.DEFAULTS, at(3, setting("excludeZulrahWithEliteDiary", false, Config::zulrahAlwaysDangerous))});
		changes.add(new Object[]{cerberus, Config.DEFAULTS, at(2, move(Places.NOWHERE), 4, move(cerberus))});
		changes.add(new Object[]{cerberus, Config.DEFAULTS, at(4, move(Places.NOWHERE), 6, move(cerberus))});
		List<Timeline> cases = new ArrayList<>();
		for (Account account : List.of(Account.HARDCORE, Account.REGULAR))
		for (Crystal crystal : List.of(Crystal.MISSING, Crystal.INACTIVE, Crystal.ACTIVE_NO_LEFT_CLICK))
		for (boolean fightLater : new boolean[]{false, true})
		for (Object[] each : changes)
		{
			@SuppressWarnings("unchecked")
			Map<Integer, List<Rules.Change>> timeline = new TreeMap<>((Map<Integer, List<Rules.Change>>) each[2]);
			Player player = Player.of(account).with(crystal).with(Player.Diary.ELITE_REVIVE_UNUSED);
			if (fightLater)
			{
				player = player.with(Player.Combat.OUT_OF_COMBAT);
				timeline.computeIfAbsent(8, k -> new ArrayList<>()).add(FIGHT);
			}
			cases.add(new Timeline(player, (Config) each[1], (Place) each[0], timeline));
		}
		return cases;
	}

	@Test
	public void theCrystalChangingInside() throws Exception
	{
		List<String> failures = Parallel.run(crystalChanges(), each -> check(each.player, each.config, each.place, each.changes));
		assertTrue(failures.size() + " differ:\n" + String.join("\n", failures.subList(0, Math.min(40, failures.size()))), failures.isEmpty());
	}

	@Test
	public void thePlaceChangingInside() throws Exception
	{
		List<String> failures = Parallel.run(placeChanges(), each -> check(each.player, each.config, each.place, each.changes));
		assertTrue(failures.size() + " differ:\n" + String.join("\n", failures), failures.isEmpty());
	}

	/** With nothing changing, the timeline agrees with the arrival rules every other scenario test uses. */
	@Test
	public void theTimelineAgreesWithTheArrivalRules()
	{
		for (NotificationSendingTest.Case each : NotificationSendingTest.cases())
		{
			assertEquals(each.toString(), Rules.sent(true, each.player, each.config, TICKS),
				Rules.timeline(new Rules.Moment(each.player, each.config, Places.CERBERUS), Map.of(), TICKS));
		}
	}
}
