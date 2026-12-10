package com.escapecrystalnotify.location.areas;

/** What {@link PlaceConditions} read from the game: varbit values. */
@FunctionalInterface
public interface LiveReads
{
	int varbit(int varbitId);
}
