package com.escapecrystalnotify.crystal.overlays.widget;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.ImageCache;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.ImageComponent;

import javax.inject.Inject;
import java.awt.*;
import java.awt.image.BufferedImage;

public class InactiveCrystalOverlay extends Overlay {
    private final ImageCache images;
    private final EscapeCrystalNotifyConfig config;
    private final CrystalMonitor crystal;
    private final CrystalVisibility visibility;

    @Inject
    InactiveCrystalOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, CrystalMonitor crystal,
        CrystalVisibility visibility, ImageCache images) throws PluginInstantiationException {
        super(plugin);
        setPriority(config.inactiveWidgetPriority().getPriority());
        setPosition(OverlayPosition.BOTTOM_LEFT);
        setLayer(config.inactiveWidgetLayer().getLayer());

        this.config = config;
        this.crystal = crystal;
        this.visibility = visibility;
        this.images = images;
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        if (!visibility.isShown(CrystalVisibility.Category.STANDARD, config.enableOnScreenWidget(), config.alwaysDisplayOnScreenWidget())
            || crystal.getState().isInactivityTeleportActive()) {
            return null;
        }

        ImageComponent imagePanelComponent = new ImageComponent(images.getWidget(false, config.inactiveCrystalWidgetScale()));
        return imagePanelComponent.render(graphics);
    }

}
