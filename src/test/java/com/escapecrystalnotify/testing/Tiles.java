package com.escapecrystalnotify.testing;

import net.runelite.api.coords.WorldPoint;

/**
 * Tiles in regions and chunks, for tests that need to stand somewhere. A region is 64 by 64 tiles, its ID the
 * region X in the high byte and region Y in the low one; a chunk is 8 by 8, its ID the chunk X shifted left by 11
 * and the chunk Y in the low 11 bits (see the plugin's {@code Chunks}).
 */
public final class Tiles
{
	private Tiles()
	{
	}

	/** The tile this far in from a region's south-west corner, on the ground floor. */
	public static WorldPoint inRegion(int regionId, int dx, int dy)
	{
		return new WorldPoint((regionId >> 8) * 64 + dx, (regionId & 255) * 64 + dy, 0);
	}

	/** The middle tile of a region, on the ground floor. */
	public static WorldPoint regionCentre(int regionId)
	{
		return inRegion(regionId, 32, 32);
	}

	/** The tile this far in from a chunk's south-west corner, on the ground floor. */
	public static WorldPoint inChunk(int chunkId, int dx, int dy)
	{
		return new WorldPoint((chunkId >> 11) * 8 + dx, (chunkId & 2047) * 8 + dy, 0);
	}

	/** The region a chunk is in. */
	public static int regionOfChunk(int chunkId)
	{
		return ((chunkId >> 14) << 8) | ((chunkId & 2047) >> 3);
	}
}
