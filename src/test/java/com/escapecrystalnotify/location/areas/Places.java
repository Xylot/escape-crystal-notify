package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.testing.Tiles;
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
		return Tiles.regionCentre(regionId);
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

	/** A region no supported area covers, where {@link #supportedWithMadeUpArea} puts its made-up area. */
	public static final int MADE_UP_AREA_REGION = 10284;

	/**
	 * The supported table with one made-up {@link AreaType#AREA} area added, covering {@link #MADE_UP_AREA_REGION},
	 * for tests of the area type setting before {@code SupportedAreas} has an area of that type.
	 */
	public static AreaTable supportedWithMadeUpArea()
	{
		java.util.List<AreaDefinition> definitions = new java.util.ArrayList<>(AreaTable.supported().getDefinitions());
		definitions.add(AreaBuilder.area("Made-up area").regions(MADE_UP_AREA_REGION).build("AREA_MADE_UP", null, null));
		return new AreaTable(definitions);
	}

	/** What the table says in the middle of a region, with no safe rule holding. */
	public static AreaResult result(int regionId, AreaSelection selection)
	{
		return AreaTable.supported().getAreas().match(place(regionId), id -> 0, selection, rule -> false).getResult();
	}
}
