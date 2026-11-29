package com.escapecrystalnotify.location.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.LineComponent;
import com.escapecrystalnotify.util.PanelText;

import javax.inject.Inject;
import java.awt.*;

public class TeleportDisabledPanel extends OverlayPanel {
    private static final Font OVERLAY_PANEL_FONT = FontManager.getRunescapeFont();
    private static final int OVERLAY_PANEL_WIDTH = 185;
    private static final int OVERLAY_PANEL_HEIGHT = 40;
    private static final String TELEPORT_DISABLED_WARNING_TEXT = "WARNING: THE ESCAPE CRYSTAL DOES NOT WORK HERE";

    private final LocationMonitor location;

    @Inject
    TeleportDisabledPanel(EscapeCrystalNotifyPlugin plugin, LocationMonitor location) throws PluginInstantiationException {
        super(plugin);

        setPosition(OverlayPosition.TOP_RIGHT);
        setPriority(OverlayPriority.HIGH);

        this.location = location;
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        if (!location.isTeleportDisabledPanelEnabled()) return null;

        final FontMetrics metrics = graphics.getFontMetrics(OVERLAY_PANEL_FONT);

        panelComponent.setPreferredSize(new Dimension(OVERLAY_PANEL_WIDTH, OVERLAY_PANEL_HEIGHT));
        panelComponent.getChildren().clear();

        panelComponent.getChildren().add(LineComponent.builder()
                .left(PanelText.centered(TELEPORT_DISABLED_WARNING_TEXT, metrics, OVERLAY_PANEL_WIDTH))
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(JagexColors.CHAT_FC_TEXT_TRANSPARENT_BACKGROUND)
                .build());

        return panelComponent.render(graphics);
    }
}
