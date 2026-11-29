package com.escapecrystalnotify.crystal.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import net.runelite.client.ui.overlay.infobox.InfoBox;

import java.awt.*;
import java.awt.image.BufferedImage;

public class CrystalInfoBox extends InfoBox {
    private final EscapeCrystalNotifyConfig config;
    private final CrystalDisplay display;
    private final LocationMonitor location;
    public int imageId;

    public CrystalInfoBox(int imageId, BufferedImage image, EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config,
        CrystalDisplay display, LocationMonitor location) {
        super(image, plugin);
        this.config = config;
        this.display = display;
        this.location = location;
        this.imageId = imageId;
    }

    @Override
    public String getText() {
        return this.display.getItemModelDisplayText(this.config.infoBoxDisplayFormat(), this.config.infoBoxInactivityTimeFormat(), this.config.infoBoxTimeExpiredText());
    }

    @Override
    public Color getTextColor() {
        return this.display.getItemModelDisplayTextColor(this.config.infoBoxDisplayFormat());
    }

    @Override
    public boolean render() {
        boolean atNotifyRegion = location.isAtNotifyRegionId() || this.config.alwaysDisplayInfoBox();
        return this.config.enableInfoBox() && atNotifyRegion && !location.isAtSafeRegionId();
    }
}
