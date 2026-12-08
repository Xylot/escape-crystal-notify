package com.escapecrystalnotify.location.areas;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;
import static org.junit.Assert.*;

/** The committed area table contract matches the table and builders; see {@link AreaContractGenerator}. */
public class AreaContractTest
{
	@Test
	public void dslFileIsUpToDate() throws IOException
	{
		assertUpToDate(AreaContractGenerator.DSL, AreaContractGenerator.dsl());
	}

	@Test
	public void areasFileIsUpToDate() throws IOException
	{
		assertUpToDate(AreaContractGenerator.AREAS, AreaContractGenerator.areas());
	}

	@Test
	public void dslListsTheTableFactoriesButNotDebugOnes()
	{
		String dsl = AreaContractGenerator.dsl();
		for (String factory : new String[]{"\"boss\"", "\"raid\"", "\"dungeon\"", "\"minigame\"", "\"object\"", "\"npc\"", "\"objectOrNpc\"", "\"safeguard\""})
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
