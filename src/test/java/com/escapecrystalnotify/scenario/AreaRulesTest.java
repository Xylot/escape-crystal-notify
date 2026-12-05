package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaResult;
import com.escapecrystalnotify.location.areas.AreaSelection;
import com.escapecrystalnotify.location.areas.AreaSafeRule;
import com.escapecrystalnotify.location.areas.AreaType;
import com.escapecrystalnotify.location.areas.PlaceMatch;
import com.escapecrystalnotify.scenario.Place.Area;
import com.escapecrystalnotify.util.Chunks;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import net.runelite.api.Quest;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Step 1, fully crossed and called directly, without the game: every kind of made-up area, at every part of it,
 * for every account type, quest and diary progress and setting that step 1 reads. Each check compares the area
 * table's answer with {@link Rules}: the result, where entrances warn, and whether the teleport-disabled warning
 * shows.
 */
public class AreaRulesTest
{
	/** Every player and setting step 1 reads: 4 account types × 4 quest states × 3 diary states × 2⁷ settings. */
	static List<Situation> situations()
	{
		List<Situation> situations = new ArrayList<>();
		for (HardcoreType type : HardcoreType.values())
		for (Player.Quests quests : Player.Quests.values())
		for (Player.Diary diary : Player.Diary.values())
		for (int typeMask = 0; typeMask < 16; typeMask++)
		for (boolean teleportDisabled : new boolean[]{false, true})
		for (boolean groupHardcoreSafe : new boolean[]{false, true})
		for (boolean zulrahSetting : new boolean[]{false, true})
		{
			Player player = Player.of(Account.of(type)).with(quests).with(diary);
			Set<AreaType> types = EnumSet.noneOf(AreaType.class);
			for (AreaType each : AreaType.values()) if ((typeMask & 1 << each.ordinal()) != 0) types.add(each);
			Config config = Config.DEFAULTS.with("types " + types + ", TD " + teleportDisabled + ", GH-safe " + groupHardcoreSafe
				+ ", Zulrah setting " + zulrahSetting, c ->
			{
				c.types = EnumSet.noneOf(AreaType.class);
				c.types.addAll(types);
				c.teleportDisabled = teleportDisabled;
				c.groupHardcoreRegionsSafe = groupHardcoreSafe;
				c.excludeZulrahWithDiary = zulrahSetting;
			});
			situations.add(new Situation(player, config));
		}
		return situations;
	}

	/** Every part of a made-up area to stand in: its own region and, with an entrance, its entrance's; each in an instance or not. */
	static List<Place> places(Area area)
	{
		List<Place> places = new ArrayList<>();
		for (boolean entrancePart : area.hasEntrance ? new boolean[]{false, true} : new boolean[]{false})
		{
			for (boolean instanced : new boolean[]{false, true}) places.add(SyntheticAreas.place(area, entrancePart, instanced));
		}
		return places;
	}

	@Test
	public void everyKindOfAreaForEveryPlayerAndSetting()
	{
		List<Area> kinds = SyntheticAreas.allKinds();
		List<Situation> situations = situations();
		ConcurrentLinkedQueue<String> failures = new ConcurrentLinkedQueue<>();
		AtomicLong checks = new AtomicLong();
		kinds.parallelStream().forEach(area ->
		{
			AreaTable table = SyntheticAreas.table(area);
			for (Place place : places(area))
			{
				com.escapecrystalnotify.location.areas.Place where = where(place);
				for (Situation situation : situations)
				{
					checks.incrementAndGet();
					String failure = check(table, area, place, where, situation);
					if (failure != null && failures.size() < 50) failures.add(failure);
				}
			}
		});
		assertTrue(checks.get() + " checks; first failures:\n  " + String.join("\n  ", failures), failures.isEmpty());
	}

	/**
	 * Two made-up areas covering one region: for each pair of results they give alone, the place gets the
	 * stronger, and each area's own result is kept beside it.
	 */
	@Test
	public void theStrongestOfTwoAreasWins()
	{
		Player player = Player.of(Account.HARDCORE).with(Player.Quests.ARM_ONLY);
		Config config = Config.DEFAULTS;
		List<Area> byResult = List.of(
			Area.boss("removed by its quest").untilQuest(Player.Quests.ARM),
			Area.boss("instanced, outside its instance").onlyInInstance(),
			Area.boss("always safe").safe(Place.SafeRule.ALWAYS).teleportDisabled(),
			Area.boss("dangerous"));
		for (Area first : byResult)
		{
			for (Area second : byResult)
			{
				int region = SyntheticAreas.FIRST_SPARE_REGION;
				AreaTable table = new AreaTable(List.of(SyntheticAreas.build(first, region, region + 1),
					SyntheticAreas.build(second, region, region + 2)));
				Place place = Place.region("shared", region, null);
				PlaceMatch match = table.getAreas().match(where(place), player.varbits(), selection(player, config), safeNow(player, config));
				String pair = first.name + " + " + second.name;
				AreaResult one = Rules.area(first, false, false, player, config, false);
				AreaResult two = Rules.area(second, false, false, player, config, false);
				assertEquals(pair, Rules.strongest(one, two), match.getResult());
				assertEquals(pair + " entrances", Rules.strongest(Rules.area(first, false, false, player, config, true),
					Rules.area(second, false, false, player, config, true)), match.getEntranceResult());
				assertEquals(pair + " teleport disabled",
					Rules.teleportDisabledHere(first, player) || Rules.teleportDisabledHere(second, player), match.isTeleportDisabled());
				assertEquals(pair + " each", List.of(one, two), new ArrayList<>(match.getAreas().values()));
			}
		}
	}

	private static String check(AreaTable table, Area area, Place place, com.escapecrystalnotify.location.areas.Place where,
		Situation situation)
	{
		Player player = situation.player;
		Config config = situation.config;
		PlaceMatch match = table.getAreas().match(where, player.varbits(), situation.selection, situation.safeNow);
		AreaResult result = Rules.area(area, place.entrancePart, place.instanced, player, config, false);
		AreaResult entrances = Rules.area(area, place.entrancePart, place.instanced, player, config, true);
		boolean teleportDisabled = Rules.teleportDisabledHere(area, player);
		if (match.getResult() == result && match.getEntranceResult() == entrances && match.isTeleportDisabled() == teleportDisabled)
		{
			return null;
		}
		return area + " at " + place + " for " + player + " | " + config + ": expected " + result + "/" + entrances + "/TD "
			+ teleportDisabled + ", got " + match.getResult() + "/" + match.getEntranceResult() + "/TD " + match.isTeleportDisabled();
	}

	static com.escapecrystalnotify.location.areas.Place where(Place place)
	{
		return new com.escapecrystalnotify.location.areas.Place(place.regionId(), Chunks.id(place.point), place.point.getPlane(),
			place.point.getPlane(), place.instanced);
	}

	/** The selection the plugin builds from these settings, account type and completed quests. */
	static AreaSelection selection(Player player, Config config)
	{
		Set<Quest> done = new HashSet<>();
		for (Quest quest : new Quest[]{Player.Quests.ARM, Player.Quests.FINAL_DAWN}) if (player.quests.done(quest)) done.add(quest);
		return new AreaSelection(config.types, config.teleportDisabled, player.account.type(), done, config.groupHardcoreRegionsSafe);
	}

	/** One player and settings profile, with the selection and safe rule check the plugin would build from them. */
	static final class Situation
	{
		final Player player;
		final Config config;
		final AreaSelection selection;
		final Predicate<AreaSafeRule> safeNow;

		Situation(Player player, Config config)
		{
			this.player = player;
			this.config = config;
			this.selection = selection(player, config);
			this.safeNow = safeNow(player, config);
		}
	}

	/** Whether a safe rule holds for this player's diary varbits and these settings. A rule reading any setting but the Zulrah one fails. */
	static Predicate<AreaSafeRule> safeNow(Player player, Config config)
	{
		EscapeCrystalNotifyConfig settings = settings(config);
		return rule -> rule.isSafe(settings, false, player.varbits());
	}

	private static EscapeCrystalNotifyConfig settings(Config config)
	{
		return (EscapeCrystalNotifyConfig) Proxy.newProxyInstance(EscapeCrystalNotifyConfig.class.getClassLoader(),
			new Class<?>[]{EscapeCrystalNotifyConfig.class}, (proxy, method, args) ->
			{
				if (method.getName().equals("excludeZulrahWithEliteDiary")) return config.excludeZulrahWithDiary;
				throw new AssertionError("A safe rule read the setting " + method.getName() + ", which the scenario tests do not set");
			});
	}
}
