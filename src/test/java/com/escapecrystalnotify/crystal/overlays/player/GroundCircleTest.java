package com.escapecrystalnotify.crystal.overlays.player;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.escapecrystalnotify.EscapeCrystalNotifyConfig.PlayerCircleDisplay.*;

public class GroundCircleTest
{
	@Test
	public void triangleMappingPreservesAllImageCornersWhenSkewedAndRotated()
	{
		BufferedImage artwork = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
		Graphics2D paint = artwork.createGraphics();
		Color[] colors = {Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW};
		try
		{
			paint.setColor(colors[0]); paint.fillRect(0, 0, 32, 16);
			paint.setColor(colors[1]); paint.fillRect(32, 0, 32, 16);
			paint.setColor(colors[2]); paint.fillRect(32, 16, 32, 16);
			paint.setColor(colors[3]); paint.fillRect(0, 16, 32, 16);
		}
		finally { paint.dispose(); }
		int[] x = {40, 140, 160, 20}, y = {20, 40, 160, 140};
		for (int rotation = 0; rotation < 4; rotation++)
		{
			Polygon corners = new Polygon();
			for (int i = 0; i < 4; i++) corners.addPoint(x[(i + rotation) % 4], y[(i + rotation) % 4]);
			BufferedImage output = new BufferedImage(180, 180, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = output.createGraphics();
			try
			{
				GroundCircle.drawTriangle(g, artwork, corners, 0);
				GroundCircle.drawTriangle(g, artwork, corners, 2);
				assertNull("Triangle clipping must stay private", g.getClip());
			}
			finally { g.dispose(); }
			for (int corner = 0; corner < 4; corner++)
			{
				int next = (corner + 1) % 4, previous = (corner + 3) % 4;
				// A point 1/8 along both edges lies safely inside this image quadrant.
				int sampleX = (6 * corners.xpoints[corner] + corners.xpoints[next] + corners.xpoints[previous]) / 8;
				int sampleY = (6 * corners.ypoints[corner] + corners.ypoints[next] + corners.ypoints[previous]) / 8;
				assertEquals("Image corner " + corner + " at rotation " + rotation,
					colors[corner].getRGB(), output.getRGB(sampleX, sampleY));
			}
		}
	}

	@Test
	public void artworkIsReusedUntilAnInputChanges()
	{
		GroundCircle renderer = new GroundCircle();
		BufferedImage ring = renderer.texture(Color.CYAN, 4, 0, CIRCLE_ONLY);
		assertSame(ring, renderer.texture(Color.CYAN, 4, 0, CIRCLE_ONLY));
		BufferedImage glow = renderer.texture(Color.CYAN, 4, 8, CIRCLE_ONLY);
		assertNotSame(ring, glow);
		assertTrue(paintedPixels(glow) > paintedPixels(ring));
		assertSame(glow, renderer.texture(Color.CYAN, 4, 8, CIRCLE_ONLY));
		BufferedImage recolored = renderer.texture(Color.MAGENTA, 4, 8, CIRCLE_ONLY);
		assertNotSame(glow, recolored);
		assertNotSame(recolored, renderer.texture(Color.MAGENTA, 6, 8, CIRCLE_ONLY));
	}

	@Test
	public void aKeptGroundMappingDrawsTheSamePixelsAsAFreshOne()
	{
		Polygon still = new Polygon(new int[]{420, 160, 200, 460}, new int[]{300, 310, 420, 410}, 4);
		Polygon moved = new Polygon(new int[]{421, 161, 201, 461}, new int[]{300, 310, 420, 410}, 4);
		GroundCircle circle = new GroundCircle();
		BufferedImage texture = circle.texture(Color.CYAN, 3, 2, CIRCLE_AND_CRYSTAL);
		// Moving, then still long enough to be kept, then a texture change, then moving again.
		Polygon[] frames = {still, moved, moved, moved, moved, still, still, still, moved};
		for (int frame = 0; frame < frames.length; frame++)
		{
			Polygon corners = frames[frame];
			BufferedImage image = frame == 7 ? circle.texture(Color.MAGENTA, 3, 2, CIRCLE_AND_CRYSTAL) : texture;
			Rectangle bounds = corners.getBounds();
			BufferedImage drawn = circle.ground(image, corners, bounds);
			// Erasing the player's faces draws on the frame buffer; the kept mapping must not see it.
			Graphics2D erase = drawn.createGraphics();
			try
			{
				erase.setComposite(AlphaComposite.Clear);
				erase.fillRect(0, 0, bounds.width / 2, bounds.height / 2);
			}
			finally { erase.dispose(); }
			BufferedImage expected = new GroundCircle().ground(image, corners, bounds);
			BufferedImage again = circle.ground(image, corners, bounds);
			for (int y = 0; y < bounds.height; y++)
				for (int x = 0; x < bounds.width; x++)
					assertEquals("Frame " + frame + " at " + x + "," + y, expected.getRGB(x, y), again.getRGB(x, y));
		}
	}

	@Test
	public void optionalImageFillsCenterAndRespectsIndicatorOpacity()
	{
		GroundCircle renderer = new GroundCircle();
		BufferedImage ring = renderer.texture(Color.CYAN, 4, 8, CIRCLE_ONLY);
		assertEquals(0, ring.getRGB(128, 128));
		BufferedImage withIcon = renderer.texture(Color.CYAN, 4, 8, CIRCLE_AND_CRYSTAL);
		assertTrue((withIcon.getRGB(128, 128) >>> 24) > 0);
		BufferedImage faded = renderer.texture(new Color(0, 255, 255, 75), 4, 8, CIRCLE_AND_CRYSTAL);
		assertEquals(75, faded.getRGB(128, 128) >>> 24);
		BufferedImage hidden = renderer.texture(new Color(0, 255, 255, 0), 4, 8, CIRCLE_AND_CRYSTAL);
		assertEquals(0, paintedPixels(hidden));
	}

	@Test
	public void crystalOnlyRemovesRingAndGlowAndModeChangesRefreshTheTexture()
	{
		assertEquals(CIRCLE_AND_CRYSTAL, new EscapeCrystalNotifyConfig() {}.playerCircleDisplay());
		GroundCircle renderer = new GroundCircle();
		BufferedImage both = renderer.texture(Color.CYAN, 4, 8, CIRCLE_AND_CRYSTAL);
		BufferedImage crystal = renderer.texture(Color.CYAN, 4, 8, CRYSTAL_ONLY);
		assertNotSame(both, crystal);
		assertSame(crystal, renderer.texture(Color.CYAN, 4, 8, CRYSTAL_ONLY));
		assertTrue(paintedPixels(crystal) > 0);
		assertTrue(paintedPixels(both) > paintedPixels(crystal));
		for (int y = 0; y < crystal.getHeight(); y++)
			for (int x = 0; x < crystal.getWidth(); x++)
				if (Math.hypot(x - 128, y - 128) > 82)
					assertEquals("No ring or glow may remain around the crystal", 0, crystal.getRGB(x, y));
		BufferedImage circle = renderer.texture(Color.CYAN, 4, 8, CIRCLE_ONLY);
		assertEquals(0, circle.getRGB(128, 128));
		assertNotEquals(0, circle.getRGB(213, 128));
	}

	@Test
	public void crystalArtworkIsTintedByStatusColorAndClampsExtremeGlow()
	{
		GroundCircle renderer = new GroundCircle();
		BufferedImage green = renderer.texture(new Color(0, 255, 0, 255), 4, 8, CRYSTAL_ONLY);
		BufferedImage red = renderer.texture(new Color(255, 0, 0, 255), 4, 8, CRYSTAL_ONLY);
		int greenCenter = green.getRGB(128, 128);
		int redCenter = red.getRGB(128, 128);
		assertNotEquals(greenCenter, redCenter);
		assertTrue(((greenCenter >>> 8) & 0xFF) > ((greenCenter >>> 16) & 0xFF));
		assertTrue(((redCenter >>> 16) & 0xFF) > ((redCenter >>> 8) & 0xFF));
		// Extreme config values must not throw from RadialGradientPaint.
		assertNotNull(renderer.texture(Color.RED, 100, 100, CIRCLE_AND_CRYSTAL));
	}

	private static int paintedPixels(BufferedImage image)
	{
		int count = 0;
		for (int y = 0; y < image.getHeight(); y++)
			for (int x = 0; x < image.getWidth(); x++)
				if ((image.getRGB(x, y) >>> 24) != 0) count++;
		return count;
	}
}
