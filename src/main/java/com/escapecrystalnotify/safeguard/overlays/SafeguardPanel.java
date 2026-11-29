package com.escapecrystalnotify.safeguard.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.safeguard.SafeguardBoss;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import net.runelite.api.MenuAction;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.LineComponent;
import org.apache.commons.lang3.StringUtils;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.awt.*;

/** The lobby notice for a safeguarded boss: the logout bug, its fix, the logout setting and the six-hour warning. */
@Singleton
public class SafeguardPanel extends OverlayPanel {
    public static final String CONFIRM_FIX_OPTION = "Confirm fix";
    private static final String FIX_INSTRUCTION_TEXT = "Right-click this panel and select 'Confirm fix' to hide this notice. Enable 'Display Fix Info' in the safeguard settings to show it again.";
    private static final String BUG_INFO_TEXT = "Attempting to logout during the encounter can/will DISABLE ALL PLAYER ACTIONS (teleports, prayers, food, etc...) and cause an UNAVOIDABLE DEATH";
    private static final String SIX_HOUR_WARNING_TEXT = "WARNING: You are approaching the 6-hour forced logout timer! You should re-log to avoid a potential forced death";
    private static final String LOGOUT_STATUS_HEADER_TEXT = "Current Logout Setting:";
    private static final String PROTECTED_TEXT = "Right-Click Required";
    private static final String UNPROTECTED_TEXT = "Left-Click";
    private static final String UNPROTECTED_NOTE = "NOT PROTECTED";
    private static final Font OVERLAY_PANEL_FONT = FontManager.getRunescapeSmallFont();
    private static final int OVERLAY_PANEL_WIDTH = 235;
    private static final int OVERLAY_PANEL_HEIGHT = 100;

    private final EscapeCrystalNotifyConfig config;
    private final SafeguardMonitor safeguard;

    @Inject
    public SafeguardPanel(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config,
        SafeguardMonitor safeguard) throws PluginInstantiationException {
        super(plugin);

        setPosition(OverlayPosition.TOP_RIGHT);
        setPriority(OverlayPriority.HIGH);

        this.config = config;
        this.safeguard = safeguard;
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        getMenuEntries().clear();
        panelComponent.getChildren().clear();
        SafeguardBoss boss = safeguard.getPanelBoss();
        if (boss == null) return null;

        String bugInfoHeaderText = null;
        String bugInfoText = null;
        String instructionText = null;
        String fixInfoText = null;
        boolean modeSelected = boss.isLogoutModeSelected(config);

        if (modeSelected && boss.displayBugInfo(config)) {
            bugInfoHeaderText = boss.getBugHeader();
            bugInfoText = BUG_INFO_TEXT;
            instructionText = boss.getInstructionText();
        }

        if (boss.displayFixInfo(config)) {
            fixInfoText = boss.getFixInfoText();
            if (bugInfoHeaderText == null) bugInfoHeaderText = boss.getFixedHeader();
            instructionText = FIX_INSTRUCTION_TEXT;
            addMenuEntry(MenuAction.RUNELITE_OVERLAY, CONFIRM_FIX_OPTION, boss.getFixTarget());
        }

        final FontMetrics metrics = graphics.getFontMetrics(OVERLAY_PANEL_FONT);
        panelComponent.setPreferredSize(new Dimension(OVERLAY_PANEL_WIDTH, OVERLAY_PANEL_HEIGHT));

        if (bugInfoHeaderText != null) {
            addLine(getCenteredText(bugInfoHeaderText, metrics), JagexColors.YELLOW_INTERFACE_TEXT);
        }

        if (bugInfoText != null) {
            addLine(bugInfoText, JagexColors.YELLOW_INTERFACE_TEXT);
        }

        if (fixInfoText != null) {
            if (bugInfoText != null) addSpacer();
            addLine(fixInfoText, JagexColors.YELLOW_INTERFACE_TEXT);
        }

        if (modeSelected && boss.displayLogoutSetting(config)) {
            boolean protectedLogout = safeguard.isSafeguardEnabled(boss);
            String statusText = protectedLogout ? PROTECTED_TEXT : UNPROTECTED_TEXT;
            String statusNote = protectedLogout ? boss.getProtectedNote() : UNPROTECTED_NOTE;
            Color statusColor = protectedLogout ? Color.GREEN : JagexColors.CHAT_FC_TEXT_TRANSPARENT_BACKGROUND;

            addSpacerAfterContent();
            panelComponent.getChildren().add(LineComponent.builder()
                    .left(LOGOUT_STATUS_HEADER_TEXT)
                    .leftColor(JagexColors.DARK_ORANGE_INTERFACE_TEXT)
                    .leftFont(OVERLAY_PANEL_FONT)
                    .right(statusText)
                    .rightColor(statusColor)
                    .rightFont(OVERLAY_PANEL_FONT)
                    .build());

            if (statusNote != null) {
                panelComponent.getChildren().add(LineComponent.builder()
                        .right(statusNote)
                        .rightFont(OVERLAY_PANEL_FONT)
                        .rightColor(statusColor)
                        .build());
            }
        }

        if (safeguard.isSixHourWarningShown(boss)) {
            addSpacerAfterContent();
            addLine(SIX_HOUR_WARNING_TEXT, JagexColors.CHAT_FC_TEXT_TRANSPARENT_BACKGROUND);
        }

        if (instructionText != null) {
            addSpacerAfterContent();
            addLine(instructionText, JagexColors.YELLOW_INTERFACE_TEXT);
        }

        return panelComponent.render(graphics);
    }

    private void addLine(String text, Color color) {
        panelComponent.getChildren().add(LineComponent.builder()
                .left(text)
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(color)
                .build());
    }

    private void addSpacer() {
        panelComponent.getChildren().add(LineComponent.builder().left("\n").build());
    }

    private void addSpacerAfterContent() {
        if (!panelComponent.getChildren().isEmpty()) addSpacer();
    }

    private static String getCenteredText(String text, FontMetrics metrics) {
        int spaceWidth = metrics.stringWidth(" ");
        int remainingWidth = OVERLAY_PANEL_WIDTH - metrics.stringWidth(text);
        int requiredSpaces = remainingWidth / spaceWidth;
        int characterCount = text.length() + requiredSpaces;
        return StringUtils.center(text, characterCount);
    }
}
