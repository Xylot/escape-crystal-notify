package com.escapecrystalnotify.location.areas;

import java.util.Map;
import lombok.Value;

/** What the area table says about one place: every area's result together, and each area's own. */
@Value
public class PlaceMatch
{
	public static final PlaceMatch NONE = new PlaceMatch(AreaResult.NONE, AreaResult.NONE, false, false, Map.of());

	AreaResult result;
	/**
	 * Every area's result together with every area type switched on: where entrances warn, which the area type
	 * settings do not change.
	 */
	AreaResult entranceResult;
	/** True where an area marked teleportDisabled() and still considered applies. */
	boolean teleportDisabled;
	/** True in the entrance regions of an area marked alwaysTrackEntrance(). */
	boolean alwaysTrackedEntrance;
	/** Each area covering the place's region, in table order, with its own result. */
	Map<AreaDefinition, AreaResult> areas;
}
