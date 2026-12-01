package com.escapecrystalnotify.location.regions;

import net.runelite.api.coords.WorldPoint;

/**
 * The side of an entrance that counts as already inside. An inclusive direction counts the entrance's own tile
 * as inside too, for entrances the player steps onto, such as the God Wars Dungeon doors.
 */
public enum EntranceDirection
{
	NORTHWARD(false, 1, false),
	NORTHWARD_INCLUSIVE(false, 1, true),
	SOUTHWARD(false, -1, false),
	SOUTHWARD_INCLUSIVE(false, -1, true),
	EASTWARD(true, 1, false),
	EASTWARD_INCLUSIVE(true, 1, true),
	WESTWARD(true, -1, false),
	WESTWARD_INCLUSIVE(true, -1, true);

	private final boolean alongX;
	/** 1 when inside is the larger coordinate, -1 when it is the smaller. */
	private final int sign;
	private final boolean inclusive;

	EntranceDirection(boolean alongX, int sign, boolean inclusive)
	{
		this.alongX = alongX;
		this.sign = sign;
		this.inclusive = inclusive;
	}

	/** True when the player is on the inside of an entrance on this tile. */
	public boolean isPast(WorldPoint entrance, WorldPoint player)
	{
		int distance = sign * (alongX ? player.getX() - entrance.getX() : player.getY() - entrance.getY());
		return inclusive ? distance >= 0 : distance > 0;
	}
}
