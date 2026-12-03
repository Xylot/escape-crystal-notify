package com.escapecrystalnotify.location.monitors;

import lombok.Builder;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;

/**
 * Snapshot of where the player is and which region rules apply there, published once per game tick by
 * {@link LocationMonitor}. Rules that depend on settings or quests read when asked stay on the monitor.
 */
@Value
@Builder(toBuilder = true)
public class LocationState
{
	/** Before the player's location is first known. */
	public static final LocationState INITIAL = LocationState.builder().build();

	/** The player's tile, with instances mapped back to the real map. Null before it is first known. */
	WorldPoint worldPoint;
	int regionId;
	int planeId;
	int chunkId;
	/** Height of the ground under the player, in local units. */
	int z;
	/** True when the region's chunk and floor requirements, if any, are met. */
	boolean chunkAndFloorRulesMet;
	boolean inWarningRegion;
	boolean inSafeRegion;
	/** True in the entrance regions of an area marked alwaysTrackEntrance(). */
	boolean inAlwaysTrackedEntranceRegion;
	boolean inTeleportDisabledRegion;
}
