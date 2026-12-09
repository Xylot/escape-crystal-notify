package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.location.SupportedAreas;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * The committed builder contract matches the builders, and the generated area contract covers the whole table; see
 * {@link AreaContractGenerator}.
 */
public class AreaContractTest
{
	@Test
	public void dslFileIsUpToDate() throws IOException
	{
		assertUpToDate(AreaContractGenerator.DSL, AreaContractGenerator.dsl());
	}

	@Test
	public void areasListEveryEntryInTableOrder()
	{
		String areas = AreaContractGenerator.areas();
		int at = -1;
		for (SupportedAreas entry : SupportedAreas.values())
		{
			int next = areas.indexOf("\"id\": \"" + entry.name() + "\"");
			assertTrue(entry.name() + " is missing or out of order", next > at);
			at = next;
		}
	}

	@Test
	public void dslListsTheTableFactoriesButNotDebugOnes()
	{
		String dsl = AreaContractGenerator.dsl();
		for (String factory : new String[]{"\"boss\"", "\"raid\"", "\"dungeon\"", "\"minigame\"", "\"area\"", "\"object\"", "\"npc\"", "\"objectOrNpc\"", "\"safeguard\""})
		{
			assertTrue(factory + " is missing", dsl.contains("\"name\": " + factory));
		}
		assertFalse(dsl.contains("\"name\": \"debug\""));
		assertFalse("build() is not part of an entry", dsl.contains("\"name\": \"build\""));
	}

	private static void assertUpToDate(Path path, String expected) throws IOException
	{
		assertTrue(path + " is missing. Run ./gradlew generateAreaContract and commit it.", Files.exists(path));
		assertEquals(path + " is out of date. Run ./gradlew generateAreaContract and commit it.",
			expected, Files.readString(path, StandardCharsets.UTF_8).replace("\r\n", "\n"));
	}
}
