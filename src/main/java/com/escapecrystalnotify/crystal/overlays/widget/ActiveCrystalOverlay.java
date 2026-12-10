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
import java.util.Objects;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.ImageComponent;

public class ActiveCrystalOverlay extends Overlay
{
	private BufferedImage drawnBaseImage;
	private String drawnText;
	private Color drawnTextColor;
	private boolean drawnLeftClickWarning;
	private int drawnWidth;
	private BufferedImage drawnImage;
	private EscapeCrystalNotifyConfig.OverlayDisplayType measuredDisplay;
	private EscapeCrystalNotifyConfig.InactivityTimeFormat measuredFormat;
	private String measuredExpiredText;
	private int measuredSettingTicks;
	private int measuredScale;
	private int measuredWidth;
	/** Texts measured so far, for tests. */
	int measurements;
	private final EscapeCrystalNotifyConfig config;
	private final CrystalMonitor crystal;
	private final CrystalVisibility visibility;
	private final CrystalStatusText statusText;
	private final ImageCache images;

	@Inject
	ActiveCrystalOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, CrystalMonitor crystal,
		CrystalVisibility visibility, CrystalStatusText statusText, ImageCache images)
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
		int targetScale = Math.max(config.activeCrystalWidgetScale(), 1);

		// Cache on exactly what is drawn, so any setting that changes the text, colour or warning redraws it.
		String overlayText = determineActiveEscapeCrystalOverlayText();
		Color textColor = statusText.getItemModelDisplayTextColor(config.onScreenWidgetDisplayFormat());
		boolean displayLeftClickWarning = !crystal.getState().isLeftClickTeleportEnabled() && config.displayDisabledLeftClickTeleportText();

		BufferedImage scaledEscapeCrystalImage = images.getWidget(true, config.activeCrystalWidgetScale());
		int width = widestText(targetScale);
		if (drawnImage == null || drawnBaseImage != scaledEscapeCrystalImage
			|| !Objects.equals(drawnText, overlayText) || !Objects.equals(drawnTextColor, textColor)
			|| drawnLeftClickWarning != displayLeftClickWarning || drawnWidth != width)
		{
			drawnImage = drawInfoTextOnImage(scaledEscapeCrystalImage, targetScale, overlayText, textColor, displayLeftClickWarning, width);
			drawnBaseImage = scaledEscapeCrystalImage;
			drawnText = overlayText;
			drawnTextColor = textColor;
			drawnLeftClickWarning = displayLeftClickWarning;
			drawnWidth = width;
		}
		return drawnImage;
	}

	private String determineActiveEscapeCrystalOverlayText()
	{
		return statusText.getItemModelDisplayText(config.onScreenWidgetDisplayFormat(), config.onScreenWidgetInactivityTimeFormat(), config.onScreenWidgetTimeExpiredText());
	}

	/**
	 * The width, margins included, of the widest text the widget can show: the crystal's setting, which the countdown
	 * never exceeds, or the expired text. Measured again only when the setting, these settings or the size change, so
	 * the widget keeps one width while the time counts down. A shorter countdown is never wider, though drawn larger.
	 */
	private int widestText(int scale)
	{
		EscapeCrystalNotifyConfig.OverlayDisplayType display = config.onScreenWidgetDisplayFormat();
		EscapeCrystalNotifyConfig.InactivityTimeFormat format = config.onScreenWidgetInactivityTimeFormat();
		String expiredText = config.onScreenWidgetTimeExpiredText();
		int settingTicks = crystal.getState().getInactivityTicks();
		if (measuredDisplay != display || measuredFormat != format || !Objects.equals(measuredExpiredText, expiredText)
			|| measuredSettingTicks != settingTicks || measuredScale != scale)
		{
			switch (display)
			{
				case REMAINING_TIME:
					measuredWidth = Math.max(textWidth(statusText.getLongestRemainingText(format), scale), textWidth(expiredText, scale));
					measurements += 2;
					break;
				case CURRENT_SETTING:
					measuredWidth = textWidth(statusText.getItemModelCurrentSettingDisplayText(format), scale);
					measurements++;
					break;
				default:
					measuredWidth = 0;
			}
			measuredDisplay = display;
			measuredFormat = format;
			measuredExpiredText = expiredText;
			measuredSettingTicks = settingTicks;
			measuredScale = scale;
		}
		return measuredWidth;
	}

	/** The width this text takes in the font it is drawn in, plus margins for the shadow. */
	static int textWidth(String text, int scale)
	{
		if (text == null || text.isEmpty()) return 0;
		BufferedImage measure = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		Graphics measuring = measure.getGraphics();
		int width = measuring.getFontMetrics(font(text, scale)).stringWidth(text);
		measuring.dispose();
		return width + 2 * (scale + 1);
	}

	private static Font font(String text, int scale)
	{
		int fontSize = text.length() >= 4 ? 5 : 6;
		return new Font("Arial", Font.BOLD, fontSize * scale);
	}

	private BufferedImage drawInfoTextOnImage(BufferedImage image, int scale, String overlayText, Color textColor,
		boolean addLeftClickWarning, int textWidth)
	{
		Font font = font(overlayText, scale);
		// Text wider than the crystal widens the image around the centred crystal instead of being cut off.
		int width = Math.max(image.getWidth(), textWidth);

		BufferedImage imageWithInfoText = new BufferedImage(width, image.getHeight(), image.getType());
		Graphics g = imageWithInfoText.getGraphics();
		g.drawImage(image, (width - image.getWidth()) / 2, 0, null);

		g.setFont(font);
		g.setColor(Color.BLACK);
		drawTextLowerFourth(g, font, overlayText, imageWithInfoText.getWidth() + 1, imageWithInfoText.getHeight() + 1);

		g.setColor(textColor);

		drawTextLowerFourth(g, font, overlayText, imageWithInfoText.getWidth() - 1, imageWithInfoText.getHeight() - 1);

		if (addLeftClickWarning)
		{
			Font warningMessageFont = new Font("Arial", Font.BOLD, (int) (2.5 * scale));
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
}
