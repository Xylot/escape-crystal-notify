package com.escapecrystalnotify.entrance.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.ImageCache;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.entrance.thresholds.WarningThresholdCheck;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.overlay.*;

import javax.inject.Inject;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;

public class EntranceOverlay extends Overlay {
    private final EscapeCrystalNotifyConfig config;
    private final ImageCache images;
    private final CrystalMonitor crystal;
    private final AccountMonitor account;
    private final LocationMonitor location;
    private final EntranceMonitor entrance;
    private final WarningThresholdCheck thresholdCheck;
    private static final String[] DISABLED_TEXT_LINES = {"ESCAPE CRYSTAL", "DOES NOT WORK HERE"};

    @Inject
    public EntranceOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, ImageCache images,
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
        boolean notHardcore = !account.isAccountTypeEnabled();
        boolean atEntranceLocation = entrance.isAtEntranceLocation();

        if (!enabled || notHardcore || !atEntranceLocation) {
            return null;
        }

        List<LocatedEntrance> validEntrances = entrance.getValidEntrances();
        if (validEntrances.isEmpty()) return null;

        EntranceHighlight highlights = new EntranceHighlight();
        for (LocatedEntrance entrance : validEntrances) {
            if (!entrance.canHighlight() || entrance.isPlayerPastEntrance(location.getCurrentWorldPoint())) {
                continue;
            }
            int maximum = thresholdCheck.getExceededMaximumSeconds(entrance);
            boolean settingTooHigh = maximum > 0;
            if (active && !entrance.getDefinition().isEscapeCrystalDisabled() && !settingTooHigh) {
                continue;
            }

            Color fillColor = settingTooHigh ? config.highSettingOverlayFillColor() : entrance.isPrioritized()
                ? config.prioritizedEntranceOverlayFillColor()
                : config.entranceOverlayFillColor();
            String[] textLines = settingTooHigh ? new String[]{"ESCAPE CRYSTAL SETTING TOO HIGH",
                "Current: " + crystal.getState().getInactivitySeconds() + "s · Maximum: " + maximum + "s"}
                : entrance.getDefinition().isEscapeCrystalDisabled() ? DISABLED_TEXT_LINES : new String[0];
            Color textColor = settingTooHigh ? config.highSettingOverlayTextColor() : config.escapeCrystalDisabledTextColor();
            highlights.add(graphics, entrance, fillColor, this::generateEntranceOverlayImage,
                textColor, textLines);
        }
        highlights.drawText(graphics);

        return null;
    }

    /** Returns null until the item images have loaded, so a blank copy is never cached. */
    private BufferedImage generateEntranceOverlayImage() {
        return images.getEntranceIcon(Math.max(config.entranceOverlayImageScale(), 0.1));
    }
}
