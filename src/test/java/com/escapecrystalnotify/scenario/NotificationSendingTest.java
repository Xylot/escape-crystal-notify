package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.scenario.Place.Area;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * Step 3, fully crossed and played through the plugin: everything that decides what is sent once the player is,
 * or is not, somewhere that warns. Step 3 only learns whether steps 1 and 2 both said yes, so one made-up
 * dangerous area and one place with no area stand in for every place, and a hardcore account for every account.
 * <p>
 * Crossed: crystal with the player or not × inactivity teleport on or off × left click teleports or not × each of
 * the missing, inactive and left-click notifications on or off × the time-remaining threshold off, set but not
 * reached in the ticks watched, or reached on arrival × combat required or not × in combat or not; each at a
 * place that warns and one that does not. 768 sessions of two arrivals.
 */
public class NotificationSendingTest
{
	static final int TICKS_WATCHED = 4;
	static final Area DANGEROUS = Area.boss("dangerous");
	static final Place WARNS = SyntheticAreas.place(DANGEROUS, false, false);

	/** The threshold, in ticks: off, too small to reach within {@link #TICKS_WATCHED} of a 100-tick delay, or past it. */
	enum Threshold
	{
		OFF(0), NOT_REACHED(10), REACHED_ON_ARRIVAL(150);

		final int ticks;

		Threshold(int ticks)
		{
			this.ticks = ticks;
		}
	}

	static final class Case
	{
		final Player player;
		final Config config;

		Case(Player player, Config config)
		{
			this.player = player;
			this.config = config;
		}

		@Override
		public String toString()
		{
			return player + " | " + config;
		}
	}

	static List<Case> cases()
	{
		List<Case> cases = new ArrayList<>();
		for (boolean withPlayer : new boolean[]{false, true})
		for (boolean active : new boolean[]{false, true})
		for (boolean leftClick : new boolean[]{false, true})
		for (boolean notifyMissing : new boolean[]{false, true})
		for (boolean notifyInactive : new boolean[]{false, true})
		for (boolean notifyLeftClick : new boolean[]{false, true})
		for (Threshold threshold : Threshold.values())
		for (boolean requireCombat : new boolean[]{false, true})
		for (Player.Combat combat : Player.Combat.values())
		{
			Crystal crystal = Crystal.at(withPlayer ? Crystal.Location.INVENTORY : Crystal.Location.NONE).active(active).leftClick(leftClick);
			Player player = Player.of(Account.HARDCORE).with(crystal).with(combat);
			Config config = Config.DEFAULTS.with("notify missing " + notifyMissing + ", inactive " + notifyInactive
				+ ", left-click " + notifyLeftClick + ", threshold " + threshold + ", combat required " + requireCombat, c ->
			{
				c.notifyMissing = notifyMissing;
				c.notifyInactive = notifyInactive;
				c.notifyLeftClick = notifyLeftClick;
				c.threshold = threshold.ticks;
				c.timeFormat = InactivityTimeFormat.GAME_TICKS;
				c.requireCombat = requireCombat;
			});
			cases.add(new Case(player, config));
		}
		return cases;
	}

	@Test
	public void everythingThatDecidesWhatIsSent() throws Exception
	{
		AreaTable table = SyntheticAreas.table(DANGEROUS);
		List<String> failures = Parallel.run(cases(), each ->
		{
			List<String> mismatches = new ArrayList<>();
			try (Game game = Game.start(each.player, each.config, table))
			{
				for (boolean warns : new boolean[]{false, true})
				{
					List<String> actual = game.arriveAndWait(warns ? WARNS : Places.NOWHERE, TICKS_WATCHED);
					List<String> expected = Rules.sent(warns, each.player, each.config, TICKS_WATCHED);
					if (!actual.equals(expected))
					{
						mismatches.add(each + (warns ? " where it warns" : " where it does not") + ": expected " + expected + ", got " + actual);
					}
				}
			}
			return mismatches;
		});
		assertTrue(failures.size() + " differ:\n" + String.join("\n", failures), failures.isEmpty());
	}
}
