package com.escapecrystalnotify.crystal.overlays.widget;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.ImageCache;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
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
    private final AccountMonitor account;
    private final LocationMonitor location;

    @Inject
    InactiveCrystalOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config, CrystalMonitor crystal,
        AccountMonitor account, LocationMonitor location, ImageCache images) throws PluginInstantiationException {
        super(plugin);
        setPriority(config.inactiveWidgetPriority().getPriority());
        setPosition(OverlayPosition.BOTTOM_LEFT);
        setLayer(config.inactiveWidgetLayer().getLayer());

        this.config = config;
        this.crystal = crystal;
        this.account = account;
        this.location = location;
        this.images = images;
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        boolean enabled = config.enableOnScreenWidget();
        boolean active = crystal.getState().isInactivityTeleportActive();
        boolean notHardcore = account.isExcludedByHardcoreRequirement();
        boolean atSafeRegion = location.isAtSafeRegionId();

        boolean atNotifyRegion;
        if (location.isAtNotifyRegionId()) {
            atNotifyRegion = true;
        } else {
            atNotifyRegion = this.config.alwaysDisplayOnScreenWidget();
        }

        if (!enabled || notHardcore || !atNotifyRegion || active || atSafeRegion) {
            return null;
        }

        ImageComponent imagePanelComponent = new ImageComponent(images.getWidget(false, config.inactiveCrystalWidgetScale()));
        return imagePanelComponent.render(graphics);
    }

}
