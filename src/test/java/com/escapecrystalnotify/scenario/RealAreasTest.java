package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaResult;
import com.escapecrystalnotify.location.areas.PlaceMatch;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * The real area table, at one place of each kind in {@link Places}. Called directly for every player and setting
 * step 1 reads, as {@link AreaRulesTest} does for made-up areas; then played through the plugin for every account,
 * quest and diary state, which checks the plugin reads the real quests and diary varbits.
 */
public class RealAreasTest
{
	/** Ticks waited at each place: a missing crystal's two notifications take two. */
	static final int TICKS_AT_EACH_PLACE = 3;

	@Test
	public void everyRealPlaceForEveryPlayerAndSetting()
	{
		AreaTable table = AreaTable.supported();
		List<String> failures = new ArrayList<>();
		for (Place place : Places.ALL)
		{
			com.escapecrystalnotify.location.areas.Place where = AreaRulesTest.where(place);
			for (AreaRulesTest.Situation situation : AreaRulesTest.situations())
			{
				PlaceMatch match = table.getAreas().match(where, situation.player.varbits(), situation.selection, situation.safeNow);
				AreaResult expected = Rules.table(place, situation.player, situation.config);
				if (match.getResult() != expected && failures.size() < 50)
				{
					failures.add(place + " for " + situation.player + " | " + situation.config + ": expected " + expected
						+ ", got " + match.getResult());
				}
			}
		}
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}

	/** Every account, quest state and diary state, without a crystal, under the defaults. */
	static List<Player> playedPlayers()
	{
		List<Player> players = new ArrayList<>();
		for (Account account : Account.values())
		for (Player.Quests quests : Player.Quests.values())
		for (Player.Diary diary : Player.Diary.values())
		{
			players.add(Player.of(account).with(Crystal.MISSING).with(quests).with(diary));
		}
		return players;
	}

	@Test
	public void everyRealPlacePlayedForEveryAccountAndProgress() throws Exception
	{
		List<String> failures = Parallel.run(playedPlayers(), player ->
		{
			List<String> mismatches = new ArrayList<>();
			try (Game game = Game.start(player, Config.DEFAULTS))
			{
				for (Place place : Places.ALL)
				{
					List<String> actual = game.arriveAndWait(place, TICKS_AT_EACH_PLACE);
					List<String> expected = Rules.onArrival(player, Config.DEFAULTS, place, TICKS_AT_EACH_PLACE);
					if (!actual.equals(expected)) mismatches.add(player + " at " + place + ": expected " + expected + ", got " + actual);
				}
			}
			return mismatches;
		});
		assertTrue(failures.size() + " differ:\n" + String.join("\n", failures), failures.isEmpty());
	}
}
