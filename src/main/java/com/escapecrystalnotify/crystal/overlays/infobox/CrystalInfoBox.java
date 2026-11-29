package com.escapecrystalnotify.crystal.overlays.infobox;

import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import net.runelite.client.ui.overlay.infobox.InfoBox;

import java.awt.*;
import java.awt.image.BufferedImage;

public class CrystalInfoBox extends InfoBox {
    private final EscapeCrystalNotifyConfig config;
    private final CrystalStatusText statusText;
    private final CrystalVisibility visibility;
    public int imageId;

    public CrystalInfoBox(int imageId, BufferedImage image, EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config,
        CrystalStatusText statusText, CrystalVisibility visibility) {
        super(image, plugin);
        this.config = config;
        this.statusText = statusText;
        this.visibility = visibility;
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
        return visibility.isShown(CrystalVisibility.Category.STANDARD, this.config.enableInfoBox(), this.config.alwaysDisplayInfoBox());
    }
}
