package com.escapecrystalnotify.crystal.overlays.player;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;

public class PlayerOutlineOverlay extends Overlay
{
	private final GroundCircle groundCircle = new GroundCircle();

	/** DELETE BEFORE MERGE: where the ground circle was last drawn, for the doc screenshot sweep. */
	public java.awt.Rectangle getLastGroundCircleBounds()
	{
		return groundCircle.lastBounds;
	}
	private final Client client;
	private final EscapeCrystalNotifyConfig config;
	private final CrystalMonitor crystal;
	private final CrystalVisibility visibility;
	private final ModelOutlineRenderer outlines;

	@Inject
	public PlayerOutlineOverlay(Client client, EscapeCrystalNotifyConfig config, ModelOutlineRenderer outlines,
		CrystalMonitor crystal, CrystalVisibility visibility)
	{
		this.client = client;
		this.config = config;
		this.crystal = crystal;
		this.visibility = visibility;
		this.outlines = outlines;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	Color outlineColor()
	{
		return indicatorColor(config.enablePlayerOutline(), config.alwaysDisplayPlayerOutline(),
			config.playerOutlineActiveColor(), config.playerOutlineInactiveColor());
	}

	Color circleColor()
	{
		return indicatorColor(config.enablePlayerCircle(), config.alwaysDisplayPlayerCircle(),
			config.playerCircleActiveColor(), config.playerCircleInactiveColor());
	}

	private Color indicatorColor(boolean enabled, boolean everywhere, Color active, Color inactive)
	{
		if (!visibility.isShown(CrystalVisibility.Category.STANDARD, enabled, everywhere)) return null;
		return crystal.getState().isInactivityTeleportActive()
			? active : inactive;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Color outline = outlineColor(), circle = circleColor();
		if (!isVisible(outline) && !isVisible(circle)) return null;
		Player player = client.getLocalPlayer();
		if (player != null)
		{
			if (isVisible(circle))
			{
				drawGroundCircle(graphics, player, circle);
			}
			if (isVisible(outline))
			{
				outlines.drawOutline(player, config.playerOutlineWidth(), outline, config.playerOutlineFeather());
			}
		}
		return null;
	}

	private static boolean isVisible(Color color)
	{
		return color != null && color.getAlpha() != 0;
	}

	private void drawGroundCircle(Graphics2D graphics, Player player, Color color)
	{
		LocalPoint location = player.getLocalLocation();
		if (location == null || player.getWorldView() == null) return;
		groundCircle.draw(graphics, client, location, player.getWorldView().getPlane(), color,
			config.playerCircleWidth(), config.groundCircleGlow(), config.playerCircleDisplay(), player);
	}
}
