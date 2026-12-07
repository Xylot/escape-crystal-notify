package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.location.areas.AreaResult;
import com.escapecrystalnotify.location.areas.AreaType;
import com.escapecrystalnotify.scenario.Place.Area;
import com.google.gson.Gson;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.GZIPOutputStream;
import org.junit.Test;

/**
 * Writes a page listing every scenario the scenario tests check, with what each expects. It takes the cases from
 * the tests themselves and the expectations from {@link Rules}, so the page shows what runs. The direct step 1
 * checks, about 15.7 million, are stored as one row of results per area and place, which the page expands on demand.
 * Run with {@code ./gradlew scenarioCatalog}; the page is build/reports/scenarios/index.html.
 */
public final class ScenarioCatalog
{
	/** One section of the page. */
	static final class Section
	{
		final String id;
		final String title;
		final String test;
		final String summary;
		final String kind;
		long checks;
		List<String> columns;
		List<List<String>> rows;
		// A matrix: items × situations, each cell one of the legend's outputs.
		List<String> itemColumns;
		List<List<String>> items;
		List<Integer> itemPatterns;
		List<String> situationColumns;
		List<List<String>> situations;
		List<String> outputColumns;
		List<List<String>> legend;
		List<String> patterns;

		Section(String id, String title, String test, String summary, String kind)
		{
			this.id = id;
			this.title = title;
			this.test = test;
			this.summary = summary;
			this.kind = kind;
		}
	}

	private ScenarioCatalog()
	{
	}

	public static void main(String[] args) throws Exception
	{
		Path out = Paths.get(args.length > 0 ? args[0] : "build/reports/scenarios/index.html");
		List<Section> sections = List.of(madeUpAreas(), realAreasDirect(), sending(), accounts(), playerSettings(),
			crystalLocations(), timeRemaining(), grace(), quests(), described("events", "Session events and input",
				"SingleInputsTest", "Hops, logins, restarts and input, each played once.", SingleInputsTest.class, EVENTS),
			realAreasPlayed(), randomSample(), described("transitions", "Moving between places", "TransitionScenariosTest",
				"Walking in, staying, leaving and coming back, and notifications held for combat.", TransitionScenariosTest.class,
				TRANSITIONS),
			displays(), entrances(), crystalChanges(), placeChanges(), safeguards(),
			described("entrance-situations", "Entrances together", "EntranceSituationsTest",
				"Several entrances at once, shared IDs, instances, borders, reloads and menus.", EntranceSituationsTest.class,
				ENTRANCE_SITUATIONS),
			described("real-entrance-regressions", "Real entrance menus", "EntranceRegressionTest",
				"Menu targets after a reload, outside an enabled area, or sharing an ID.", EntranceRegressionTest.class, Map.of(
					"nightmareAndWhispererWarnOnFirstHoverAfterReload", new String[]{"Reload with the entrance NPC still present", "first hover warns"},
					"infernoOffersTheLimitOnlyOnTheEntranceWithBossesOff", new String[]{"Turn bosses off and hover the Inferno and a ground item", "only the entrance offers a limit"},
					"anotherLadderWithTheSameIdHasNoEntranceActions", new String[]{"Two ladders with the same ID", "only the entrance warns and offers a limit"})),
			described("place-situations", "Places that meet", "PlaceSituationsTest",
				"Overlapping areas, a floor that counts alone, and excluded regions beside included ones.", PlaceSituationsTest.class,
				PLACE_SITUATIONS),
			described("session-situations", "Over a session", "SessionSituationsTest",
				"The crystal used or moved in a teleport, another account or profile, and a restart mid-countdown.",
				SessionSituationsTest.class, SESSION_SITUATIONS),
			described("safeguard-journeys", "Safeguards on the move", "SafeguardJourneysTest",
				"In and out of fights, on to a second boss, and the six-hour warning coming due in a lobby.",
				SafeguardJourneysTest.class, SAFEGUARD_JOURNEYS),
			described("debug", "Debug settings", "DebugOverridesTest",
				"Each debug setting with and without a developer build: it stands in for the real value only there.",
				DebugOverridesTest.class, DEBUG),
			described("boundaries", "The split itself", "DecisionBoundariesTest",
				"Read from the plugin's source: each step reads only the inputs its tests cross.", DecisionBoundariesTest.class,
				BOUNDARIES));
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("sections", sections);
		String json = new Gson().toJson(data);
		String template;
		try (InputStream in = ScenarioCatalog.class.getResourceAsStream("scenario-catalog.html"))
		{
			if (in == null) throw new IllegalStateException("scenario-catalog.html is not next to " + ScenarioCatalog.class.getName());
			template = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		String page = template.replace("%%DATA%%", gzipBase64(json));
		Files.createDirectories(out.toAbsolutePath().getParent());
		Files.writeString(out, page);
		long checks = sections.stream().mapToLong(s -> s.checks).sum();
		System.out.println("Wrote " + out.toAbsolutePath() + " (" + checks + " checks, " + page.length() / 1024 + " KB)");
	}

	// ---- Step 1, called directly ----

	static Section madeUpAreas()
	{
		Section section = new Section("made-up", "Step 1 · every kind of area", "AreaRulesTest",
			"Every kind of made-up area, at every part of it, for every account type, quest and diary state and every setting "
				+ "step 1 reads. Called directly, without the game. Pick an area and part to see all of its situations.", "matrix");
		section.itemColumns = List.of("Type", "Group hardcore only", "Teleport disabled", "Removed by quest", "Safe rule",
			"Only in instance", "Entrance", "Standing in", "Instanced");
		section.outputColumns = List.of("Result", "Where entrances warn", "Teleport-disabled warning");
		List<AreaRulesTest.Situation> situations = AreaRulesTest.situations();
		section.situationColumns = situationColumns();
		section.situations = situations.stream().map(ScenarioCatalog::situationRow).collect(Collectors.toList());
		Matrix matrix = new Matrix();
		section.items = new ArrayList<>();
		section.itemPatterns = new ArrayList<>();
		for (Area area : SyntheticAreas.allKinds())
		{
			for (Place place : AreaRulesTest.places(area))
			{
				section.items.add(List.of(name(area.type), yes(area.groupHardcoreOnly), yes(area.teleportDisabled),
					area.quest == null ? "no" : "yes", safeRule(area.safe), yes(area.onlyInInstance),
					!area.hasEntrance ? "none" : area.onlyEntranceWarns ? "region only warns about it" : "yes",
					place.entrancePart ? "entrance's region" : "own region", yes(place.instanced)));
				StringBuilder pattern = new StringBuilder();
				for (AreaRulesTest.Situation s : situations)
				{
					pattern.append(matrix.code(List.of(
						name(Rules.area(area, place.entrancePart, place.instanced, s.player, s.config, false)),
						name(Rules.area(area, place.entrancePart, place.instanced, s.player, s.config, true)),
						Rules.teleportDisabledHere(area, s.player) ? "shown" : "not shown")));
				}
				section.itemPatterns.add(matrix.pattern(pattern.toString()));
			}
		}
		section.legend = matrix.legend;
		section.patterns = matrix.patterns;
		section.checks = (long) section.items.size() * situations.size();
		return section;
	}

	static Section realAreasDirect()
	{
		Section section = new Section("real-direct", "Step 1 · the real table", "RealAreasTest",
			"One real place of each kind, for every account type, quest and diary state and every setting step 1 reads. "
				+ "Called directly. Pick a place to see all of its situations.", "matrix");
		section.itemColumns = List.of("Place", "Region", "Area");
		section.outputColumns = List.of("Result");
		List<AreaRulesTest.Situation> situations = AreaRulesTest.situations();
		section.situationColumns = situationColumns();
		section.situations = situations.stream().map(ScenarioCatalog::situationRow).collect(Collectors.toList());
		Matrix matrix = new Matrix();
		section.items = new ArrayList<>();
		section.itemPatterns = new ArrayList<>();
		for (Place place : Places.ALL)
		{
			section.items.add(List.of(place.name, String.valueOf(place.regionId()), place.area == null ? "none"
				: place.area.name + " (" + place.area + (place.entrancePart ? ", its entrance's region" : "") + ")"));
			StringBuilder pattern = new StringBuilder();
			for (AreaRulesTest.Situation s : situations) pattern.append(matrix.code(List.of(name(Rules.table(place, s.player, s.config)))));
			section.itemPatterns.add(matrix.pattern(pattern.toString()));
		}
		section.legend = matrix.legend;
		section.patterns = matrix.patterns;
		section.checks = (long) section.items.size() * situations.size();
		return section;
	}

	private static List<String> situationColumns()
	{
		return List.of("Account type", "Quests done", "Diary", "Area types on", "Teleport Disabled setting",
			"GH-only areas safe for others", "Exclude Zulrah with diary");
	}

	private static List<String> situationRow(AreaRulesTest.Situation s)
	{
		Config c = s.config;
		String types = c.types.isEmpty() ? "none" : c.types.size() == 4 ? "all"
			: c.types.stream().map(ScenarioCatalog::name).collect(Collectors.joining(", "));
		return List.of(name(s.player.account.type()), quests(s.player.quests), diary(s.player.diary), types, onOff(c.teleportDisabled),
			onOff(c.groupHardcoreRegionsSafe), onOff(c.excludeZulrahWithDiary));
	}

	/** Gives each distinct output a one-character code, and each distinct row of codes a number. */
	private static final class Matrix
	{
		final List<List<String>> legend = new ArrayList<>();
		final Map<List<String>, Character> codes = new LinkedHashMap<>();
		final List<String> patterns = new ArrayList<>();
		final Map<String, Integer> patternIds = new LinkedHashMap<>();

		char code(List<String> output)
		{
			return codes.computeIfAbsent(output, o ->
			{
				legend.add(o);
				return (char) ('A' + legend.size() - 1);
			});
		}

		int pattern(String pattern)
		{
			return patternIds.computeIfAbsent(pattern, p ->
			{
				patterns.add(p);
				return patterns.size() - 1;
			});
		}
	}

	// ---- Played through the plugin ----

	static Section sending()
	{
		Section section = table("sending", "Step 3 · what is sent", "NotificationSendingTest",
			"Everything that decides what is sent, fully crossed, each at a place that warns and one that does not. "
				+ "Hardcore account; the first " + NotificationSendingTest.TICKS_WATCHED + " ticks after arriving.",
			"Place warns", "Crystal with player", "Inactivity teleport", "Left click teleports", "Notify missing",
			"Notify inactive", "Notify left-click", "Time-remaining threshold", "Combat required", "In combat", "Expected");
		for (NotificationSendingTest.Case each : NotificationSendingTest.cases())
		{
			for (boolean warns : new boolean[]{false, true})
			{
				Crystal crystal = each.player.crystal;
				Config c = each.config;
				String threshold = c.threshold == 0 ? "off" : c.threshold + " ticks (" + (c.threshold >= crystal.delayTicks
					? "reached on arrival" : "not reached") + ")";
				section.rows.add(List.of(yes(warns), yes(crystal.withPlayer()), onOff(crystal.active), yes(crystal.leftClickTeleport),
					onOff(c.notifyMissing), onOff(c.notifyInactive), onOff(c.notifyLeftClick), threshold, yes(c.requireCombat),
					yes(each.player.combat == Player.Combat.IN_COMBAT),
					expected(Rules.sent(warns, each.player, c, NotificationSendingTest.TICKS_WATCHED))));
			}
		}
		return done(section);
	}

	static Section accounts()
	{
		Section section = table("accounts", "Steps 1 + 2 · every account type", "AccountsTest",
			"Each account type, with \"hardcore accounts only\" on and off, at an area dangerous for every hardcore account, "
				+ "one only for group hardcore accounts, and nowhere. No crystal.", "Account", "Read as", "Hardcore only",
			"Place", "Expected");
		for (NotificationSendingTest.Case each : AccountsTest.cases())
		{
			for (Place place : AccountsTest.PLACES)
			{
				section.rows.add(List.of(each.player.account.label, name(each.player.account.type()), onOff(each.config.requireHardcore),
					place.name, expected(Rules.onArrival(each.player, each.config, place, RealAreasTest.TICKS_AT_EACH_PLACE))));
			}
		}
		return done(section);
	}

	static Section playerSettings()
	{
		Section section = table("player-settings", "Step 1 · the player's own region settings", "PlayerSettingsTest",
			"Excluded and included regions and Display Everywhere, over each result the table can give. Hardcore, no crystal.",
			"Place", "Table says", "Region is", "Display Everywhere", "Warns", "Expected");
		Player player = Player.HC_NO_CRYSTAL;
		for (PlayerSettingsTest.Case each : PlayerSettingsTest.cases())
		{
			Config c = each.config;
			int region = each.place.regionId();
			String lists = c.excluded.contains(region) && c.included.contains(region) ? "excluded and included"
				: c.excluded.contains(region) ? "excluded" : c.included.contains(region) ? "included" : "in neither list";
			section.rows.add(List.of(each.place.name, name(Rules.table(each.place, player, c)), lists, onOff(c.everywhere),
				yes(Rules.warns(each.place, player, c)), expected(Rules.onArrival(player, c, each.place, RealAreasTest.TICKS_AT_EACH_PLACE))));
		}
		return done(section);
	}

	static Section crystalLocations()
	{
		Section section = table("crystal", "Single input · where the crystal is", "SingleInputsTest.eachCrystalLocation",
			"Each place the crystal can be, at a place that warns. Hardcore, in combat, defaults.", "Crystal", "With player",
			"Inactivity teleport", "Left click teleports", "Expected");
		for (Crystal crystal : Crystal.NAMED)
		{
			Player player = Player.of(Account.HARDCORE).with(crystal);
			section.rows.add(List.of(crystal.location.name().toLowerCase().replace('_', ' '), yes(crystal.withPlayer()),
				onOff(crystal.active), yes(crystal.leftClickTeleport),
				expected(Rules.onArrival(player, Config.DEFAULTS, SingleInputsTest.WARNS, RealAreasTest.TICKS_AT_EACH_PLACE))));
		}
		return done(section);
	}

	static Section timeRemaining()
	{
		Section section = table("time-remaining", "Single input · time-remaining format, delay and threshold",
			"SingleInputsTest.timeRemainingForEachFormatDelayAndThreshold",
			"Each format × each crystal delay × a threshold below, at and above it. Active crystal, at a place that warns.",
			"Crystal delay", "Format", "Threshold entered", "Threshold in ticks", "Expected", "Message");
		for (int delay : SingleInputsTest.DELAYS)
		{
			Player player = Player.of(Account.HARDCORE).with(Crystal.ACTIVE.delay(delay));
			for (Config config : SingleInputsTest.timeRemainingConfigs(delay))
			{
				int crossing = Rules.timeRemainingTick(player.crystal, config);
				section.rows.add(List.of(delay + " ticks (" + Math.round(delay * 0.6) + " s)", format(config.timeFormat),
					String.valueOf(config.threshold), String.valueOf(Rules.thresholdTicks(config)),
					expected(Rules.sent(true, player, config, crossing + 3)), Rules.timeRemainingMessage(config)));
			}
		}
		return done(section);
	}

	static Section grace()
	{
		Section section = table("grace", "Single input · combat grace period", "SingleInputsTest.combatGracePeriodEdges",
			"Fighting, leaving, and coming back some ticks after combat was last seen. No crystal.", "Grace period",
			"Back after", "Seconds since combat", "Expected");
		for (int[] each : SingleInputsTest.GRACES_AND_GAPS)
		{
			section.rows.add(List.of(each[0] + " s", each[1] + " ticks", String.valueOf(Math.round(each[1] * 0.6)),
				expected(SingleInputsTest.expectedAfterGap(each[0], each[1]))));
		}
		return done(section);
	}

	static Section quests()
	{
		Section section = table("quests", "Single input · each area quest", "SingleInputsTest.eachQuestRemovesOnlyItsOwnArea",
			"Two made-up areas, each removed by a different quest, for each quest state. Hardcore, no crystal.", "Quests done",
			"Place", "Expected");
		for (Player.Quests quests : Player.Quests.values())
		{
			Player player = Player.HC_NO_CRYSTAL.with(quests);
			for (Area area : List.of(Area.boss("until Arm").untilQuest(Player.Quests.ARM),
				Area.boss("until The Final Dawn").untilQuest(Player.Quests.FINAL_DAWN)))
			{
				Place place = Place.region(area.name, SyntheticAreas.FIRST_SPARE_REGION, area);
				section.rows.add(List.of(quests(quests), area.name, expected(Rules.onArrival(player, Config.DEFAULTS, place,
					RealAreasTest.TICKS_AT_EACH_PLACE))));
			}
		}
		return done(section);
	}

	static Section realAreasPlayed()
	{
		Section section = table("real-played", "Real table · played", "RealAreasTest.everyRealPlacePlayedForEveryAccountAndProgress",
			"Every account type, quest state and diary state at every real place, under the defaults, without a crystal: "
				+ "checks the plugin reads the real quests and diary varbits.", "Account", "Quests done", "Diary", "Place", "Expected");
		for (Player player : RealAreasTest.playedPlayers())
		{
			for (Place place : Places.ALL)
			{
				section.rows.add(List.of(player.account.label, quests(player.quests), diary(player.diary), place.name,
					expected(Rules.onArrival(player, Config.DEFAULTS, place, RealAreasTest.TICKS_AT_EACH_PLACE))));
			}
		}
		return done(section);
	}

	static Section randomSample()
	{
		Section section = table("random", "Whole scenarios at random", "RandomSampleTest",
			"Random draws from everything at once, played end to end, seed " + RandomSampleTest.SEED + ". They catch one step "
				+ "starting to depend on another's inputs.", "#", "Area", "Standing in", "Instanced", "Account", "Crystal",
			"Quests done", "Diary", "In combat", "Hardcore only", "Area types on", "Teleport Disabled", "Everywhere",
			"Zulrah setting", "GH-only safe", "Region is", "Combat required", "Notify missing", "Notify inactive",
			"Notify left-click", "Threshold", "Grace", "Expected");
		for (RandomSampleTest.Sample s : RandomSampleTest.samples())
		{
			Config c = s.config;
			int region = s.place.regionId();
			String lists = c.excluded.contains(region) && c.included.contains(region) ? "excluded and included"
				: c.excluded.contains(region) ? "excluded" : c.included.contains(region) ? "included" : "in neither";
			String types = c.types.isEmpty() ? "none" : c.types.size() == 4 ? "all"
				: c.types.stream().map(ScenarioCatalog::name).collect(Collectors.joining(", "));
			section.rows.add(List.of(String.valueOf(s.index), s.area.toString(), s.place.entrancePart ? "entrance's region" : "own region",
				yes(s.place.instanced), s.player.account.label, s.player.crystal.toString().replace("crystal ", ""), quests(s.player.quests),
				diary(s.player.diary), yes(s.player.combat == Player.Combat.IN_COMBAT), onOff(c.requireHardcore), types,
				onOff(c.teleportDisabled), onOff(c.everywhere), onOff(c.excludeZulrahWithDiary), onOff(c.groupHardcoreRegionsSafe), lists,
				yes(c.requireCombat), onOff(c.notifyMissing), onOff(c.notifyInactive), onOff(c.notifyLeftClick),
				c.threshold == 0 ? "off" : c.threshold + " " + format(c.timeFormat), c.graceSeconds + " s",
				expected(Rules.onArrival(s.player, c, s.place, RandomSampleTest.TICKS_WATCHED))));
		}
		return done(section);
	}

	// ---- Displays, entrances and safeguards ----

	static Section displays()
	{
		Section section = table("displays", "Crystal displays", "DisplaysTest",
			"Each display drawn a frame at a time, at one place of each kind step 1 can make. Every display's on and "
				+ "\"everywhere\" switches are set alike, as no display reads another's.", "Place", "Account", "Hardcore only",
			"Crystal", "Displays", "Everywhere", "Only inactive widget", "Non-hardcore highlight", "Expected");
		for (DisplaysTest.Case each : DisplaysTest.cases())
		{
			Config c = each.config;
			section.rows.add(List.of(each.spot.name, each.player.account.label, onOff(c.requireHardcore), crystal(each.player.crystal),
				onOff(c.flag("enableInfoBox")), onOff(c.flag("alwaysDisplayInfoBox")), onOff(c.flag("onlyDisplayInactiveOnScreenWidget")),
				onOff(c.flag("enableNonHardcoreInventoryHighlight")), list(Rules.displays(each.spot.place, each.player, c))));
		}
		return done(section);
	}

	static Section entrances()
	{
		Section section = table("entrances", "Entrance warnings", "EntrancesTest",
			"A made-up area's entrance of each kind, played through the plugin: the overlay, the warning above \"Enter\" and "
				+ "\"Set crystal limit\". The three switches are set alike, as each output reads only its own.", "Entrance", "Overlay text rule", "Area",
			"Group hardcore only", "Only entrance warns", "Player past it", "Region excluded", "Area types", "Account",
			"Hardcore only", "Crystal", "Switches", "PvP world", "Overlay", "Menu", "Set limit");
		for (EntrancesTest.Case each : EntrancesTest.cases())
		{
			Config c = each.config;
			Rules.EntranceShows shows = Rules.entrance(each.kind, each.overlayText, each.place, each.past, each.player, c, each.pvp, EntrancesTest.LIMIT_SECONDS);
			section.rows.add(List.of(name(each.kind), yes(each.overlayText), name(each.area.type), yes(each.area.groupHardcoreOnly), yes(each.area.onlyEntranceWarns),
				yes(each.past), yes(c.excluded.contains(each.place.regionId())), c.types.isEmpty() ? "none" : "all",
				each.player.account.label, onOff(c.requireHardcore), crystal(each.player.crystal), onOff(c.flag("displayEntranceOverlay")),
				yes(each.pvp), shows.overlay == null ? "none" : name(shows.overlay) + (shows.overlayText ? ", with the menu's text" : ""), shows.menu == null ? "unchanged" : shows.menu,
				yes(shows.setLimit)));
		}
		return done(section);
	}

	static Section crystalChanges()
	{
		Section section = table("crystal-changes", "Changes while playing · the crystal", "ChangesWhilePlayingTest.theCrystalChangingInside",
			"Hardcore at Cerberus: every crystal changing into every other, before what was raised on entering is sent (tick 2) "
				+ "and after (tick 6), in combat or with a fight on tick 9. Notifications are raised on entering only.",
			"From", "To", "On tick", "Combat", "Time remaining", "Expected");
		for (ChangesWhilePlayingTest.Timeline each : ChangesWhilePlayingTest.crystalChanges())
		{
			Map.Entry<Integer, List<Rules.Change>> first = each.changes.entrySet().iterator().next();
			section.rows.add(List.of(crystal(each.player.crystal), first.getValue().get(0).toString(), String.valueOf(first.getKey()),
				each.player.combat == Player.Combat.IN_COMBAT ? "throughout" : "from tick 9",
				each.config.threshold == 0 ? "off" : each.config.threshold + " ticks", expected(each.expected())));
		}
		return done(section);
	}

	static Section placeChanges()
	{
		Section section = table("place-changes", "Changes while playing · the place", "ChangesWhilePlayingTest.thePlaceChangingInside",
			"Settings, a quest, the Zulrah revive and moving, changing what the place is while the player stays.",
			"Place", "Settings", "Changes", "Account", "Crystal", "Expected");
		for (ChangesWhilePlayingTest.Timeline each : ChangesWhilePlayingTest.placeChanges())
		{
			StringBuilder changes = new StringBuilder();
			each.changes.forEach((tick, list) -> list.forEach(change -> changes.append(changes.length() == 0 ? "" : ", ")
				.append(change).append(" @").append(tick)));
			section.rows.add(List.of(each.place.name, each.config.toString(), changes.toString(), each.player.account.label,
				crystal(each.player.crystal), expected(each.expected())));
		}
		return done(section);
	}

	static Section safeguards()
	{
		Section section = table("safeguards", "Safeguards", "SafeguardsTest",
			"Each safeguarded boss: logging out in the lobby and the fight (and between floors), the lobby panel, and the "
				+ "six-hour warning at the entrance.", "Boss", "Logout mode", "Six-hour mode", "Account", "Hardcore only", "Crystal",
			"Bug info", "Fix info", "Logout setting", "Due", "Logout blocked", "Panel", "Entrance overlay", "Entrance menu");
		for (SafeguardsTest.Case each : SafeguardsTest.cases())
		{
			SafeguardsTest.Seen seen = SafeguardsTest.expected(each);
			List<String> blocked = new ArrayList<>();
			seen.logoutBlocked.forEach((spot, value) -> { if (value) blocked.add(name(spot)); });
			List<String> panel = new ArrayList<>();
			seen.panel.forEach(part -> panel.add(name(part)));
			section.rows.add(List.of(each.boss.name, name(each.logoutMode), name(each.sixHourMode), each.player.account.label,
				onOff(each.config.requireHardcore), crystal(each.player.crystal), onOff(each.bugInfo), onOff(each.fixInfo),
				onOff(each.logoutSetting), yes(each.due), blocked.isEmpty() ? "nowhere" : String.join(", ", blocked),
				panel.isEmpty() ? "none" : String.join(", ", panel), seen.entranceOverlay, seen.entranceMenu));
		}
		return done(section);
	}

	private static String crystal(Crystal crystal)
	{
		return crystal.toString().replaceFirst("^crystal ", "");
	}

	private static String list(java.util.Collection<String> shown)
	{
		return shown.isEmpty() ? "nothing" : String.join(", ", shown);
	}

	// ---- Single scenarios written as tests ----

	private static final Map<String, String[]> EVENTS = Map.of(
		"hoppingInsideDoesNotNotifyAgain", new String[]{"Notified inside, then hop worlds", "nothing more"},
		"loggingInAgainInsideNotifiesAgain", new String[]{"Notified inside, then log out and in", "missing@1, inactive@2"},
		"restartingThePluginInsideNotifiesAgain", new String[]{"Notified inside, then switch the plugin off and on", "missing@1, inactive@2"},
		"inputRestartsTheCountdown", new String[]{"6 s delay, threshold 4 ticks; input on tick 9", "time-remaining@6, time-remaining@15"},
		"inputDropsAWarningWaitingForCombat", new String[]{"As above out of combat; input on tick 9, fight from tick 10",
			"time-remaining@15 (the one held for combat is dropped)"});

	private static final Map<String, String[]> TRANSITIONS = Map.of(
		"enablingMissingWhileInsideDeliversThePendingWarningOnce", new String[]{"Enable the missing-crystal notification after entering Cerberus", "one pending warning"},
		"theRegionWestOfCerberusIsInNoArea", new String[]{"The walk's starting region is in no area", "no area"},
		"walkingInNotifiesOnTheFirstTickInside", new String[]{"HC, no crystal: walk 64 tiles east into Cerberus over 8 ticks",
			"missing@4, inactive@5"},
		"stayingNotifiesOnlyOnce", new String[]{"HC, no crystal: stay at Cerberus 50 ticks", "missing, inactive, once"},
		"leavingAndComingBackNotifiesAgain", new String[]{"HC, no crystal: leave Cerberus and walk back", "missing, inactive again"},
		"movingBetweenWarningRegionsDoesNotNotifyAgain", new String[]{"HCGIM, no crystal: Fight Caves, then teleport to the Inferno",
			"nothing more"},
		"aSafeRegionBetweenWarningRegionsCountsAsLeaving", new String[]{"HC, no crystal: Cerberus, Fight Caves (safe), Cerberus",
			"nothing in the Fight Caves; missing, inactive on return"},
		"notificationsWaitForCombat", new String[]{"HC, no crystal, not fighting at Cerberus; then fight", "nothing, then missing@1, inactive@2"},
		"leavingBeforeCombatDropsWhatWasWaiting", new String[]{"HC, no crystal, not fighting at Cerberus; leave, then fight",
			"nothing"});

	private static final Map<String, String[]> DEBUG = Map.of(
		"theAccountTypeOverride", new String[]{"Regular and hardcore accounts, each override, at Cerberus and the Fight Caves",
			"acts as the override's account type in a developer build only"},
		"theZulrahDiaryOverride", new String[]{"Each diary state and override, with Zulrah's setting on and off",
			"the override decides Zulrah in a developer build, with the setting on"},
		"theLoginTimeOverride", new String[]{"Each boss's lobby, warning at 30 ticks, overrides -1, 0, 29, 30 and 5000",
			"six-hour warning from 30, in a developer build only"},
		"debugEntrances", new String[]{"An object listed as a debug entrance, at Cerberus and nowhere",
			"warned about at Cerberus with debug mode on in a developer build; never where no area applies"},
		"theDebugOverlay", new String[]{"Developer build, debug mode and \"show debug overlay\" each on and off", "shown with all three"});

	private static final Map<String, String[]> BOUNDARIES = Map.of(
		"sendingReadsOnlyItsOwnSettings", new String[]{"Step 3 reads only its 7 settings", "pass"},
		"sendingHearsOnlyTheAnswersOfStepsOneAndTwo", new String[]{"Step 3 hears only \"in a warning region\" and \"account on\"", "pass"},
		"sendingReadsOnlyTheseCrystalFacts", new String[]{"Step 3 reads only 6 crystal facts", "pass"},
		"onlyStepThreeNotifies", new String[]{"Only the notification monitor sends notifications", "pass"},
		"stepOneReadsOnlyItsOwnSettings", new String[]{"Step 1 reads only its 9 settings; the area rules read none", "pass"},
		"stepTwoReadsOnlyHardcoreOnly", new String[]{"Step 2 reads only \"hardcore accounts only\"", "pass"});

	private static final Map<String, String[]> ENTRANCE_SITUATIONS = Map.ofEntries(
		Map.entry("everyBossEntranceInARegionIsHighlighted", new String[]{"Three bosses' entrances in one region",
			"all highlighted"}),
		Map.entry("entrancesSideBySideWarnByTheirOwnLimits", new String[]{"Two entrances side by side, one limit above the crystal, one below",
			"only the one below warns"}),
		Map.entry("copiesOfAnEntranceAreAllHighlightedUnlessOnlyTheClosestCounts", new String[]{
			"Two copies of an entrance, plain and marked closest; the player walks between them",
			"both highlighted; marked closest, only the nearer, following the player"}),
		Map.entry("anIdSharedByTwoBossesIsMatchedByWhereItStands", new String[]{"One ID, two bosses, each found in its own chunk",
			"each copy warns and offers its own boss's limit"}),
		Map.entry("anEntranceLimitedToRegionsIsHighlightedOnlyWhileThePlayerIsInThem", new String[]{
			"Walk across the boundary of the entrance's allowed regions", "highlighted only on the allowed side"}),
		Map.entry("onlyTheEntrancesAheadWarn", new String[]{"Entrances behind and ahead of the player", "only those ahead"}),
		Map.entry("anEntranceInsideAnInstanceIsHighlighted", new String[]{"An entrance inside an instance", "highlighted"}),
		Map.entry("aDoorOverTheBorderIsHighlightedOnlyWhenItMatchesFromAnyRegion", new String[]{
			"A door just over the region border, plain and marked from any region", "highlighted only when so marked"}),
		Map.entry("entrancesStayHighlightedThroughASceneReload", new String[]{"Object and NPC entrances, then a scene reload",
			"still highlighted"}),
		Map.entry("anEntranceEndsWhenItsNpcChangesOrItsFightStarts", new String[]{"An NPC entrance changes; its boss's fight starts",
			"no longer highlighted"}),
		Map.entry("eachEnterInAMenuGetsItsOwnWarningAndEachBossOneLimit", new String[]{"A menu with several bosses' \"Enter\"",
			"each its own warning; one limit option per boss"}),
		Map.entry("aDebugEntranceWithATableIdKeepsTheTablesRules", new String[]{"A debug entrance with a prioritized table entrance's ID",
			"stays prioritized"}));

	private static final Map<String, String[]> PLACE_SITUATIONS = Map.of(
		"overlappingAreasFollowTheStrongest", new String[]{"A safe and a dangerous area in one region, either order; a safe area over an entrance-only one",
			"warns; nothing, the entrance included"},
		"changingFloorLeavesAndEntersAnAreaOnOneFloor", new String[]{"An area on the ground floor only; upstairs, down, up, down",
			"warns on each arrival downstairs"},
		"walkingBetweenExcludedAndIncludedRegions", new String[]{"Cerberus excluded, the region west of it included; walk back and forth",
			"warns on each arrival in the included region"});

	private static final Map<String, String[]> SESSION_SITUATIONS = Map.of(
		"usingTheCrystalShowsTheTeleportNpcAndRaisesNothing", new String[]{"Teleport NPC on; teleport animation, then the crystal goes",
			"the NPC shows; nothing sent"},
		"movingTheCrystalIsNotUsingIt", new String[]{"Teleport NPC on, fighting; teleport animation, crystal moved to worn",
			"no NPC; nothing sent"},
		"anotherAccountLoggingInIsReadAfresh", new String[]{"No crystal: HC, regular and HC at Cerberus; HCGIM and HC at the Fight Caves",
			"warns HC at Cerberus and HCGIM at the Fight Caves only"},
		"anotherSettingsProfileAppliesAtOnce", new String[]{"Raids off in a raid, then a profile with them on; limit 10 s, then a profile with 2 s",
			"warns on switching; the entrance turns to the over-limit fill"},
		"restartingMidCountdownKeepsTheCountdown", new String[]{"12 s delay, warning at 5 ticks; restart the plugin on tick 8",
			"the same time-remaining warning as without the restart"});

	private static final Map<String, String[]> SAFEGUARD_JOURNEYS = Map.of(
		"disconnectCountsTowardsTheLobbyWarning", new String[]{"Disconnect in the lobby before the warning comes due", "the panel warns after reconnect"},
		"disablingCrystalMenuWarningsLeavesTheSixHourWarning", new String[]{"Disable the crystal warning while both warnings apply", "the six-hour warning takes the top menu slot"},
		"lobbyFightLobbyThenASecondBoss", new String[]{"Lobby, fight, lobby of one boss, then another's lobby and fight",
			"logout blocked only in the fight of the boss that blocks it; each lobby's six-hour warning by its own boss"},
		"theSixHourWarningComesDueInTheLobby", new String[]{"Warning at 10 ticks; wait in the lobby", "the warning and the menu message come up"});

	/** The listed test methods of this class, failing when one is missing from the descriptions so the page keeps up. */
	private static Section described(String id, String title, String test, String summary, Class<?> type, Map<String, String[]> descriptions)
	{
		Section section = table(id, title, test, summary, "Test", "Scenario", "Expected");
		Set<String> methods = new TreeSet<>();
		for (Method method : type.getDeclaredMethods()) if (method.isAnnotationPresent(Test.class)) methods.add(method.getName());
		if (type == SingleInputsTest.class) methods.retainAll(descriptions.keySet());
		Set<String> missing = new TreeSet<>(methods);
		missing.removeAll(descriptions.keySet());
		if (!missing.isEmpty()) throw new IllegalStateException(type.getSimpleName() + " tests not described on the page: " + missing);
		for (String method : methods)
		{
			String[] text = descriptions.get(method);
			section.rows.add(List.of(method, text[0], text[1]));
		}
		return done(section);
	}

	// ---- Plumbing ----

	private static Section table(String id, String title, String test, String summary, String... columns)
	{
		Section section = new Section(id, title, test, summary, "table");
		section.columns = Arrays.asList(columns);
		section.rows = new ArrayList<>();
		return section;
	}

	private static Section done(Section section)
	{
		section.checks = section.rows.size();
		return section;
	}

	private static String expected(List<String> sent)
	{
		return sent.isEmpty() ? "nothing" : String.join(", ", sent);
	}

	private static String yes(boolean value)
	{
		return value ? "yes" : "no";
	}

	private static String onOff(boolean value)
	{
		return value ? "on" : "off";
	}

	private static String name(Enum<?> value)
	{
		String text = value.name().toLowerCase().replace('_', ' ');
		return Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}

	private static String name(AreaType type)
	{
		return name((Enum<?>) type);
	}

	private static String name(AreaResult result)
	{
		return name((Enum<?>) result);
	}

	private static String safeRule(Place.SafeRule rule)
	{
		switch (rule)
		{
			case ALWAYS: return "always safe";
			case WHILE_REVIVE_UNUSED: return "while diary revive unused";
			case WHILE_REVIVE_UNUSED_WITH_SETTING: return "while revive unused + setting";
			default: return "none";
		}
	}

	private static String quests(Player.Quests quests)
	{
		switch (quests)
		{
			case ARM_ONLY: return "Arm only";
			case FINAL_DAWN_ONLY: return "Final Dawn only";
			case ALL: return "both";
			default: return "none";
		}
	}

	private static String diary(Player.Diary diary)
	{
		switch (diary)
		{
			case ELITE_REVIVE_UNUSED: return "elite, revive unused";
			case ELITE_REVIVE_USED: return "elite, revive used";
			default: return "no elite";
		}
	}

	private static String format(InactivityTimeFormat format)
	{
		switch (format)
		{
			case GAME_TICKS: return "ticks";
			case SECONDS_MMSS: return "seconds (M:SS)";
			default: return "seconds";
		}
	}

	private static String gzipBase64(String text) throws IOException
	{
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (GZIPOutputStream gzip = new GZIPOutputStream(bytes))
		{
			gzip.write(text.getBytes(StandardCharsets.UTF_8));
		}
		return Base64.getEncoder().encodeToString(bytes.toByteArray());
	}
}
