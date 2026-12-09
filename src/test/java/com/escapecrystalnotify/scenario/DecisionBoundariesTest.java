package com.escapecrystalnotify.scenario;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The split the scenario tests rely on: each step of the decision reads only the inputs its tests cross. Read from
 * the plugin's source, so a change that gives a step a new input fails here first; then add that input to the
 * step's cross-product (and to {@link Rules}) and update the list below.
 */
public class DecisionBoundariesTest
{
	private static final Path MAIN = Paths.get("src", "main", "java", "com", "escapecrystalnotify");

	/** Step 3 reads these settings, and nothing else of the plugin's own. */
	@Test
	public void sendingReadsOnlyItsOwnSettings() throws IOException
	{
		assertEquals(Set.of("notificationInactivityTimeFormat", "notifyTimeUntilTeleportThreshold", "requireCombatForNotifications",
			"combatGracePeriodSeconds", "notifyMissing", "notifyInactive", "notifyNonLeftClickTeleport"),
			found("notification/NotificationMonitor.java", "config\\.(\\w+)\\("));
	}

	/** Step 3 hears only one thing from steps 1 and 2 each: whether the place warns, and whether the account is on. */
	@Test
	public void sendingHearsOnlyTheAnswersOfStepsOneAndTwo() throws IOException
	{
		assertEquals(Set.of("getState().isInWarningRegion"), found("notification/NotificationMonitor.java", "\\blocation\\.((?:\\w+\\(\\)\\.)*\\w+)\\("));
		assertEquals(Set.of("isAccountTypeEnabled"), found("notification/NotificationMonitor.java", "account\\.(\\w+)\\("));
	}

	/** Step 3 reads only these parts of the crystal's state. */
	@Test
	public void sendingReadsOnlyTheseCrystalFacts() throws IOException
	{
		Set<String> facts = found("notification/NotificationMonitor.java", "state\\.(\\w+)\\(");
		facts.addAll(found("notification/NotificationMonitor.java", "crystal\\.getState\\(\\)\\.(\\w+)\\("));
		assertEquals(Set.of("isWithPlayer", "isActive", "isLeftClickTeleportEnabled", "isInactivityTeleportActive",
			"getExpectedTicksUntilTeleport", "getExpectedServerInactivityTicks"), facts);
	}

	/** Only step 3 sends notifications. */
	@Test
	public void onlyStepThreeNotifies() throws IOException
	{
		Set<String> senders = new TreeSet<>();
		try (Stream<Path> files = Files.walk(MAIN))
		{
			for (Path file : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator)
			{
				if (Files.readString(file).contains("notifier.notify(")) senders.add(MAIN.relativize(file).toString().replace('\\', '/'));
			}
		}
		assertEquals(Set.of("notification/NotificationMonitor.java"), senders);
	}

	/** Step 1's settings: the area selection's, then the player's own region settings over it. */
	@Test
	public void stepOneReadsOnlyItsOwnSettings() throws IOException
	{
		assertEquals(Set.of("displayBosses", "displayRaids", "displayDungeons", "displayMinigames", "displayAreas", "displayTeleportDisabled",
			"excludeSafeForRegularHardcoreRegions", "includeRegionIds", "excludeRegionIds"),
			found("location/monitors/SelectedRegions.java", "config\\.(\\w+)\\("));
		assertEquals(Set.of("displayEverywhere"), found("location/monitors/LocationMonitor.java", "config\\.(\\w+)\\("));
		for (String file : new String[]{"AreaDefinition.java", "AreaIndex.java", "AreaSelection.java", "AreaResult.java",
			"PlaceConditions.java", "AreaDeathType.java"})
		{
			assertTrue(file + " reads no settings", found("location/areas/" + file, "config\\.(\\w+)\\(").isEmpty());
		}
	}

	/** Step 2 reads one setting and the account type. */
	@Test
	public void stepTwoReadsOnlyHardcoreOnly() throws IOException
	{
		String source = Files.readString(MAIN.resolve("account/monitors/AccountMonitor.java"));
		Matcher method = Pattern.compile("public boolean isAccountTypeEnabled\\(\\)\\s*\\{(.*?)\\n\\t\\}", Pattern.DOTALL).matcher(source);
		assertTrue(method.find());
		assertEquals(Set.of("requireHardcoreAccountType"), found(method.group(1), Pattern.compile("config\\.(\\w+)\\(")));
	}

	private static Set<String> found(String file, String regex) throws IOException
	{
		return found(Files.readString(MAIN.resolve(file)), Pattern.compile(regex));
	}

	private static Set<String> found(String source, Pattern pattern)
	{
		Set<String> found = new TreeSet<>();
		Matcher matcher = pattern.matcher(source);
		while (matcher.find()) found.add(matcher.group(1));
		return found;
	}
}
