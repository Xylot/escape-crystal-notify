package com.escapecrystalnotify.crystal.overlays.widget;

import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.ImageCache;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.ImageComponent;

import javax.inject.Inject;
import java.awt.*;
import java.awt.image.BufferedImage;

public class ActiveCrystalOverlay extends Overlay {
    private final EscapeCrystalImage previouslyGeneratedImage = new EscapeCrystalImage();
    private final EscapeCrystalNotifyConfig config;
    private final CrystalMonitor crystal;
    private final AccountMonitor account;
    private final LocationMonitor location;
    private final CrystalStatusText statusText;
    private final ImageCache images;

    @Inject
    ActiveCrystalOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, CrystalMonitor crystal,
        AccountMonitor account, LocationMonitor location, CrystalStatusText statusText, ImageCache images)
        throws PluginInstantiationException {
        super(plugin);
        setPriority(config.activeWidgetPriority().getPriority());
        setPosition(OverlayPosition.BOTTOM_LEFT);
        setLayer(config.activeWidgetLayer().getLayer());

        this.config = config;
        this.crystal = crystal;
        this.account = account;
        this.location = location;
        this.statusText = statusText;
        this.images = images;
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        boolean enabled = config.enableOnScreenWidget();
        boolean active = crystal.getState().isInactivityTeleportActive();
        boolean notHardcore = account.isExcludedByHardcoreRequirement();
        boolean inactiveOnly = config.onlyDisplayInactiveOnScreenWidget();
        boolean atSafeRegion = location.isAtSafeRegionId();

        boolean atNotifyRegion;

        if (location.isAtNotifyRegionId()) {
            atNotifyRegion = true;
        } else {
            atNotifyRegion = this.config.alwaysDisplayOnScreenWidget();
        }

        if (!enabled || notHardcore || !atNotifyRegion || !active || inactiveOnly || atSafeRegion) {
            return null;
        }

        BufferedImage generatedEscapeCrystalImage = generateEscapeCrystalImage();
        ImageComponent imagePanelComponent = new ImageComponent(generatedEscapeCrystalImage);
        return imagePanelComponent.render(graphics);
    }

    private BufferedImage generateEscapeCrystalImage() {
        double targetScale = Math.max(config.activeCrystalWidgetScale(), 1);

        // Cache on exactly what is drawn, so any setting that changes the text, colour or warning redraws it.
        String overlayText = determineActiveEscapeCrystalOverlayText();
        Color textColor = statusText.getItemModelDisplayTextColor(config.onScreenWidgetDisplayFormat());
        boolean displayLeftClickWarning = !crystal.getState().isLeftClickTeleportEnabled() && config.displayDisabledLeftClickTeleportText();

        BufferedImage scaledEscapeCrystalImage = images.getWidget(true, config.activeCrystalWidgetScale());
        if (scaledEscapeCrystalImage == previouslyGeneratedImage.scaledBaseImage
            && overlayText.equals(previouslyGeneratedImage.text)
            && textColor.equals(previouslyGeneratedImage.textColor)
            && displayLeftClickWarning == previouslyGeneratedImage.leftClickWarning) {
            return previouslyGeneratedImage.generatedImage;
        }

        BufferedImage generatedEscapeCrystalImage = drawInfoTextOnImage(scaledEscapeCrystalImage, targetScale,
            overlayText, textColor, displayLeftClickWarning);

        previouslyGeneratedImage.scaledBaseImage = scaledEscapeCrystalImage;
        previouslyGeneratedImage.generatedImage = generatedEscapeCrystalImage;
        previouslyGeneratedImage.text = overlayText;
        previouslyGeneratedImage.textColor = textColor;
        previouslyGeneratedImage.leftClickWarning = displayLeftClickWarning;

        return generatedEscapeCrystalImage;
    }

    private String determineActiveEscapeCrystalOverlayText() {
        return statusText.getItemModelDisplayText(config.onScreenWidgetDisplayFormat(), config.onScreenWidgetInactivityTimeFormat(), config.onScreenWidgetTimeExpiredText());
    }

    private BufferedImage drawInfoTextOnImage(BufferedImage image, double scale, String overlayText, Color textColor, boolean addLeftClickWarning) {
        BufferedImage imageWithInfoText = new BufferedImage(image.getWidth(), image.getHeight(), image.getType());

        Graphics g = imageWithInfoText.getGraphics();
        g.drawImage(image, 0, 0, null);

        int fontSize;
        if (overlayText.length() >= 4) {
            fontSize = 5;
        } else {
            fontSize = 6;
        }

        Font font = new Font("Arial", Font.BOLD, fontSize * (int) Math.ceil(scale));

        g.setFont(font);
        g.setColor(Color.BLACK);
        drawTextLowerFourth(g, font, overlayText, imageWithInfoText.getWidth() + 1, imageWithInfoText.getHeight() + 1);

        g.setColor(textColor);

        drawTextLowerFourth(g, font, overlayText, imageWithInfoText.getWidth() - 1, imageWithInfoText.getHeight() - 1);

        if (addLeftClickWarning){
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

    private void drawTextLowerFourth(Graphics g, Font font, String text, int x, int y) {
        FontMetrics metrics = g.getFontMetrics(font);

        int textWidth = metrics.stringWidth(text);
        int textAscent = metrics.getAscent();
        int textDescent = metrics.getDescent();

        int xDrawLocation = (x - textWidth) / 2;
        int yDrawLocation = y - (textAscent + (y - (textAscent + textDescent)) / 4);

        g.drawString(text, xDrawLocation, yDrawLocation);
    }

    private void drawTextBottomMiddle(Graphics g, Font font, String text, int x, int y) {
        FontMetrics metrics = g.getFontMetrics(font);
        int textWidth = metrics.stringWidth(text);
        int xDrawLocation = (x - textWidth) / 2;
        g.drawString(text, xDrawLocation, y);
    }

    private static class EscapeCrystalImage {
        private BufferedImage scaledBaseImage;
        private BufferedImage generatedImage;
        private String text;
        private Color textColor;
        private boolean leftClickWarning;
    }
}
