package com.escapecrystalnotify.crystal.overlays.infobox;

import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import net.runelite.client.ui.overlay.infobox.InfoBox;

import java.awt.*;
import java.awt.image.BufferedImage;

public class CrystalInfoBox extends InfoBox {
    private final EscapeCrystalNotifyConfig config;
    private final CrystalStatusText statusText;
    private final LocationMonitor location;
    public int imageId;

    public CrystalInfoBox(int imageId, BufferedImage image, EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config,
        CrystalStatusText statusText, LocationMonitor location) {
        super(image, plugin);
        this.config = config;
        this.statusText = statusText;
        this.location = location;
        this.imageId = imageId;
    }

    @Override
    public String getText() {
        return this.statusText.getItemModelDisplayText(this.config.infoBoxDisplayFormat(), this.config.infoBoxInactivityTimeFormat(), this.config.infoBoxTimeExpiredText());
    }

    @Override
    public String getTooltip() {
        // Built on each hover so it follows changes to the crystal's setting.
        return this.statusText.getInfoBoxTooltip();
    }

    @Override
    public Color getTextColor() {
        return this.statusText.getItemModelDisplayTextColor(this.config.infoBoxDisplayFormat());
    }

    @Override
    public boolean render() {
        boolean atNotifyRegion = location.isAtNotifyRegionId() || this.config.alwaysDisplayInfoBox();
        return this.config.enableInfoBox() && atNotifyRegion && !location.isAtSafeRegionId();
    }
}
