package com.escapecrystalnotify.crystal.overlays.widget;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import com.escapecrystalnotify.util.ImageCache;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import lombok.Value;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.ImageComponent;

public class ActiveCrystalOverlay extends Overlay
{
	/** What the last image was drawn from, and the image; it is drawn again only when what it shows changes. */
	private Drawn drawn;
	private BufferedImage drawnImage;
	private final EscapeCrystalNotifyConfig config;
	private final CrystalMonitor crystal;
	private final CrystalVisibility visibility;
	private final CrystalStatusText statusText;
	private final ImageCache images;

	@Inject
	ActiveCrystalOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, CrystalMonitor crystal,
		CrystalVisibility visibility, CrystalStatusText statusText, ImageCache images)
		throws PluginInstantiationException
	{
		super(plugin);
		setPriority(config.activeWidgetPriority().getPriority());
		setPosition(OverlayPosition.BOTTOM_LEFT);
		setLayer(config.activeWidgetLayer().getLayer());

		this.config = config;
		this.crystal = crystal;
		this.visibility = visibility;
		this.statusText = statusText;
		this.images = images;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!visibility.isShown(CrystalVisibility.Category.STANDARD, config.enableOnScreenWidget(), config.alwaysDisplayOnScreenWidget())
			|| !crystal.getState().isInactivityTeleportActive() || config.onlyDisplayInactiveOnScreenWidget())
			{
			return null;
		}

		BufferedImage generatedEscapeCrystalImage = generateEscapeCrystalImage();
		ImageComponent imagePanelComponent = new ImageComponent(generatedEscapeCrystalImage);
		return imagePanelComponent.render(graphics);
	}

	private BufferedImage generateEscapeCrystalImage()
	{
		double targetScale = Math.max(config.activeCrystalWidgetScale(), 1);

		// Cache on exactly what is drawn, so any setting that changes the text, colour or warning redraws it.
		String overlayText = determineActiveEscapeCrystalOverlayText();
		Color textColor = statusText.getItemModelDisplayTextColor(config.onScreenWidgetDisplayFormat());
		boolean displayLeftClickWarning = !crystal.getState().isLeftClickTeleportEnabled() && config.displayDisabledLeftClickTeleportText();

		BufferedImage scaledEscapeCrystalImage = images.getWidget(true, config.activeCrystalWidgetScale());
		Drawn next = new Drawn(scaledEscapeCrystalImage, overlayText, textColor, displayLeftClickWarning);
		if (!next.equals(drawn))
		{
			drawnImage = drawInfoTextOnImage(scaledEscapeCrystalImage, targetScale, overlayText, textColor, displayLeftClickWarning);
			drawn = next;
		}
		return drawnImage;
	}

	private String determineActiveEscapeCrystalOverlayText()
	{
		return statusText.getItemModelDisplayText(config.onScreenWidgetDisplayFormat(), config.onScreenWidgetInactivityTimeFormat(), config.onScreenWidgetTimeExpiredText());
	}

	private BufferedImage drawInfoTextOnImage(BufferedImage image, double scale, String overlayText, Color textColor, boolean addLeftClickWarning)
	{
		BufferedImage imageWithInfoText = new BufferedImage(image.getWidth(), image.getHeight(), image.getType());

		Graphics g = imageWithInfoText.getGraphics();
		g.drawImage(image, 0, 0, null);

		int fontSize = overlayText.length() >= 4 ? 5 : 6;

		Font font = new Font("Arial", Font.BOLD, fontSize * (int) Math.ceil(scale));

		g.setFont(font);
		g.setColor(Color.BLACK);
		drawTextLowerFourth(g, font, overlayText, imageWithInfoText.getWidth() + 1, imageWithInfoText.getHeight() + 1);

		g.setColor(textColor);

		drawTextLowerFourth(g, font, overlayText, imageWithInfoText.getWidth() - 1, imageWithInfoText.getHeight() - 1);

		if (addLeftClickWarning)
		{
			Font warningMessageFont = new Font("Arial", Font.BOLD, (int) (2.5 * Math.ceil(scale)));
			g.setFont(warningMessageFont);
			g.setColor(Color.RED);
			FontMetrics metrics = g.getFontMetrics(warningMessageFont);
			drawTextBottomMiddle(g, warningMessageFont, "NO LEFT", imageWithInfoText.getWidth(), imageWithInfoText.getHeight() - metrics.getHeight());
			drawTextBottomMiddle(g, warningMessageFont, "CLICK", imageWithInfoText.getWidth(), imageWithInfoText.getHeight());
		}

		g.dispose();

		return imageWithInfoText;
	}

	private void drawTextLowerFourth(Graphics g, Font font, String text, int x, int y)
	{
		FontMetrics metrics = g.getFontMetrics(font);

		int textWidth = metrics.stringWidth(text);
		int textAscent = metrics.getAscent();
		int textDescent = metrics.getDescent();

		int xDrawLocation = (x - textWidth) / 2;
		int yDrawLocation = y - (textAscent + (y - (textAscent + textDescent)) / 4);

		g.drawString(text, xDrawLocation, yDrawLocation);
	}

	private void drawTextBottomMiddle(Graphics g, Font font, String text, int x, int y)
	{
		FontMetrics metrics = g.getFontMetrics(font);
		int textWidth = metrics.stringWidth(text);
		int xDrawLocation = (x - textWidth) / 2;
		g.drawString(text, xDrawLocation, y);
	}

	/** The base image (compared by identity, as images are), the text, its colour and the left-click warning. */
	@Value
	private static class Drawn
	{
		BufferedImage baseImage;
		String text;
		Color textColor;
		boolean leftClickWarning;
	}
}
