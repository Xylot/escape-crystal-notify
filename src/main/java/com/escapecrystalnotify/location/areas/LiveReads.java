package com.escapecrystalnotify.location.areas;

/**
 * What {@link PlaceConditions} read from the game: varbit values and carried items. A plain lambda reads only
 * varbits and carries nothing.
 */
@FunctionalInterface
public interface LiveReads
{
	int varbit(int varbitId);

	/** True while the player has this item in their inventory or worn equipment. */
	default boolean carries(int itemId)
	{
		return false;
	}
}
