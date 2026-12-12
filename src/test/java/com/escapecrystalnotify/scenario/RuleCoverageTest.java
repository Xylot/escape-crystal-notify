package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.location.areas.AreaBuilder;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.Test;
import static java.util.Map.entry;
import static org.junit.Assert.assertEquals;

/**
 * The scenario tests cross fixed, hand-written inputs, so a new area or entrance rule, or a new crystal fact, is
 * untested until someone adds it. These lists fail when one is added, so the new rule or fact gets a place in the
 * tests: add it where it belongs, then add it here with where it is tested.
 */
public class RuleCoverageTest
{
	private static final Path MAIN = Paths.get("src", "main", "java", "com", "escapecrystalnotify");

	/**
	 * Every {@link EntranceDefinition} rule, and where it is tested. One that changes what an entrance warns or shows
	 * belongs in {@code Rules.EntranceKind} and {@link EntrancesTest}; one that changes when it is tracked or where
	 * it counts, in a unit test.
	 */
	private static final Map<String, String> ENTRANCE_RULES = Map.ofEntries(
		entry("object", "SyntheticAreas.build, for every made-up entrance"),
		entry("npc", "SafeguardsTest"),
		entry("objectOrNpc", "ClosestEntranceTest"),
		entry("debug", "DebugOverridesTest, EntranceDefinitionTest"),
		entry("prioritized", "EntrancesTest: Rules.EntranceKind.PRIORITIZED"),
		entry("crystalDisabled", "EntrancesTest: Rules.EntranceKind.CRYSTAL_DOES_NOT_WORK"),
		entry("logoutBug", "SafeguardsTest, the six-hour warning at the entrance; LocatedEntranceTest"),
		entry("regions", "SyntheticAreas.build"),
		entry("onlyEntranceWarns", "AreaRulesTest: Place.Area.onlyEntranceWarns"),
		entry("insideWhen", "EntrancesTest, with the player past the entrance; LocatedEntranceTest"),
		entry("warnsInChunks", "AreaBuilderTest"),
		entry("foundInChunks", "LocatedEntranceTest, ClosestEntranceTest"),
		entry("onPlane", "LocatedEntranceTest, PlaceConditionsTest"),
		entry("onInstancePlanes", "PlaceConditionsTest, AreaResultTest"),
		entry("whenVarbit", "LocatedEntranceTest, PlaceConditionsTest"),
		entry("whenCarrying", "EntranceSituationsTest, AreaBuilderTest, PlaceConditionsTest; GameReadsTest"),
		entry("onlyInRegions", "PlaceConditionsTest, LocatedEntranceTest; EntranceSituationsTest"),
		entry("closest", "ClosestEntranceTest; EntranceSituationsTest"),
		entry("respawnsInPlace", "EntranceRemovalTest"),
		entry("clearedOnDespawn", "EntranceRemovalTest"),
		entry("goneWhenChanged", "EntranceLifecycleTest; EntranceSituationsTest"),
		entry("despawnsAs", "EntranceRemovalTest"),
		entry("goneWhenNpcSpawns", "EntranceSituationsTest"),
		entry("fromAnyRegion", "DebugSpawnTest; EntranceSituationsTest"),
		entry("sharedText", "CrystalLimitsTest.neighbouringCopiesMarkedSharedTextDrawTheirWarningOnceBetweenThem"),
		entry("overlayText", "EntrancesTest: Case.overlayText; EntranceWarningsTest"));

	/**
	 * Every {@link AreaBuilder} rule, and where it is tested. One that changes whether a place warns belongs in
	 * {@code Place.Area}, {@link SyntheticAreas#allKinds}, {@link SyntheticAreas#build}, {@code Rules.area} and
	 * {@link PlacesTest}; one that changes where inside an area counts, in {@code AreaBuilderTest}.
	 */
	private static final Map<String, String> AREA_RULES = Map.ofEntries(
		entry("boss", "AreaRulesTest: Place.Area.type"),
		entry("raid", "AreaRulesTest: Place.Area.type"),
		entry("dungeon", "AreaRulesTest: Place.Area.type"),
		entry("minigame", "AreaRulesTest: Place.Area.type"),
		entry("area", "AreaRulesTest: Place.Area.type"),
		entry("regions", "SyntheticAreas.build"),
		entry("groupHardcoreOnly", "AreaRulesTest: Place.Area.groupHardcoreOnly"),
		entry("teleportDisabled", "AreaRulesTest: Place.Area.teleportDisabled"),
		entry("untilQuestCompleted", "AreaRulesTest: Place.Area.quest"),
		entry("onlyInInstance", "AreaRulesTest: Place.Area.onlyInInstance"),
		entry("safe", "AreaRulesTest: Place.SafeRule.ALWAYS"),
		entry("safeWhileVarbits", "AreaRulesTest: Place.SafeRule.WHILE_REVIVE_UNUSED"),
		entry("onlyWithSetting", "AreaRulesTest: Place.SafeRule.WHILE_REVIVE_UNUSED_WITH_SETTING; DebugOverridesTest"),
		entry("warnsInChunks", "AreaBuilderTest"),
		entry("excludeChunks", "AreaBuilderTest, AreaResultTest"),
		entry("onPlane", "AreaBuilderTest, PlaceConditionsTest; PlaceSituationsTest"),
		entry("onInstancePlanes", "AreaBuilderTest, PlaceConditionsTest"),
		entry("whenVarbit", "AreaBuilderTest, PlaceConditionsTest"),
		entry("whenCarrying", "AreaBuilderTest, PlaceConditionsTest"),
		entry("icon", "AreaTableTest"),
		entry("crystalLimit", "CrystalLimitDefaultsTest, AreaTableTest"));

	/**
	 * Every fact {@link CrystalState} gives, and where it is tested. One a display, entrance or notification reads
	 * belongs in the scenario {@link Crystal} (a field, {@code applyTo} and probably {@code Crystal.NAMED}) and in
	 * {@link Rules}.
	 */
	private static final Map<String, String> CRYSTAL_FACTS = Map.ofEntries(
		entry("isWithPlayer", "Crystal.location"),
		entry("isItemsStored", "DebugReportTest"),
		entry("isCrystalStored", "DebugReportTest"),
		entry("isActive", "Crystal.active"),
		entry("isInactivityTeleportActive", "Crystal.location and Crystal.active"),
		entry("isLeftClickTeleportEnabled", "Crystal.leftClick"),
		entry("getInactivityTicks", "Crystal.delay: SingleInputsTest; DebugReportTest"),
		entry("getInactivitySeconds", "Crystal.delay: EntrancesTest's limits"),
		entry("getExpectedServerInactivityTicks", "ticks played: SingleInputsTest, ChangesWhilePlayingTest"),
		entry("getExpectedServerInactivitySeconds", "DebugReportTest"),
		entry("getExpectedTicksUntilTeleport", "ticks played: SingleInputsTest, ChangesWhilePlayingTest"),
		entry("getExpectedSecondsUntilTeleport", "DisplayAndRegionFixesTest; DebugReportTest"),
		entry("getDisplayedTicksUntilTeleport", "CountdownTest; DebugReportTest"),
		entry("getTeleportLeadTicks", "TeleportLeadOverrideTest; DebugReportTest"),
		entry("isTeleportPending", "CountdownTest; DisplayAndRegionFixesTest; DebugReportTest"),
		entry("isTimeExpired", "DisplayAndRegionFixesTest; InactivityTest; DebugReportTest"),
		entry("isRingOfLifeActive", "InactivityTest; DebugReportTest"),
		entry("getClientIdleCycles", "InactivityTest; DebugReportTest"),
		entry("isMoving", "InactivityTest; DebugReportTest"),
		entry("getTeleportHoldTicks", "InactivityTest; DebugReportTest"));

	/**
	 * Which crystal facts each class outside {@code crystal/monitors} reads. A new reader, or a reader reading a
	 * fact it did not, fails here: check the scenario test for that output varies the fact, then update this list.
	 */
	private static final Map<String, Set<String>> CRYSTAL_READERS = Map.ofEntries(
		entry("EscapeCrystalNotifyPlugin.java", Set.of()),
		entry("crystal/overlays/CrystalStatusText.java", Set.of("isWithPlayer", "isActive", "isTeleportPending",
			"isTimeExpired", "getInactivityTicks", "getInactivitySeconds", "getDisplayedTicksUntilTeleport")),
		entry("crystal/overlays/infobox/InfoBoxController.java", Set.of("isInactivityTeleportActive")),
		entry("crystal/overlays/inventory/InventoryOverlay.java", Set.of("isActive", "isWithPlayer")),
		entry("crystal/overlays/model/Crystal3d.java", Set.of("isWithPlayer", "isActive", "getInactivityTicks",
			"getDisplayedTicksUntilTeleport")),
		entry("crystal/overlays/player/PlayerOutlineOverlay.java", Set.of("isInactivityTeleportActive")),
		entry("crystal/overlays/widget/ActiveCrystalOverlay.java", Set.of("isInactivityTeleportActive", "isLeftClickTeleportEnabled",
			"getInactivityTicks")),
		entry("crystal/overlays/widget/InactiveCrystalOverlay.java", Set.of("isInactivityTeleportActive")),
		entry("crystal/teleport/TeleportNpcTrigger.java", Set.of()),
		entry("debug/DebugReport.java", CRYSTAL_FACTS.keySet()),
		entry("location/entrances/warnings/EntranceWarnings.java", Set.of("isInactivityTeleportActive", "getInactivitySeconds")),
		entry("notification/NotificationMonitor.java", Set.of("isWithPlayer", "isActive", "isInactivityTeleportActive",
			"isLeftClickTeleportEnabled", "getExpectedServerInactivityTicks", "getExpectedTicksUntilTeleport")));

	@Test
	public void everyEntranceRuleSaysWhereItIsTested()
	{
		assertEquals("A new entrance rule: test it, then list it in ENTRANCE_RULES",
			new TreeSet<>(ENTRANCE_RULES.keySet()), rules(EntranceDefinition.class));
	}

	@Test
	public void everyAreaRuleSaysWhereItIsTested()
	{
		assertEquals("A new area rule: test it, then list it in AREA_RULES",
			new TreeSet<>(AREA_RULES.keySet()), rules(AreaBuilder.class));
	}

	@Test
	public void everyCrystalFactSaysWhereItIsTested()
	{
		Set<String> facts = Stream.of(CrystalState.class.getDeclaredMethods())
			.filter(m -> Modifier.isPublic(m.getModifiers()) && !Modifier.isStatic(m.getModifiers()))
			.map(Method::getName)
			.filter(name -> name.startsWith("get") || name.startsWith("is"))
			.collect(Collectors.toCollection(TreeSet::new));
		assertEquals("A new crystal fact: test it, then list it in CRYSTAL_FACTS", new TreeSet<>(CRYSTAL_FACTS.keySet()), facts);
	}

	@Test
	public void everyCrystalReaderIsListedWithWhatItReads() throws IOException
	{
		Pattern fact = Pattern.compile("(?:\\.|::)(" + String.join("|", CRYSTAL_FACTS.keySet()) + ")\\b");
		Map<String, Set<String>> found = new TreeMap<>();
		try (Stream<Path> files = Files.walk(MAIN))
		{
			for (Path file : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator)
			{
				String name = MAIN.relativize(file).toString().replace('\\', '/');
				if (name.startsWith("crystal/monitors/")) continue;
				String source = Files.readString(file);
				if (!source.contains("CrystalMonitor") && !source.contains("CrystalState")) continue;
				Set<String> read = new TreeSet<>();
				Matcher matcher = fact.matcher(source);
				while (matcher.find()) read.add(matcher.group(1));
				found.put(name, read);
			}
		}
		Map<String, Set<String>> expected = new TreeMap<>();
		CRYSTAL_READERS.forEach((file, read) -> expected.put(file, new TreeSet<>(read)));
		assertEquals("A class reads crystal facts it did not: check its scenario test varies them, then update CRYSTAL_READERS",
			expected, found);
	}

	/** The public methods that build up a rule: every one returning the class itself, the factories included. */
	private static Set<String> rules(Class<?> type)
	{
		return Stream.of(type.getDeclaredMethods())
			.filter(m -> Modifier.isPublic(m.getModifiers()) && m.getReturnType() == type)
			.map(Method::getName)
			.collect(Collectors.toCollection(TreeSet::new));
	}
}
