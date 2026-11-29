package com.escapecrystalnotify.entrance.overlays;

import com.escapecrystalnotify.entrance.EntranceTarget;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.function.Supplier;
import net.runelite.api.Point;
import net.runelite.client.ui.overlay.OverlayUtil;

/**
 * Draws an entrance warning: the entrance filled and outlined, an icon at its label point and text
 * lines centred below. Uses the font already set on the graphics, like the rest of the scene overlays.
 */
public final class EntranceHighlight
{
	private static final int LABEL_HEIGHT = 125;
	private static final int TEXT_OFFSET = 30;
	private static final int LINE_HEIGHT = 15;

	private EntranceHighlight() {}

	/**
	 * Draws nothing when the entrance has no outline on screen, and only the outline when it has no label
	 * point. The icon is only fetched once there is somewhere to draw it, and may be null while it loads.
	 */
	public static void draw(Graphics2D graphics, EntranceTarget target, Color fill, Supplier<BufferedImage> icon,
		Color textColor, String... lines)
	{
		Shape outline = target.getConvexHull();
		if (outline == null) return;

		graphics.setColor(fill);
		graphics.fill(outline);
		graphics.setColor(fill.darker());
		graphics.draw(outline);

		Point label = target.getCanvasTextLocation(graphics, "", LABEL_HEIGHT);
		if (label == null) return;

		BufferedImage image = icon.get();
		if (image != null)
		{
			OverlayUtil.renderImageLocation(graphics,
				new Point(label.getX() - image.getWidth() / 2, label.getY() - image.getHeight() / 2), image);
		}

		FontMetrics metrics = graphics.getFontMetrics();
		for (int i = 0; i < lines.length; i++)
		{
			Point location = new Point(label.getX() - metrics.stringWidth(lines[i]) / 2,
				label.getY() + TEXT_OFFSET + i * LINE_HEIGHT);
			OverlayUtil.renderTextLocation(graphics, location, lines[i], textColor);
		}
	}
}
