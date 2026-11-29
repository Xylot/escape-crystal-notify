package com.escapecrystalnotify.entrance.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.ItemImages;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import net.runelite.api.Point;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.overlay.*;

import javax.inject.Inject;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.util.List;

public class RegionEntranceSixHourOverlay extends Overlay {
    private static final SixHourOverlayImage previouslyGeneratedImage = new SixHourOverlayImage();
    private static BufferedImage entranceSixHourOverlayImage;
    private final EscapeCrystalNotifyConfig config;
    private final ItemImages images;
    private final LocationMonitor location;
    private final EntranceMonitor entrance;
    private final SafeguardMonitor safeguard;

    @Inject
    RegionEntranceSixHourOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, ItemImages images,
        LocationMonitor location, EntranceMonitor entrance, SafeguardMonitor safeguard) throws PluginInstantiationException {
        super(plugin);

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);

        this.config = config;
        this.images = images;
        this.location = location;
        this.entrance = entrance;
        this.safeguard = safeguard;

        initializePreviouslyGeneratedImage();
    }

    private void initializePreviouslyGeneratedImage() {
        previouslyGeneratedImage.scale = 1;
        previouslyGeneratedImage.generatedImage = entranceSixHourOverlayImage;
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        boolean enabledLeviathan = location.isAtLeviathanLobby() && safeguard.isLeviathanSixHourWarningEnabled()
                && safeguard.isCloseToLeviathanSixHourLogout();
        boolean enabledDoom = location.isAtDoomLobby() && safeguard.isDoomSixHourWarningEnabled()
                && safeguard.isCloseToDoomSixHourLogout();

        if (!enabledLeviathan && !enabledDoom) {
            return null;
        }

        List<LocatedEntrance> validEntrances = entrance.getValidEntrances();
        if (validEntrances.isEmpty()) return null;

        if (entranceSixHourOverlayImage == null) {
            entranceSixHourOverlayImage = images.getEntranceSixHourOverlayImage();
            initializePreviouslyGeneratedImage();
        }

        for (LocatedEntrance entrance : validEntrances) {
            if (!entrance.canHighlight() || entrance.isPlayerPastEntrance(location.getCurrentWorldPoint())) {
                continue;
            }

            boolean isLogoutBugWarning = entrance.getDefinition().isLogoutBugPossible();
            if (!isLogoutBugWarning) {
                continue;
            }

            Shape entranceClickbox = entrance.getTarget().getConvexHull();
            if (entranceClickbox == null) {
                continue;
            }

            Color fillColor;
            if (location.isAtLeviathanLobby()) {
                fillColor = config.leviathanLogoutBugHighlightColor();
            } else if (location.isAtDoomLobby()) {
                fillColor = config.doomLogoutBugHighlightColor();
            } else {
                fillColor = entrance.isPrioritized()
                    ? config.prioritizedEntranceOverlayFillColor() 
                    : config.entranceOverlayFillColor();
            }

            graphics.setColor(fillColor);
            graphics.fill(entranceClickbox);

            graphics.setColor(fillColor.darker());
            graphics.draw(entranceClickbox);

            Point baseImageLocation = entrance.getTarget().getCanvasTextLocation(graphics, "", 125);

            if (baseImageLocation == null) {
                continue;
            }

            BufferedImage generatedSixHourOverlayImage = generateSixHourOverlayImage();
            int xOffset = generatedSixHourOverlayImage.getWidth() / 2;
            int yOffset = generatedSixHourOverlayImage.getHeight() / 2;
            Point imageLocation = new Point(baseImageLocation.getX() - xOffset, baseImageLocation.getY() - yOffset);
            OverlayUtil.renderImageLocation(graphics, imageLocation, generatedSixHourOverlayImage);

            String logoutBugMessage;
            if (location.isAtLeviathanLobby()) {
                logoutBugMessage = config.leviathanLogoutBugMessage();
            } else if (location.isAtDoomLobby()) {
                logoutBugMessage = config.doomLogoutBugMessage();
            } else {
                logoutBugMessage = "Relog - Close to 6 hour logout";
            }
            
            FontMetrics fontMetrics = graphics.getFontMetrics();
            int textWidth = fontMetrics.stringWidth(logoutBugMessage);
            int centeredX = baseImageLocation.getX() - (textWidth / 2);
            int textY = baseImageLocation.getY() + 30;
            
            Point textLocation = new Point(centeredX, textY);
            OverlayUtil.renderTextLocation(graphics, textLocation, logoutBugMessage, fillColor.brighter());
        }

        return null;
    }

    private BufferedImage generateSixHourOverlayImage() {
        double targetScale = Math.max(config.entranceOverlayImageScale(), 0.1);
        boolean sixHourOverlayImageScaleChanged = previouslyGeneratedImage.scale != targetScale;

        if (!sixHourOverlayImageScaleChanged) {
            return previouslyGeneratedImage.generatedImage;
        }

        BufferedImage generatedSixHourOverlayImage = scaleImage(entranceSixHourOverlayImage, targetScale);

        previouslyGeneratedImage.generatedImage = generatedSixHourOverlayImage;
        previouslyGeneratedImage.scale = targetScale;

        return generatedSixHourOverlayImage;
    }

    private BufferedImage scaleImage(BufferedImage image, double scale) {
        BufferedImage scaledImage = new BufferedImage(
                (int) (scale * image.getWidth()),
                (int) (scale * image.getHeight()),
                BufferedImage.TYPE_INT_ARGB
        );

        AffineTransform at = new AffineTransform();
        at.scale(scale, scale);
        AffineTransformOp scaleOp = new AffineTransformOp(at, AffineTransformOp.TYPE_BILINEAR);
        scaledImage = scaleOp.filter(image, scaledImage);

        return scaledImage;
    }

    private static class SixHourOverlayImage {
        private double scale;
        private BufferedImage generatedImage;
    }
}
