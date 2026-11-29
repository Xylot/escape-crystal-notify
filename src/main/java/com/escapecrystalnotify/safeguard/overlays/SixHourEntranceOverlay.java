package com.escapecrystalnotify.safeguard.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.ImageCache;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.safeguard.SafeguardBoss;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import net.runelite.api.Point;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.overlay.*;

import javax.inject.Inject;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;

public class SixHourEntranceOverlay extends Overlay {
    private final EscapeCrystalNotifyConfig config;
    private final ImageCache images;
    private final LocationMonitor location;
    private final EntranceMonitor entrance;
    private final SafeguardMonitor safeguard;

    @Inject
    SixHourEntranceOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, ImageCache images,
        LocationMonitor location, EntranceMonitor entrance, SafeguardMonitor safeguard) throws PluginInstantiationException {
        super(plugin);

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);

        this.config = config;
        this.images = images;
        this.location = location;
        this.entrance = entrance;
        this.safeguard = safeguard;
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        SafeguardBoss boss = safeguard.getLobbySixHourWarning();
        if (boss == null) return null;

        List<LocatedEntrance> validEntrances = entrance.getValidEntrances();
        if (validEntrances.isEmpty()) return null;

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

            Color fillColor = boss.highlightColor(config);

            graphics.setColor(fillColor);
            graphics.fill(entranceClickbox);

            graphics.setColor(fillColor.darker());
            graphics.draw(entranceClickbox);

            Point baseImageLocation = entrance.getTarget().getCanvasTextLocation(graphics, "", 125);

            if (baseImageLocation == null) {
                continue;
            }

            BufferedImage generatedSixHourOverlayImage = generateSixHourOverlayImage();
            if (generatedSixHourOverlayImage != null) {
                int xOffset = generatedSixHourOverlayImage.getWidth() / 2;
                int yOffset = generatedSixHourOverlayImage.getHeight() / 2;
                Point imageLocation = new Point(baseImageLocation.getX() - xOffset, baseImageLocation.getY() - yOffset);
                OverlayUtil.renderImageLocation(graphics, imageLocation, generatedSixHourOverlayImage);
            }

            String logoutBugMessage = boss.logoutBugMessage(config);
            FontMetrics fontMetrics = graphics.getFontMetrics();
            int textWidth = fontMetrics.stringWidth(logoutBugMessage);
            int centeredX = baseImageLocation.getX() - (textWidth / 2);
            int textY = baseImageLocation.getY() + 30;
            
            Point textLocation = new Point(centeredX, textY);
            OverlayUtil.renderTextLocation(graphics, textLocation, logoutBugMessage, fillColor.brighter());
        }

        return null;
    }

    /** Returns null until the stopwatch image has loaded, so a blank copy is never cached. */
    private BufferedImage generateSixHourOverlayImage() {
        return images.getSixHourIcon(Math.max(config.entranceOverlayImageScale(), 0.1));
    }
}
