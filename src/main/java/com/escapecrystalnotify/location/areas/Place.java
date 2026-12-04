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
	/** The floor of the scene: inside an instance, the floor the game built it on, which can differ from {@link #plane}. */
	int instancePlane;
	boolean instanced;
}
