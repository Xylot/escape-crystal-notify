package com.escapecrystalnotify.entrance.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.ImageCache;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.entrance.warnings.EntranceWarnings;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

public class EntranceOverlay extends Overlay
{
	private final EscapeCrystalNotifyConfig config;
	private final ImageCache images;
	private final EntranceMonitor entrance;
	private final EntranceWarnings warnings;
	private static final String[] DISABLED_TEXT_LINES = {"ESCAPE CRYSTAL", "DOES NOT WORK HERE"};

	@Inject
	public EntranceOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, ImageCache images,
		EntranceMonitor entrance, EntranceWarnings warnings) throws PluginInstantiationException
	{
		super(plugin);

		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);

		this.config = config;
		this.images = images;
		this.entrance = entrance;
		this.warnings = warnings;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.displayEntranceOverlay() || !warnings.applyHere()) return null;

		EntranceHighlight highlights = new EntranceHighlight();
		// Valid entrances are only those the player is not already past.
		for (LocatedEntrance located : entrance.getValidEntrances())
		{
			EntranceWarnings.Warning warning = warnings.warningFor(located);
			if (warning == null) continue;
			switch (warning.getKind())
			{
				case CRYSTAL_DOES_NOT_WORK:
					highlights.add(graphics, located, fill(located), this::generateEntranceOverlayImage,
						config.escapeCrystalDisabledTextColor(), DISABLED_TEXT_LINES);
					break;
				case CRYSTAL_INACTIVE:
					highlights.add(graphics, located, fill(located), this::generateEntranceOverlayImage,
						config.escapeCrystalDisabledTextColor());
					break;
				case SETTING_TOO_HIGH:
					highlights.add(graphics, located, config.highSettingOverlayFillColor(), this::generateEntranceOverlayImage,
						config.highSettingOverlayTextColor(), "ESCAPE CRYSTAL SETTING TOO HIGH",
						"Current: " + warning.getCurrentSeconds() + "s · Maximum: " + warning.getMaximumSeconds() + "s");
					break;
			}
		}
		highlights.drawText(graphics);

		return null;
	}

	private Color fill(LocatedEntrance located)
	{
		return located.isPrioritized() ? config.prioritizedEntranceOverlayFillColor() : config.entranceOverlayFillColor();
	}

	/** Returns null until the item images have loaded, so a blank copy is never cached. */
	private BufferedImage generateEntranceOverlayImage()
	{
		return images.getEntranceIcon(Math.max(config.entranceOverlayImageScale(), 0.1));
	}
}
