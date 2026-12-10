package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.location.areas.Place;
import com.escapecrystalnotify.location.areas.PlaceMatch;
import lombok.Builder;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;

/**
 * Snapshot of where the player is and which region rules apply there, published once per game tick by
 * {@link LocationMonitor}.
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
	/** The floor of the scene, as {@link Place} describes it. */
	int instancePlaneId;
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
	/** True where entrances warn, as {@link PlaceMatch} works out, unless the player excluded the region. */
	boolean inEntranceRegion;
	boolean inTeleportDisabledRegion;
	Place place;

	/** The place the area rules are checked at. */
	public Place getPlace()
	{
		if (place != null && place.getRegionId() == regionId && place.getChunkId() == chunkId
			&& place.getPlane() == planeId && place.getInstancePlane() == instancePlaneId
			&& place.isInstanced() == instanced)
		{
			return place;
		}
		return new Place(regionId, chunkId, planeId, instancePlaneId, instanced);
	}
}
