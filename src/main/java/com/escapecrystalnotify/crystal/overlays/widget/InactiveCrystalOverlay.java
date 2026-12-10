package com.escapecrystalnotify.crystal.overlays.widget;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import com.escapecrystalnotify.util.ImageCache;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;

@Singleton
public class InactiveCrystalOverlay extends Overlay
{
	private final ImageCache images;
	private final EscapeCrystalNotifyConfig config;
	private final CrystalMonitor crystal;
	private final CrystalVisibility visibility;

	@Inject
	InactiveCrystalOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, CrystalMonitor crystal,
		CrystalVisibility visibility, ImageCache images)
	{
		super(plugin);
		setPriority(config.inactiveWidgetPriority().getPriority());
		setPosition(OverlayPosition.BOTTOM_LEFT);
		setLayer(config.inactiveWidgetLayer().getLayer());

		this.config = config;
		this.crystal = crystal;
		this.visibility = visibility;
		this.images = images;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!visibility.isShown(CrystalVisibility.Category.STANDARD, config.enableOnScreenWidget(), config.alwaysDisplayOnScreenWidget())
			|| crystal.getState().isInactivityTeleportActive())
			{
			return null;
		}

		BufferedImage image = images.getWidget(false, config.inactiveCrystalWidgetScale());
		if (image == null) return null;
		graphics.drawImage(image, 0, 0, null);
		return new Dimension(image.getWidth(), image.getHeight());
	}

}
