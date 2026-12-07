package com.escapecrystalnotify.scenario.simulation;

import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SimulationTest
{
	/** Instances: a point inside one must come back to the same real tile for every rotation. */
	@Test
	public void instanceCoordinatesRoundTrip()
	{
		for (int rotation = 0; rotation < 4; rotation++)
		{
			FakeGame game = new FakeGame();
			game.movePlayer(new net.runelite.api.coords.WorldPoint(3205, 3210, 1));
			game.setInstance(true, rotation);
			game.setContainer(InventoryID.INV, ItemID.TOB_TELEPORT);
			for (int dx = -10; dx <= 10; dx += 3)
			{
				net.runelite.api.coords.WorldPoint real = new net.runelite.api.coords.WorldPoint(3205 + dx, 3210 - dx, 1);
				net.runelite.api.coords.WorldPoint back = net.runelite.api.coords.WorldPoint.fromLocalInstance(game.client(), game.local(real, FakeGame.TOP_VIEW));
				assertEquals("rotation " + rotation, real, back);
			}
		}
	}

	/** The fake camera must put the player and nearby entities on the canvas, or scene overlays draw nothing. */
	@Test
	public void theCameraShowsThePlayerAndNearbyEntities()
	{
		FakeGame game = new FakeGame();
		net.runelite.api.coords.WorldPoint at = new net.runelite.api.coords.WorldPoint(3205, 3210, 0);
		game.movePlayer(at);
		net.runelite.api.Point player = net.runelite.api.Perspective.localToCanvas(game.client(), game.local(at, FakeGame.TOP_VIEW), 0);
		assertTrue("player off screen: " + player, player != null && player.getX() > 0 && player.getX() < FakeGame.VIEWPORT_WIDTH
			&& player.getY() > 0 && player.getY() < FakeGame.VIEWPORT_HEIGHT);
		for (int[] offset : new int[][]{{0, 0}, {-3, 0}, {3, 0}, {0, -3}, {0, 3}})
		{
			FakeGame.Entity door = game.spawn(FakeGame.Kind.GAME_OBJECT, 1, new net.runelite.api.coords.WorldPoint(
				at.getX() + offset[0], at.getY() + offset[1], 0), FakeGame.TOP_VIEW);
			java.awt.Shape hull = ((net.runelite.api.GameObject) door.proxy).getConvexHull();
			assertTrue("no hull at " + java.util.Arrays.toString(offset), hull != null
				&& new java.awt.Rectangle(0, 0, FakeGame.VIEWPORT_WIDTH, FakeGame.VIEWPORT_HEIGHT).intersects(hull.getBounds()));
		}
	}
}
