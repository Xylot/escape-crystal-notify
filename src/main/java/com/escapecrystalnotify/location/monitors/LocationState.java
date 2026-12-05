package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.location.areas.Place;
import com.escapecrystalnotify.location.areas.PlaceMatch;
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
	/** The floor of the real-map tile, as the region, chunk and entrance rules use it. */
	int planeId;
	/**
	 * The floor the player stands on in the scene. It equals planeId outside instances; inside one it is the floor
	 * the game built the instance on, which can differ from the floor of the map it was copied from.
	 */
	int instancePlaneId;
	/** True inside an instance. */
	boolean instanced;
	int chunkId;
	/** Height of the ground under the player, in local units. */
	int z;
	/** What the area table says about the place, before the player's own region settings. */
	@Builder.Default
	PlaceMatch match = PlaceMatch.NONE;
	/** True where being here warns. */
	boolean inWarningRegion;
	/** True where the place is safe: the player excluded its region, or an area makes it safe and none dangerous. */
	boolean inSafeRegion;
	/**
	 * True where the table warns about entrances, whatever the area type settings: where an area of any type makes
	 * being here dangerous, or only its entrance warns. False in a region the player excluded.
	 */
	boolean inEntranceRegion;
	boolean inTeleportDisabledRegion;

	/** The place the area rules are checked at. */
	public Place getPlace()
	{
		return new Place(regionId, chunkId, planeId, instancePlaneId, instanced);
	}
}
