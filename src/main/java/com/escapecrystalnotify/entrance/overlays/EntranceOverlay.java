package com.escapecrystalnotify.entrance.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.ItemImages;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.entrance.thresholds.WarningThresholdCheck;
import net.runelite.api.Point;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.overlay.*;

import javax.inject.Inject;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.util.List;

public class EntranceOverlay extends Overlay {
    private final EntranceOverlayImage previouslyGeneratedImage = new EntranceOverlayImage();
    private final EscapeCrystalNotifyConfig config;
    private final ItemImages images;
    private final CrystalMonitor crystal;
    private final AccountMonitor account;
    private final LocationMonitor location;
    private final EntranceMonitor entrance;
    private final WarningThresholdCheck thresholdCheck;
    private static final String ESCAPE_CRYSTAL_DISABLED_TEXT = "ESCAPE CRYSTAL\nDOES NOT WORK HERE";
    private static final String[] disabledTextLines = ESCAPE_CRYSTAL_DISABLED_TEXT.split("\n");

    @Inject
    public EntranceOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, ItemImages images,
        CrystalMonitor crystal, AccountMonitor account, LocationMonitor location,
        EntranceMonitor entrance, WarningThresholdCheck thresholdCheck) throws PluginInstantiationException {
        super(plugin);

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);

        this.config = config;
        this.images = images;
        this.crystal = crystal;
        this.account = account;
        this.location = location;
        this.entrance = entrance;
        this.thresholdCheck = thresholdCheck;
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        boolean enabled = config.displayEntranceOverlay();
        boolean active = crystal.getState().isInactivityTeleportActive();
        boolean notHardcore = account.isExcludedByHardcoreRequirement();
        boolean atEntranceLocation = entrance.isAtEntranceLocation();

        if (!enabled || notHardcore || !atEntranceLocation) {
            return null;
        }

        List<LocatedEntrance> validEntrances = entrance.getValidEntrances();
        if (validEntrances.isEmpty()) return null;

        for (LocatedEntrance entrance : validEntrances) {
            if (!entrance.canHighlight() || entrance.isPlayerPastEntrance(location.getCurrentWorldPoint())) {
                continue;
            }
            int maximum = thresholdCheck.getExceededMaximumSeconds(entrance);
            boolean settingTooHigh = maximum > 0;
            if (active && !entrance.getDefinition().isEscapeCrystalDisabled() && !settingTooHigh) {
                continue;
            }

            Shape entranceClickbox = entrance.getTarget().getConvexHull();

            if (entranceClickbox == null) {
                continue;
            }

            Color fillColor = settingTooHigh ? config.highSettingOverlayFillColor() : entrance.isPrioritized()
                ? config.prioritizedEntranceOverlayFillColor() 
                : config.entranceOverlayFillColor();

            graphics.setColor(fillColor);
            graphics.fill(entranceClickbox);

            graphics.setColor(fillColor.darker());
            graphics.draw(entranceClickbox);

            Point baseImageLocation = entrance.getTarget().getCanvasTextLocation(graphics, "", 125);

            if (baseImageLocation == null) {
                continue;
            }

            BufferedImage generatedEntranceOverlayImage = generateEntranceOverlayImage();
            if (generatedEntranceOverlayImage != null) {
                int xOffset = generatedEntranceOverlayImage.getWidth() / 2;
                int yOffset = generatedEntranceOverlayImage.getHeight() / 2;
                Point imageLocation = new Point(baseImageLocation.getX() - xOffset, baseImageLocation.getY() - yOffset);
                OverlayUtil.renderImageLocation(graphics, imageLocation, generatedEntranceOverlayImage);
            }

            if (entrance.getDefinition().isEscapeCrystalDisabled() || settingTooHigh) {
                String[] textLines = settingTooHigh ? new String[]{"ESCAPE CRYSTAL SETTING TOO HIGH",
                    "Current: " + crystal.getState().getInactivitySeconds() + "s · Maximum: " + maximum + "s"}
                    : disabledTextLines;
                Color textColor = settingTooHigh ? config.highSettingOverlayTextColor() : config.escapeCrystalDisabledTextColor();
                FontMetrics fontMetrics = graphics.getFontMetrics();

                for (int i = 0; i < textLines.length; i++) {
                    int textWidth = fontMetrics.stringWidth(textLines[i]);
                    int centeredX = baseImageLocation.getX() - (textWidth / 2);
                    int textY = baseImageLocation.getY() + 30 + (i * 15);
                    
                    Point textLocation = new Point(centeredX, textY);
                    OverlayUtil.renderTextLocation(graphics, textLocation, textLines[i], textColor);
                }
            }
        }

        return null;
    }

    /** Returns null until the item images have loaded, so a blank copy is never cached. */
    private BufferedImage generateEntranceOverlayImage() {
        BufferedImage source = images.getEntranceOverlayImage();
        if (source == null) return null;
        double targetScale = Math.max(config.entranceOverlayImageScale(), 0.1);

        if (source == previouslyGeneratedImage.source && previouslyGeneratedImage.scale == targetScale) {
            return previouslyGeneratedImage.generatedImage;
        }

        BufferedImage generatedEntranceOverlayImage = targetScale == 1 ? source : scaleImage(source, targetScale);

        previouslyGeneratedImage.source = source;
        previouslyGeneratedImage.generatedImage = generatedEntranceOverlayImage;
        previouslyGeneratedImage.scale = targetScale;

        return generatedEntranceOverlayImage;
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

    private static class EntranceOverlayImage {
        private BufferedImage source;
        private double scale;
        private BufferedImage generatedImage;
    }
}
