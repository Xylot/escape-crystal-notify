package com.escapecrystalnotify.location.entrances;

import org.junit.Test;
import static org.junit.Assert.*;

/** Entrance definitions built from the area table compared with those added from the debug settings. */
public class EntranceDefinitionTest
{
	@Test
	public void normalDefinitionsAreNotDebugEntrances()
	{
		EntranceDefinition definition = EntranceDefinition.object(123);
		assertFalse(definition.isDebug());
		assertTrue(EntranceDefinition.debug(123).isDebug());
		assertArrayEquals(new int[]{123}, EntranceDefinition.debug(123).getEntranceIds());
	}
}
