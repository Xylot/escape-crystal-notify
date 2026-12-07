package com.escapecrystalnotify.location.areas;

import lombok.Value;

/** Where the player stands, as the area rules see it. */
@Value
public class Place
{
	int regionId;
	int chunkId;
	/** The floor of the real-map tile. */
	int plane;
	/**
	 * The floor of the scene. Outside an instance it equals {@link #plane}; inside one it is the floor the game built
	 * the instance on, which can differ from the floor of the map it was copied from.
	 */
	int instancePlane;
	boolean instanced;
}
