package com.escapecrystalnotify.differential;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import org.junit.Assume;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks the harness itself, so a quiet differential run means the versions agree, not that nothing was seen. */
public class HarnessSelfTest
{
	private static Scenario sample()
	{
		return Scenarios.enterBossRegion(Scenario.Account.HARDCORE, Scenarios.Crystal.MISSING);
	}

	/** Every probe must find its value in each version, or a rename has hidden a key from the comparison. */
	@Test
	public void everyProbeResolvesInEveryVersion() throws Exception
	{
		List<String> problems = new ArrayList<>();
		for (PluginVersion version : versions())
		{
			Trace trace = Runner.run(version, sample());
			for (Map.Entry<String, String> value : trace.records.get(0).values.entrySet())
			{
				if (Snapshots.UNRESOLVED.equals(value.getValue())) problems.add(version + ": " + value.getKey());
			}
		}
		assertTrue("Probes that resolve to nothing; add the new name to Snapshots.PROBES: " + problems, problems.isEmpty());
	}

	@Test
	public void aVersionMatchesItself() throws Exception
	{
		for (PluginVersion version : versions())
		{
			List<Differ.Difference> differences = Differ.compare(Runner.run(version, sample()), Runner.run(version, sample()));
			assertTrue(version + " differs from itself: " + describe(differences), differences.isEmpty());
		}
	}

	/** A deliberate change to the candidate must show up as differences in what the plugin knows and does. */
	@Test
	public void aDeliberateChangeIsCaught() throws Exception
	{
		Scenario normal = sample();
		Scenario broken = sample();
		broken.mutation = session ->
		{
			Set<Integer> everyRegion = java.util.stream.IntStream.range(0, 1 << 16).boxed().collect(java.util.stream.Collectors.toSet());
			for (Object owner : new Snapshots(session).graph()) setIfPresent(owner, "excludedRegionIds", everyRegion);
		};
		List<Differ.Difference> differences = Differ.compare(Runner.run(Suite.CANDIDATE, normal), Runner.run(Suite.CANDIDATE, broken));
		assertTrue("Excluding every region changed nothing", differences.stream().anyMatch(d -> d.key.equals("location.atNotifyRegion")));
		assertTrue("Excluding every region sent no different notifications", differences.stream().anyMatch(d -> d.key.equals("out")));
	}

	@Test
	public void scenarioAnchorsAreWhereTheTablesSay()
	{
		assertFalse("The neutral spot must be in no region table", Suite.CATALOG.regions.contains(
			Catalog.regionOf(Sweeps.NEUTRAL.getX(), Sweeps.NEUTRAL.getY())));
		assertTrue("The boss region used by the scenarios must be listed", Suite.CATALOG.regions.contains(
			Catalog.regionOf(Scenarios.BOSS[0], Scenarios.BOSS[1])));
	}

	@Test
	public void goldenTracesRoundTrip() throws Exception
	{
		Trace trace = Runner.run(Suite.CANDIDATE, sample());
		Path dir = Files.createTempDirectory("golden");
		for (String name : new String[]{"plain.trace", "zipped.trace.gz"})
		{
			trace.write(dir.resolve(name));
			Trace read = Trace.read(dir.resolve(name));
			assertEquals(name, List.of(), describe(Differ.compare(trace, read)));
			assertEquals(trace.records.size(), read.records.size());
		}
	}

	/** Instances: a point inside one must come back to the same real tile for every rotation. */
	@Test
	public void instanceCoordinatesRoundTrip()
	{
		for (int rotation = 0; rotation < 4; rotation++)
		{
			FakeGame game = new FakeGame();
			game.movePlayer(new net.runelite.api.coords.WorldPoint(3205, 3210, 1));
			game.setInstance(true, rotation);
			game.setContainer(InventoryID.INV, ItemID.TOB_TELEPORT);
			for (int dx = -10; dx <= 10; dx += 3)
			{
				net.runelite.api.coords.WorldPoint real = new net.runelite.api.coords.WorldPoint(3205 + dx, 3210 - dx, 1);
				net.runelite.api.coords.WorldPoint back = net.runelite.api.coords.WorldPoint.fromLocalInstance(game.client(), game.local(real, FakeGame.TOP_VIEW));
				assertEquals("rotation " + rotation, real, back);
			}
		}
	}

	/** The fake camera must put the player and nearby entities on the canvas, or scene overlays draw nothing. */
	@Test
	public void theCameraShowsThePlayerAndNearbyEntities()
	{
		FakeGame game = new FakeGame();
		net.runelite.api.coords.WorldPoint at = new net.runelite.api.coords.WorldPoint(3205, 3210, 0);
		game.movePlayer(at);
		net.runelite.api.Point player = net.runelite.api.Perspective.localToCanvas(game.client(), game.local(at, FakeGame.TOP_VIEW), 0);
		assertTrue("player off screen: " + player, player != null && player.getX() > 0 && player.getX() < FakeGame.VIEWPORT_WIDTH
			&& player.getY() > 0 && player.getY() < FakeGame.VIEWPORT_HEIGHT);
		for (int[] offset : new int[][]{{0, 0}, {-3, 0}, {3, 0}, {0, -3}, {0, 3}})
		{
			FakeGame.Entity door = game.spawn(FakeGame.Kind.GAME_OBJECT, 1, new net.runelite.api.coords.WorldPoint(
				at.getX() + offset[0], at.getY() + offset[1], 0), FakeGame.TOP_VIEW);
			java.awt.Shape hull = ((net.runelite.api.GameObject) door.proxy).getConvexHull();
			assertTrue("no hull at " + java.util.Arrays.toString(offset), hull != null
				&& new java.awt.Rectangle(0, 0, FakeGame.VIEWPORT_WIDTH, FakeGame.VIEWPORT_HEIGHT).intersects(hull.getBounds()));
		}
	}

	/**
	 * Panel text is read from components that may have no getters. An empty reading such as "LineComponent()"
	 * would hide every text change, as it once did, so every drawn panel line must carry its text.
	 */
	@Test
	public void panelTextIsReadForEveryLine() throws Exception
	{
		Scenario scenario = Scenarios.safeguards().stream().filter(s -> s.name.equals("leviathan safeguard ALWAYS HARDCORE")).findFirst().orElseThrow();
		for (PluginVersion version : versions())
		{
			boolean sawText = false;
			for (Trace.Record record : Runner.run(version, scenario).records)
			{
				for (Map.Entry<String, String> value : record.values.entrySet())
				{
					if (!value.getKey().startsWith("render.") || !value.getKey().endsWith(".text") || value.getValue().isEmpty()) continue;
					assertFalse(version + " read a panel line without its text at " + record.label + ": " + value.getValue(),
						value.getValue().matches(".*\\w+Component\\(\\).*"));
					sawText = true;
				}
			}
			assertTrue(version + " drew no panel text in " + scenario.name, sawText);
		}
	}

	/**
	 * The harness shares the test class path with the working tree, so the compiler no longer stops it linking
	 * against a plugin class. One that did would be the working tree's copy, loaded once for both versions, and the
	 * comparison would quietly run part of the candidate in place of the baseline. Reads each compiled class's
	 * references, which name classes with slashes; the plugin's class names in strings use dots and don't count.
	 */
	@Test
	public void theHarnessReachesThePluginOnlyByName() throws Exception
	{
		Path dir = Path.of(HarnessSelfTest.class.getResource("HarnessSelfTest.class").toURI()).getParent();
		java.util.regex.Pattern reference = java.util.regex.Pattern.compile("com/escapecrystalnotify/([A-Za-z0-9_$/]+)");
		Set<String> linked = new java.util.TreeSet<>();
		List<Path> classes;
		try (java.util.stream.Stream<Path> files = Files.list(dir))
		{
			classes = files.filter(f -> f.toString().endsWith(".class")).collect(java.util.stream.Collectors.toList());
		}
		assertFalse("No compiled harness classes in " + dir, classes.isEmpty());
		for (Path file : classes)
		{
			java.util.regex.Matcher m = reference.matcher(new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.ISO_8859_1));
			while (m.find())
			{
				String name = m.group(1);
				if (!name.startsWith("differential/") && !name.startsWith("testing/")) linked.add(file.getFileName() + " -> " + name);
			}
		}
		assertTrue("The harness links against plugin classes; reach them through PluginVersion.load instead: " + linked,
			linked.isEmpty());
	}

	/**
	 * The working tree is on the test class path, so a version's loader must not fall back to it for the plugin's
	 * classes: a class the baseline doesn't have would otherwise come from the working tree, and a probe written
	 * as loadAny("NewName", "OldName") would read the working tree's class in the baseline.
	 */
	@Test
	public void aVersionSeesOnlyItsOwnPluginClasses() throws Exception
	{
		try (PluginVersion.BaselineLoader empty = new PluginVersion.BaselineLoader(new java.net.URL[0]))
		{
			try
			{
				Class.forName(PluginVersion.PLUGIN, false, empty);
				throw new AssertionError("A build without the plugin loaded it from the test class path");
			}
			catch (ClassNotFoundException expected)
			{
				// As it should: the class isn't in this build.
			}
			assertEquals("RuneLite and the harness are shared", net.runelite.api.Client.class,
				Class.forName(net.runelite.api.Client.class.getName(), false, empty));
			assertEquals(Scenario.class, Class.forName(Scenario.class.getName(), false, empty));
		}
		// Its resources, such as the crystal images, come from its own build before the working tree's.
		Path build = Files.createTempDirectory("version");
		try
		{
			Path image = Files.write(build.resolve("escape-crystal-active.png"), new byte[]{1});
			try (PluginVersion.BaselineLoader own = new PluginVersion.BaselineLoader(new java.net.URL[]{build.toUri().toURL()}))
			{
				assertEquals(image.toUri().toURL(), own.getResource("escape-crystal-active.png"));
			}
		}
		finally
		{
			Files.deleteIfExists(build.resolve("escape-crystal-active.png"));
			Files.deleteIfExists(build);
		}
	}

	private static List<PluginVersion> versions()
	{
		List<PluginVersion> versions = new ArrayList<>();
		if (Suite.live()) versions.add(Suite.BASELINE);
		versions.add(Suite.CANDIDATE);
		Assume.assumeFalse(versions.isEmpty());
		return versions;
	}

	private static List<String> describe(List<Differ.Difference> differences)
	{
		List<String> lines = new ArrayList<>();
		for (Differ.Difference d : differences) lines.add(d.describe());
		return lines;
	}

	private static void setIfPresent(Object owner, String name, Object value)
	{
		for (Class<?> c = owner.getClass(); c != null && c != Object.class; c = c.getSuperclass())
		{
			try
			{
				Field field = c.getDeclaredField(name);
				field.setAccessible(true);
				field.set(owner, value);
				return;
			}
			catch (NoSuchFieldException ignored)
			{
				// Look in the superclass.
			}
			catch (IllegalAccessException e)
			{
				throw new IllegalStateException(e);
			}
		}
	}
}
