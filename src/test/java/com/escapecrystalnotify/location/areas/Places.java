package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.util.Chunks;
import net.runelite.api.coords.WorldPoint;

/** Places for tests to ask the area table about. */
public final class Places
{
	private Places() {}

	/** The middle tile of a region, on the ground floor. */
	public static WorldPoint centre(int regionId)
	{
		return new WorldPoint(((regionId >> 8) << 6) + 32, ((regionId & 255) << 6) + 32, 0);
	}

	/** The middle of a region, on the ground floor, outside an instance. */
	public static Place place(int regionId)
	{
		return at(centre(regionId));
	}

	/** This tile, outside an instance. */
	public static Place at(WorldPoint point)
	{
		return new Place(point.getRegionID(), Chunks.id(point), point.getPlane(), point.getPlane(), false);
	}

	/** What the table says in the middle of a region, with no safe rule holding. */
	public static AreaResult result(int regionId, AreaSelection selection)
	{
		return AreaTable.supported().getAreas().match(place(regionId), id -> 0, selection, rule -> false).getResult();
	}
}
