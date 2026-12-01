package com.escapecrystalnotify.safeguard.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.ImageCache;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.entrance.overlays.EntranceHighlight;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.safeguard.SafeguardBoss;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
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

        EntranceHighlight highlights = new EntranceHighlight();
        for (LocatedEntrance entrance : validEntrances) {
            if (!entrance.canHighlight() || entrance.isPlayerPastEntrance(location.getCurrentWorldPoint())) {
                continue;
            }

            if (!entrance.getDefinition().isLogoutBugPossible()) {
                continue;
            }

            Color fillColor = boss.highlightColor(config);
            highlights.add(graphics, entrance, fillColor, this::generateSixHourOverlayImage,
                fillColor.brighter(), boss.logoutBugMessage(config));
        }
        highlights.drawText(graphics);

        return null;
    }

    /** Returns null until the stopwatch image has loaded, so a blank copy is never cached. */
    private BufferedImage generateSixHourOverlayImage() {
        return images.getSixHourIcon(Math.max(config.entranceOverlayImageScale(), 0.1));
    }
}
