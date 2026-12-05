package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaResult;
import com.escapecrystalnotify.scenario.Place.Area;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * The player's own region settings over the table, fully crossed: the place's region in neither list, excluded,
 * included or both × the table saying none, entrance, safe or dangerous there × Display Everywhere off and on.
 * They only ever see the table's one result, so one made-up place for each result stands in for every area.
 */
public class PlayerSettingsTest
{
	static final int FIRST = SyntheticAreas.FIRST_SPARE_REGION;
	static final Area DANGEROUS = Area.boss("dangerous");
	static final Area SAFE = Area.boss("safe").safe(Place.SafeRule.ALWAYS);
	static final Area ENTRANCE_ONLY = Area.boss("only its entrance warns").onlyEntranceWarns();

	/** One place for each table result. */
	static final List<Place> PLACES = List.of(
		Place.region("no area", FIRST + 4, null),
		Place.region("only an entrance warns", FIRST + 3, ENTRANCE_ONLY).entrancePart(),
		Place.region("safe area", FIRST + 1, SAFE),
		Place.region("dangerous area", FIRST, DANGEROUS));

	enum Lists { NEITHER, EXCLUDED, INCLUDED, BOTH }

	static final class Case
	{
		final Place place;
		final Config config;

		Case(Place place, Config config)
		{
			this.place = place;
			this.config = config;
		}

		@Override
		public String toString()
		{
			return place + " | " + config;
		}
	}

	static List<Case> cases()
	{
		List<Case> cases = new ArrayList<>();
		for (Place place : PLACES)
		for (Lists lists : Lists.values())
		for (boolean everywhere : new boolean[]{false, true})
		{
			Config config = Config.DEFAULTS;
			if (lists == Lists.EXCLUDED || lists == Lists.BOTH) config = config.exclude(place);
			if (lists == Lists.INCLUDED || lists == Lists.BOTH) config = config.include(place);
			if (everywhere) config = config.everywhere();
			cases.add(new Case(place, config));
		}
		return cases;
	}

	@Test
	public void everyListAndEverywhereSettingOverEveryTableResult() throws Exception
	{
		AreaTable table = new AreaTable(List.of(SyntheticAreas.build(DANGEROUS, FIRST, FIRST + 10),
			SyntheticAreas.build(SAFE, FIRST + 1, FIRST + 11), SyntheticAreas.build(ENTRANCE_ONLY, FIRST + 2, FIRST + 3)));
		Player player = Player.HC_NO_CRYSTAL;
		List<String> failures = Parallel.run(cases(), each ->
		{
			AreaResult tableResult = Rules.table(each.place, player, each.config);
			try (Game game = Game.start(player, each.config, table))
			{
				List<String> actual = game.arriveAndWait(each.place, RealAreasTest.TICKS_AT_EACH_PLACE);
				List<String> expected = Rules.onArrival(player, each.config, each.place, RealAreasTest.TICKS_AT_EACH_PLACE);
				return actual.equals(expected) ? List.of()
					: List.of(each + " (table " + tableResult + "): expected " + expected + ", got " + actual);
			}
		});
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}
}
