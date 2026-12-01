package com.escapecrystalnotify.util;

import net.runelite.api.coords.WorldPoint;

/** The 8 by 8 tile chunks the region table's chunk rules are written in. */
public final class Chunks
{
	private Chunks() {}

	/** The ID of the chunk a point is in: its chunk X in the high bits and its chunk Y in the low 11. */
	public static int id(WorldPoint point)
	{
		return ((point.getX() >> 3) << 11) | (point.getY() >> 3);
	}
}
