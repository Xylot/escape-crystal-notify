package com.escapecrystalnotify.util;

import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

/**
 * Converts locations inside instances back to the real map, which the region table uses. An instance is a
 * temporary copy of part of the map, and things inside it report the copy's coordinates.
 */
public final class RealMap
{
	private RealMap() {}

	/**
	 * Where an object or NPC is on the real map. Outside an instance this is its own world location, floor
	 * included. Inside one, the copy is translated using the object's own floor, not the player's, because
	 * each floor of an instance can be copied from a different place.
	 *
	 * @param view the world view the object belongs to
	 * @param worldPoint the object's own world location
	 * @param localPoint the object's local location in that world view
	 */
	public static WorldPoint location(WorldView view, WorldPoint worldPoint, LocalPoint localPoint)
	{
		if (worldPoint == null || localPoint == null || view == null || !view.isInstance()) return worldPoint;
		return WorldPoint.fromLocalInstance(view.getScene(), localPoint, worldPoint.getPlane());
	}
}
