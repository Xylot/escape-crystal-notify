package com.escapecrystalnotify.scenario.simulation;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

final class RecordedValue
{
	private RecordedValue()
	{
	}

	static String describe(Object value)
	{
		if (value == null) return "null";
		if (value instanceof Enum) return ((Enum<?>) value).name();
		if (value instanceof WorldPoint)
		{
			WorldPoint point = (WorldPoint) value;
			return point.getX() + "," + point.getY() + "," + point.getPlane();
		}
		if (value instanceof LocalPoint)
		{
			LocalPoint point = (LocalPoint) value;
			return "local " + point.getX() + "," + point.getY();
		}
		if (value instanceof Color) return String.format("#%08X", ((Color) value).getRGB());
		if (value instanceof java.lang.reflect.Proxy || java.lang.reflect.Proxy.isProxyClass(value.getClass())) return value.toString();
		if (value instanceof Number || value instanceof Boolean || value instanceof CharSequence) return value.toString();
		if (value.getClass().isArray()) return describeArray(value);
		String text = value.toString();
		// Hide identity hash codes, which differ from run to run.
		return text.matches(".*@[0-9a-f]{4,}$") ? value.getClass().getSimpleName() : text;
	}

	private static String describeArray(Object array)
	{
		int length = java.lang.reflect.Array.getLength(array);
		List<String> items = new ArrayList<>();
		for (int i = 0; i < length; i++) items.add(describe(java.lang.reflect.Array.get(array, i)));
		return "[" + String.join(", ", items) + "]";
	}
}
