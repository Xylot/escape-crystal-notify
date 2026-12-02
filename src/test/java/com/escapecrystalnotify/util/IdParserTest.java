package com.escapecrystalnotify.util;

import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

/** The ID lists typed into the debug entrance and region settings. */
public class IdParserTest
{
	@Test
	public void acceptsWhitespaceAndEmptySeparators()
	{
		assertEquals(Set.of(123, 456, 789), IdParser.parseIds(" ,123, 456,,\t789\r\n, "));
		assertEquals(Set.of(123, 456), IdParser.parseIds("123\u00a0456"));
		assertTrue(IdParser.parseIds(" ,\t\n,, ").isEmpty());
	}

	@Test
	public void parsesListsAndToleratesInvalidInput()
	{
		assertEquals(Set.of(123, 456, 789), IdParser.parseIds("123, 456\n789,123, bad,-1,999999999999"));
		assertTrue(IdParser.parseIds("").isEmpty());
		assertTrue(IdParser.parseIds(null).isEmpty());
	}
}
