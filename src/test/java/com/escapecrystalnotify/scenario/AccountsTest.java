package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.scenario.Place.Area;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * Steps 1 and 2 joined, and every account type read as the right one: each of the 8 account types, with "hardcore
 * accounts only" on and off, at a made-up area dangerous for every hardcore account, one only dangerous for group
 * hardcore accounts, and somewhere no area applies. Between them the three places tell the four account types
 * apart: not hardcore, hardcore, group hardcore and Hardcore Main read alike only where they should.
 */
public class AccountsTest
{
	static final Area EVERY_HARDCORE = Area.boss("every hardcore");
	static final Area GROUP_HARDCORE_ONLY = Area.boss("group hardcore only").groupHardcoreOnly();
	static final int FIRST = SyntheticAreas.FIRST_SPARE_REGION;
	static final List<Place> PLACES = List.of(
		Place.region("every-hardcore area", FIRST, EVERY_HARDCORE),
		Place.region("group-hardcore-only area", FIRST + 1, GROUP_HARDCORE_ONLY),
		Places.NOWHERE);

	static List<NotificationSendingTest.Case> cases()
	{
		List<NotificationSendingTest.Case> cases = new ArrayList<>();
		for (Account account : Account.values())
		{
			Player player = Player.of(account).with(Crystal.MISSING);
			cases.add(new NotificationSendingTest.Case(player, Config.DEFAULTS));
			cases.add(new NotificationSendingTest.Case(player, Config.DEFAULTS.allowNonHardcore()));
		}
		return cases;
	}

	@Test
	public void everyAccountTypeWithAndWithoutHardcoreOnly() throws Exception
	{
		AreaTable table = new AreaTable(List.of(SyntheticAreas.build(EVERY_HARDCORE, FIRST, FIRST + 10),
			SyntheticAreas.build(GROUP_HARDCORE_ONLY, FIRST + 1, FIRST + 11)));
		List<String> failures = Parallel.run(cases(), each ->
		{
			List<String> mismatches = new ArrayList<>();
			try (Game game = Game.start(each.player, each.config, table))
			{
				for (Place place : PLACES)
				{
					List<String> actual = game.arriveAndWait(place, RealAreasTest.TICKS_AT_EACH_PLACE);
					List<String> expected = Rules.onArrival(each.player, each.config, place, RealAreasTest.TICKS_AT_EACH_PLACE);
					if (!actual.equals(expected)) mismatches.add(each + " at " + place + ": expected " + expected + ", got " + actual);
				}
			}
			return mismatches;
		});
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}
}
