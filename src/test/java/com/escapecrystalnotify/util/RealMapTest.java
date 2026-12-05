package com.escapecrystalnotify.util;

import com.escapecrystalnotify.location.entrances.EntranceTarget;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Scene;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static org.junit.Assert.*;

public class RealMapTest
{
	/** Scene tile (16, 24) is in chunk (2, 3) of the instance. */
	private static final LocalPoint LOCAL = new LocalPoint(16 * 128, 24 * 128);
	/** The player stands on the ground floor of the instance. */
	private static final int PLAYER_PLANE = 0;

	@Test
	public void outsideInstancesKeepsTheObjectsOwnLocationAndFloor()
	{
		WorldPoint upstairs = new WorldPoint(3200, 3200, 2);
		assertSame(upstairs, RealMap.location(view(false), upstairs, LOCAL));
		assertSame("No world view, such as before the scene loads", upstairs, RealMap.location(null, upstairs, LOCAL));
		assertNull(RealMap.location(view(true), null, LOCAL));
	}

	@Test
	public void insideInstancesUsesTheObjectsFloorNotThePlayers()
	{
		// Each floor of this instance is copied from a different part of the real map.
		assertEquals(new WorldPoint(400 * 8, 800 * 8, 0), RealMap.location(view(true), new WorldPoint(9000, 9000, 0), LOCAL));
		assertEquals(new WorldPoint(410 * 8, 810 * 8, 1), RealMap.location(view(true), new WorldPoint(9000, 9000, 1), LOCAL));
	}

	@Test
	public void entranceTargetsOnAnotherFloorAreLocatedOnTheirOwnFloor()
	{
		WorldView instance = view(true);
		GameObject upstairs = answering(GameObject.class, (name, args) -> {
			switch (name)
			{
				case "getWorldView": return instance;
				case "getWorldLocation": return new WorldPoint(9000, 9000, 1);
				case "getLocalLocation": return LOCAL;
				default: return null;
			}
		});
		assertEquals(new WorldPoint(410 * 8, 810 * 8, 1), new EntranceTarget(upstairs).getWorldLocation());

		NPC outside = answering(NPC.class, (name, args) -> {
			switch (name)
			{
				case "getWorldView": return view(false);
				case "getWorldLocation": return new WorldPoint(3200, 3200, 1);
				case "getLocalLocation": return LOCAL;
				default: return null;
			}
		});
		assertEquals(new WorldPoint(3200, 3200, 1), new EntranceTarget(outside).getWorldLocation());
	}

	private static WorldView view(boolean instance)
	{
		int[][][] templates = new int[4][13][13];
		templates[0][2][3] = template(0, 400, 800);
		templates[1][2][3] = template(1, 410, 810);
		Scene scene = answering(Scene.class, (name, args) -> {
			switch (name)
			{
				case "isInstance": return instance;
				case "getInstanceTemplateChunks": return templates;
				default: return null;
			}
		});
		return answering(WorldView.class, (name, args) -> {
			switch (name)
			{
				case "isInstance": return instance;
				case "getScene": return scene;
				case "getPlane": return PLAYER_PLANE;
				default: return null;
			}
		});
	}

	/** A template chunk value, as the game stores it, for an unrotated copy of this real-map chunk. */
	private static int template(int plane, int chunkX, int chunkY)
	{
		return plane << 24 | chunkX << 14 | chunkY << 3;
	}
}
