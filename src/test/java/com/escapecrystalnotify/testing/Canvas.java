package com.escapecrystalnotify.testing;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Drawing into a blank image, for tests of overlays and renderers. */
public final class Canvas
{
	public interface Painter
	{
		void paint(Graphics2D graphics) throws Exception;
	}

	private Canvas()
	{
	}

	/** A transparent image this size after the painter has drawn on it. The graphics are disposed of even if it throws. */
	public static BufferedImage paint(int width, int height, Painter painter) throws Exception
	{
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		try
		{
			painter.paint(graphics);
		}
		finally
		{
			graphics.dispose();
		}
		return image;
	}
}
