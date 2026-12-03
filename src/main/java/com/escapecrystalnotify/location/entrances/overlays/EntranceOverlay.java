package com.escapecrystalnotify.location.entrances.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.entrances.EntranceTarget;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.entrances.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.entrances.warnings.EntranceWarnings;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import com.escapecrystalnotify.util.ImageCache;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.inject.Inject;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Point;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/**
 * Highlights each valid entrance that warns, with the one warning {@link EntranceWarnings#highlightWarningFor}
 * picks: the crystal warnings where entrance warnings apply and the overlay is switched on, otherwise a
 * safeguarded boss's six-hour warning, which has no switch of its own here. Each entrance is filled and outlined
 * with its {@link EntranceWarnings.Kind}'s icon at its label point, and its text is drawn below once every
 * entrance is filled, so no fill covers text. Copies of an entrance marked {@link EntranceDefinition#sharedText}
 * that are next to each other with the same text share one copy of it, centred between their icons. Uses the
 * font already set on the graphics, like the rest of the scene overlays.
 */
public class EntranceOverlay extends Overlay
{
	private static final int LABEL_HEIGHT = 125;
	private static final int TEXT_OFFSET = 30;
	private static final int LINE_HEIGHT = 15;
	/** Copies at most this many tiles apart share their text. */
	private static final int SHARED_TEXT_TILES = 2;

	private final EscapeCrystalNotifyConfig config;
	private final ImageCache images;
	private final EntranceMonitor entrance;
	private final EntranceWarnings warnings;
	private final SafeguardSettings safeguardSettings;

	@Inject
	public EntranceOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, ImageCache images,
		EntranceMonitor entrance, EntranceWarnings warnings, SafeguardSettings safeguardSettings) throws PluginInstantiationException
	{
		super(plugin);

		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);

		this.config = config;
		this.images = images;
		this.entrance = entrance;
		this.warnings = warnings;
		this.safeguardSettings = safeguardSettings;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		boolean crystalWarningsShown = config.displayEntranceOverlay() && warnings.applyHere();
		List<TextGroup> groups = new ArrayList<>();
		// Valid entrances are only those the player is not already past.
		for (LocatedEntrance located : entrance.getValidEntrances())
		{
			EntranceWarnings.Warning warning = warnings.highlightWarningFor(located, crystalWarningsShown);
			if (warning == null) continue;
			EntranceWarnings.Kind kind = warning.getKind();
			EntranceWarnings.Highlight highlight = new EntranceWarnings.Highlight(config, safeguardSettings, located, warning);
			Point label = drawHighlight(graphics, located.getTarget(), kind, highlight);
			if (label != null) addText(groups, located, label, kind.textColor(highlight), kind.lines(highlight));
		}
		drawText(graphics, groups);
		return null;
	}

	/**
	 * Draws the entrance's fill, outline and icon, and returns its label point for the text, or null when it has
	 * no outline or label point on screen. The icon is only fetched once there is somewhere to draw it, and may be
	 * null while it loads, so a blank copy is never cached.
	 */
	private Point drawHighlight(Graphics2D graphics, EntranceTarget target, EntranceWarnings.Kind kind,
		EntranceWarnings.Highlight highlight)
	{
		Shape outline = target.getConvexHull();
		if (outline == null) return null;

		Color fill = kind.fill(highlight);
		graphics.setColor(fill);
		graphics.fill(outline);
		graphics.setColor(fill.darker());
		graphics.draw(outline);

		Point label = target.getCanvasTextLocation(graphics, "", LABEL_HEIGHT);
		if (label == null) return null;

		BufferedImage image = kind.icon(images, Math.max(config.entranceOverlayImageScale(), 0.1));
		if (image != null)
		{
			OverlayUtil.renderImageLocation(graphics,
				new Point(label.getX() - image.getWidth() / 2, label.getY() - image.getHeight() / 2), image);
		}
		return label;
	}

	private static void addText(List<TextGroup> groups, LocatedEntrance located, Point label, Color color, String[] lines)
	{
		if (lines.length == 0) return;
		EntranceDefinition definition = located.getDefinition();
		WorldPoint tile = located.getTarget().getWorldLocation();
		if (definition.isSharedText())
		{
			for (TextGroup group : groups)
			{
				if (group.accepts(definition, tile, color, lines))
				{
					group.add(tile, label);
					return;
				}
			}
		}
		TextGroup group = new TextGroup(definition, color, lines);
		group.add(tile, label);
		groups.add(group);
	}

	/** Draws each group's text once, centred below the middle of its entrances' icons. */
	private static void drawText(Graphics2D graphics, List<TextGroup> groups)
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
	}

	@RequiredArgsConstructor
	private static final class TextGroup
	{
		private final EntranceDefinition definition;
		private final Color color;
		private final String[] lines;
		private final List<WorldPoint> tiles = new ArrayList<>();
		private final List<Point> labels = new ArrayList<>();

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
