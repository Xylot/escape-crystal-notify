package com.escapecrystalnotify.location.entrances.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.entrances.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.entrances.warnings.EntranceWarnings;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import com.escapecrystalnotify.util.ImageCache;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.function.DoubleFunction;
import javax.inject.Inject;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Highlights the valid entrances that warn: the crystal warning where entrance warnings apply and the overlay is
 * switched on, then a safeguarded boss's six-hour warning, which has no switch of its own here. Each warning is
 * drawn in its own pass, fills and then text, so a six-hour warning sits on top of a crystal warning at the same
 * entrance.
 */
public class EntranceOverlay extends Overlay
{
	private static final String[] DISABLED_TEXT_LINES = {"ESCAPE CRYSTAL", "DOES NOT WORK HERE"};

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
		if (config.displayEntranceOverlay() && warnings.applyHere()) drawCrystalWarnings(graphics);
		drawLogoutBugWarnings(graphics);
		return null;
	}

	private void drawCrystalWarnings(Graphics2D graphics)
	{
		EntranceHighlight highlights = new EntranceHighlight();
		// Valid entrances are only those the player is not already past.
		for (LocatedEntrance located : entrance.getValidEntrances())
		{
			EntranceWarnings.Warning warning = warnings.warningFor(located);
			if (warning == null) continue;
			switch (warning.getKind())
			{
				case CRYSTAL_DOES_NOT_WORK:
					highlights.add(graphics, located, fill(located), () -> icon(images::getEntranceIcon),
						config.escapeCrystalDisabledTextColor(), DISABLED_TEXT_LINES);
					break;
				case CRYSTAL_INACTIVE:
					highlights.add(graphics, located, fill(located), () -> icon(images::getEntranceIcon),
						config.escapeCrystalDisabledTextColor());
					break;
				case SETTING_TOO_HIGH:
					highlights.add(graphics, located, config.highSettingOverlayFillColor(), () -> icon(images::getEntranceIcon),
						config.highSettingOverlayTextColor(), "ESCAPE CRYSTAL SETTING TOO HIGH",
						"Current: " + warning.getCurrentSeconds() + "s · Maximum: " + warning.getMaximumSeconds() + "s");
					break;
				default:
					break;
			}
		}
		highlights.drawText(graphics);
	}

	private void drawLogoutBugWarnings(Graphics2D graphics)
	{
		EntranceHighlight highlights = new EntranceHighlight();
		for (LocatedEntrance located : entrance.getValidEntrances())
		{
			EntranceWarnings.Warning warning = warnings.logoutBugWarningFor(located);
			if (warning == null) continue;
			Color fill = safeguardSettings.highlightColor(warning.getBoss());
			highlights.add(graphics, located, fill, () -> icon(images::getSixHourIcon),
				fill.brighter(), safeguardSettings.logoutBugMessage(warning.getBoss()));
		}
		highlights.drawText(graphics);
	}

	private Color fill(LocatedEntrance located)
	{
		return located.getDefinition().isPrioritized() ? config.prioritizedEntranceOverlayFillColor() : config.entranceOverlayFillColor();
	}

	/** Returns null until the image has loaded, so a blank copy is never cached. */
	private BufferedImage icon(DoubleFunction<BufferedImage> image)
	{
		return image.apply(Math.max(config.entranceOverlayImageScale(), 0.1));
	}
}
