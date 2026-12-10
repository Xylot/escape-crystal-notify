package com.escapecrystalnotify.crystal.overlays.player;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.PlayerCircleDisplay;
import com.escapecrystalnotify.util.ImageCache;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.coords.LocalPoint;

final class GroundCircle
{
	private static final int SIZE = 256;
	private static final int HALF_GROUND_SIZE = 96;
	// Texture corners at orientation zero, with the top of the crystal pointing south.
	private static final float[] GROUND_X = {HALF_GROUND_SIZE, -HALF_GROUND_SIZE, -HALF_GROUND_SIZE, HALF_GROUND_SIZE};
	private static final float[] GROUND_Y = {-HALF_GROUND_SIZE, -HALF_GROUND_SIZE, HALF_GROUND_SIZE, HALF_GROUND_SIZE};
	private static final float[] GROUND_HEIGHT = new float[4];
	private static final BufferedImage CRYSTAL = ImageCache.ACTIVE_CRYSTAL;
	private BufferedImage texture;
	private Color textureColor;
	private int textureWidth, textureGlow;
	private PlayerCircleDisplay textureDisplay;
	/** The frame being drawn: the warped texture with the player's faces erased. */
	private BufferedImage buffer;
	/** The texture mapped onto the ground, kept while the quad it was mapped onto stays the same. */
	private BufferedImage warped;
	/**
	 * Quads, each its four corners' x then y, then its visible bounds: the one the kept mapping was made for, the
	 * one of the frame before (a quad is only kept once it has stayed for two frames), and this frame's. Their
	 * textures are compared by identity, as texture() returns the same image until one of its inputs changes.
	 */
	private final int[] warpedQuad = new int[12], previousQuad = new int[12], currentQuad = new int[12];
	private BufferedImage warpedTexture, previousTexture;
	private final Polygon corners = new Polygon(new int[4], new int[4], 4);
	private final PlayerMask playerMask = new PlayerMask();

	void draw(Graphics2D graphics, Client client, LocalPoint location, int plane,
		Color color, int width, int glow, PlayerCircleDisplay display, Player player)
	{
		int height = Perspective.getTileHeight(client, location, plane);
		Perspective.modelToCanvas(client, player.getWorldView(), 4, location.getX(), location.getY(), height,
			player.getCurrentOrientation(), GROUND_X, GROUND_Y, GROUND_HEIGHT, corners.xpoints, corners.ypoints);
		for (int x : corners.xpoints)
			if (x == Integer.MIN_VALUE) return;
		corners.invalidate();
		BufferedImage image = texture(color, width, glow, display);
		Rectangle bounds = corners.getBounds();
		bounds = bounds.intersection(new Rectangle(client.getViewportXOffset(), client.getViewportYOffset(),
			client.getViewportWidth(), client.getViewportHeight()));
		if (bounds.isEmpty()) return;
		BufferedImage frame = ground(image, corners, bounds);
		Graphics2D g = frame.createGraphics();
		try
		{
			g.translate(-bounds.x, -bounds.y);
			playerMask.erase(g, client, player, location, height, bounds);
		}
		finally { g.dispose(); }
		graphics.drawImage(frame, bounds.x, bounds.y, bounds.x + bounds.width, bounds.y + bounds.height,
			0, 0, bounds.width, bounds.height, null);
	}

	/**
	 * The frame buffer holding the texture mapped onto the ground quad, its origin at the corner of these bounds,
	 * ready for the player's faces to be erased. Mapping the texture is most of the drawing, so once the quad has
	 * stayed the same for two frames, such as while the player and camera are still, it is kept and copied in.
	 * While the quad moves, it is mapped straight into the frame buffer, as keeping it would only add a copy.
	 */
	BufferedImage ground(BufferedImage image, Polygon corners, Rectangle bounds)
	{
		System.arraycopy(corners.xpoints, 0, currentQuad, 0, 4);
		System.arraycopy(corners.ypoints, 0, currentQuad, 4, 4);
		currentQuad[8] = bounds.x;
		currentQuad[9] = bounds.y;
		currentQuad[10] = bounds.width;
		currentQuad[11] = bounds.height;
		boolean kept = image == warpedTexture && Arrays.equals(currentQuad, warpedQuad);
		if (!kept && image == previousTexture && Arrays.equals(currentQuad, previousQuad))
		{
			warped = fit(warped, bounds);
			warp(warped, image, corners, bounds);
			System.arraycopy(currentQuad, 0, warpedQuad, 0, warpedQuad.length);
			warpedTexture = image;
			kept = true;
		}
		System.arraycopy(currentQuad, 0, previousQuad, 0, previousQuad.length);
		previousTexture = image;
		buffer = fit(buffer, bounds);
		if (!kept)
		{
			warp(buffer, image, corners, bounds);
			return buffer;
		}
		Graphics2D g = buffer.createGraphics();
		try
		{
			g.setComposite(AlphaComposite.Src);
			g.drawImage(warped, 0, 0, bounds.width, bounds.height, 0, 0, bounds.width, bounds.height, null);
		}
		finally { g.dispose(); }
		return buffer;
	}

	/** Maps the texture onto the ground quad in the target, whose origin is the corner of these bounds. */
	private static void warp(BufferedImage target, BufferedImage image, Polygon corners, Rectangle bounds)
	{
		Graphics2D g = target.createGraphics();
		try
		{
			g.setComposite(AlphaComposite.Clear);
			g.fillRect(0, 0, bounds.width, bounds.height);
			g.setComposite(AlphaComposite.SrcOver);
			g.translate(-bounds.x, -bounds.y);
			// Two clipped triangles map all four image corners onto the ground quadrilateral.
			drawTriangle(g, image, corners, 0);
			drawTriangle(g, image, corners, 2);
		}
		finally { g.dispose(); }
	}

	/** An image at least as large as the bounds, reusing this one when it already is. Sizes grow in steps of 64. */
	private static BufferedImage fit(BufferedImage image, Rectangle bounds)
	{
		if (image != null && image.getWidth() >= bounds.width && image.getHeight() >= bounds.height) return image;
		return new BufferedImage(Math.max(image == null ? 0 : image.getWidth(), (bounds.width + 63) / 64 * 64),
			Math.max(image == null ? 0 : image.getHeight(), (bounds.height + 63) / 64 * 64), BufferedImage.TYPE_INT_ARGB);
	}

	BufferedImage texture(Color color, int width, int glow, PlayerCircleDisplay display)
	{
		if (texture != null && color.equals(textureColor) && width == textureWidth
			&& glow == textureGlow && display == textureDisplay) return texture;
		texture = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = texture.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			if (display != PlayerCircleDisplay.CRYSTAL_ONLY)
			{
				int radius = SIZE / 3;
				int left = SIZE / 2 - radius;
				if (glow > 0)
				{
					int spread = Math.max(1, Math.min(radius - 1, width + glow * 3));
					int outerRadius = radius + spread;
					Color clear = new Color(color.getRed(), color.getGreen(), color.getBlue(), 0);
					Color halo = new Color(color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha() * 2 / 3);
					g.setPaint(new RadialGradientPaint(SIZE / 2f, SIZE / 2f, outerRadius,
						new float[]{0, (radius - spread) / (float) outerRadius, radius / (float) outerRadius, 1},
						new Color[]{clear, clear, halo, clear}));
					g.fillOval(SIZE / 2 - outerRadius, SIZE / 2 - outerRadius, outerRadius * 2, outerRadius * 2);
				}
				g.setColor(color);
				g.setStroke(new BasicStroke(width * 2));
				g.drawOval(left, left, radius * 2, radius * 2);
			}
			if (display != PlayerCircleDisplay.CIRCLE_ONLY)
			{
				int iconHeight = Math.round(SIZE * 0.6f);
				int iconWidth = CRYSTAL.getWidth() * iconHeight / CRYSTAL.getHeight();
				g.setComposite(AlphaComposite.SrcOver.derive(color.getAlpha() / 255f));
				g.drawImage(tintCrystal(color), (SIZE - iconWidth) / 2, (SIZE - iconHeight) / 2, iconWidth, iconHeight, null);
			}
		}
		finally { g.dispose(); }
		textureColor = color;
		textureWidth = width;
		textureGlow = glow;
		textureDisplay = display;
		return texture;
	}

	private static BufferedImage tintCrystal(Color color)
	{
		int width = CRYSTAL.getWidth(), height = CRYSTAL.getHeight();
		BufferedImage tinted = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		int targetR = color.getRed(), targetG = color.getGreen(), targetB = color.getBlue();
		for (int y = 0; y < height; y++)
		{
			for (int x = 0; x < width; x++)
			{
				int argb = CRYSTAL.getRGB(x, y);
				int a = argb >>> 24;
				if (a == 0) continue;
				int r = (argb >>> 16) & 0xFF, g = (argb >>> 8) & 0xFF, b = argb & 0xFF;
				int value = Math.max(r, Math.max(g, b));
				int outR = targetR * value / 255;
				int outG = targetG * value / 255;
				int outB = targetB * value / 255;
				tinted.setRGB(x, y, (a << 24) | (outR << 16) | (outG << 8) | outB);
			}
		}
		return tinted;
	}

	static void drawTriangle(Graphics2D graphics, BufferedImage image, Polygon corners, int origin)
	{
		int next = (origin + 1) % 4, previous = (origin + 3) % 4;
		int[] x = corners.xpoints, y = corners.ypoints;
		AffineTransform transform = new AffineTransform(
			(x[next] - x[origin]) / (double) image.getWidth(), (y[next] - y[origin]) / (double) image.getWidth(),
			(x[previous] - x[origin]) / (double) image.getHeight(), (y[previous] - y[origin]) / (double) image.getHeight(),
			x[origin], y[origin]);
		// The opposite triangle starts at the image's bottom-right corner.
		if (origin == 2) transform.quadrantRotate(2, image.getWidth() / 2.0, image.getHeight() / 2.0);
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.clip(new Polygon(new int[]{x[origin], x[next], x[previous]}, new int[]{y[origin], y[next], y[previous]}, 3));
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.drawImage(image, transform, null);
		}
		finally { g.dispose(); }
	}
}
