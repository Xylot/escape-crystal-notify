package com.escapecrystalnotify.util;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

public final class IdParser
{
	private static final Pattern SEPARATOR = Pattern.compile("(?U)[,\\s]+");

	private IdParser() { }

	public static Set<Integer> parseIds(String text)
	{
		Set<Integer> ids = new HashSet<>();
		if (text == null) return ids;
		for (String token : SEPARATOR.split(text))
		{
			if (token.isEmpty()) continue;
			try
			{
				int id = Integer.parseInt(token);
				if (id >= 0) ids.add(id);
			}
			catch (NumberFormatException ignored)
			{
				// Ignore incomplete or invalid entries while editing the settings.
			}
		}
		return ids;
	}
}
