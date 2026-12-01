package com.escapecrystalnotify.entrance.overlays;

import com.escapecrystalnotify.location.regions.EntranceDefinition;
import com.escapecrystalnotify.entrance.EntranceTarget;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import net.runelite.api.Point;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.OverlayUtil;

/**
 * Draws entrance warnings for one frame: each entrance filled and outlined with an icon at its label point,
 * and text lines centred below. Copies of an entrance marked {@link EntranceDefinition#sharedText} that are
 * next to each other with the same text share one copy of it, centred between their icons. Uses the font
 * already set on the graphics, like the rest of the scene overlays.
 */
public final class EntranceHighlight
{
	private static final int LABEL_HEIGHT = 125;
	private static final int TEXT_OFFSET = 30;
	private static final int LINE_HEIGHT = 15;
	/** Copies at most this many tiles apart share their text. */
	private static final int SHARED_TEXT_TILES = 2;

	private final List<TextGroup> groups = new ArrayList<>();

	/**
	 * Draws the entrance's fill, outline and icon now and holds its text for {@link #drawText}. Draws nothing
	 * when the entrance has no outline on screen, and only the outline when it has no label point. The icon is
	 * only fetched once there is somewhere to draw it, and may be null while it loads.
	 */
	public void add(Graphics2D graphics, LocatedEntrance entrance, Color fill, Supplier<BufferedImage> icon,
		Color textColor, String... lines)
	{
		EntranceTarget target = entrance.getTarget();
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

		if (lines.length == 0) return;
		EntranceDefinition definition = entrance.getDefinition();
		WorldPoint tile = target.getWorldLocation();
		if (definition.isSharedText())
		{
			for (TextGroup group : groups)
			{
				if (group.accepts(definition, tile, textColor, lines))
				{
					group.add(tile, label);
					return;
				}
			}
		}
		TextGroup group = new TextGroup(definition, textColor, lines);
		group.add(tile, label);
		groups.add(group);
	}

	/** Draws each group's text once, centred below the middle of its entrances' icons. */
	public void drawText(Graphics2D graphics)
	{
		FontMetrics metrics = graphics.getFontMetrics();
		for (TextGroup group : groups)
		{
			int x = 0, y = 0;
			for (Point label : group.labels)
			{
				x += label.getX();
				y += label.getY();
			}
			x /= group.labels.size();
			y /= group.labels.size();
			for (int i = 0; i < group.lines.length; i++)
			{
				Point location = new Point(x - metrics.stringWidth(group.lines[i]) / 2,
					y + TEXT_OFFSET + i * LINE_HEIGHT);
				OverlayUtil.renderTextLocation(graphics, location, group.lines[i], group.color);
			}
		}
		groups.clear();
	}

	private static final class TextGroup
	{
		private final EntranceDefinition definition;
		private final Color color;
		private final String[] lines;
		private final List<WorldPoint> tiles = new ArrayList<>();
		private final List<Point> labels = new ArrayList<>();

		TextGroup(EntranceDefinition definition, Color color, String[] lines)
		{
			this.definition = definition;
			this.color = color;
			this.lines = lines;
		}

		boolean accepts(EntranceDefinition definition, WorldPoint tile, Color color, String[] lines)
		{
			if (this.definition != definition || !this.color.equals(color) || !Arrays.equals(this.lines, lines)) return false;
			for (WorldPoint member : tiles)
			{
				if (member.getPlane() == tile.getPlane()
					&& Math.abs(member.getX() - tile.getX()) <= SHARED_TEXT_TILES
					&& Math.abs(member.getY() - tile.getY()) <= SHARED_TEXT_TILES) return true;
			}
			return false;
		}

		void add(WorldPoint tile, Point label)
		{
			tiles.add(tile);
			labels.add(label);
		}
	}
}
