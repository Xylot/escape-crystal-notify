package com.escapecrystalnotify.crystal.overlays.player;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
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
	private final Client client;
	private final EscapeCrystalNotifyConfig config;
	private final CrystalMonitor crystal;
	private final AccountMonitor account;
	private final LocationMonitor location;
	private final ModelOutlineRenderer outlines;

	@Inject
	public PlayerOutlineOverlay(Client client, EscapeCrystalNotifyConfig config, ModelOutlineRenderer outlines,
		CrystalMonitor crystal, AccountMonitor account, LocationMonitor location)
	{
		this.client = client;
		this.config = config;
		this.crystal = crystal;
		this.account = account;
		this.location = location;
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
		if (!enabled || !account.isAccountTypeEnabled()
			|| (!everywhere && !location.isAtNotifyRegionId())) return null;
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
