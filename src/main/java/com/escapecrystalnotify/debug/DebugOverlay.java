package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.notification.NotificationMonitor;
import com.escapecrystalnotify.safeguard.SafeguardBoss;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.LineComponent;

import javax.inject.Inject;

import lombok.extern.slf4j.Slf4j;

import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;


@Slf4j
public class DebugOverlay extends OverlayPanel {
    private static final Font OVERLAY_PANEL_FONT = FontManager.getRunescapeSmallFont();
    private static final Font OVERLAY_PANEL_HEADER_FONT = FontManager.getRunescapeFont();
    private static final int OVERLAY_PANEL_WIDTH = 400;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final EscapeCrystalNotifyConfig config;
    @Inject
    private DebugMode debugMode;
    @Inject
    private AccountMonitor account;
    @Inject
    private SessionMonitor session;
    @Inject
    private CrystalMonitor crystal;
    @Inject
    private LocationMonitor location;
    @Inject
    private EntranceMonitor entranceMonitor;
    @Inject
    private SafeguardMonitor safeguard;
    @Inject
    private NotificationMonitor notifications;

    @Inject
    public DebugOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config) throws PluginInstantiationException {
        super(plugin);
        this.config = config;
        
        setPosition(OverlayPosition.TOP_LEFT);
        setPriority(OverlayPriority.HIGH);
    }

    @Override
    public Dimension render(Graphics2D graphics) {
        if (!debugMode.isEnabled()) {
            return null;
        }

        panelComponent.getChildren().clear();
        panelComponent.setPreferredSize(new Dimension(OVERLAY_PANEL_WIDTH, 50));

        int totalHeight = 0;

        if (config.showPlayerLocationSection()) {
            totalHeight += renderPlayerLocationSection();
        }

        if (config.showEscapeCrystalSection()) {
            totalHeight += renderEscapeCrystalSection();
        }

        if (config.showAccountInfoSection()) {
            totalHeight += renderAccountInfoSection();
        }

        if (config.showPossibleEntrancesSection()) {
            totalHeight += renderPossibleEntrancesSection();
        }

        if (config.showValidEntrancesSection()) {
            totalHeight += renderValidEntrancesSection();
        }

        if (config.showSpecialRegionSection()) {
            totalHeight += renderSpecialRegionSection();
        }

        if (config.showNotificationSection()) {
            totalHeight += renderNotificationSection();
        }

        panelComponent.setPreferredSize(new Dimension(OVERLAY_PANEL_WIDTH, totalHeight + 20));

        return panelComponent.render(graphics);
    }

    private int renderPlayerLocationSection() {
        int height = 0;
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("PLAYER LOCATION")
                .leftFont(OVERLAY_PANEL_HEADER_FONT)
                .leftColor(JagexColors.YELLOW_INTERFACE_TEXT)
                .build());
        height += 20;

        WorldPoint worldPoint = location.getCurrentWorldPoint();
        String worldPointText = worldPoint != null ? 
            String.format("(x=%d, y=%d, z=%d, plane=%d)", worldPoint.getX(), worldPoint.getY(), location.getCurrentZ(), worldPoint.getPlane()) : "null";
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("World Point:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(worldPointText)
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(Color.WHITE)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Region ID:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(location.getCurrentRegionId()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(Color.WHITE)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Plane:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(location.getCurrentPlaneId()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(Color.WHITE)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Chunk ID:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(location.getCurrentChunkId()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(Color.WHITE)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Location Requirements Met:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(location.isRegionLocationRequirementsMet()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(location.isRegionLocationRequirementsMet() ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("At Notify Region:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(location.isAtNotifyRegionId()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(location.isAtNotifyRegionId() ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("At Entrance Location:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(entranceMonitor.isAtEntranceLocation()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(entranceMonitor.isAtEntranceLocation() ? Color.GREEN : Color.RED)
                .build());
        height += 20; 

        return height;
    }

    private int renderEscapeCrystalSection() {
        int height = 0;
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("ESCAPE CRYSTAL STATUS")
                .leftFont(OVERLAY_PANEL_HEADER_FONT)
                .leftColor(JagexColors.YELLOW_INTERFACE_TEXT)
                .build());
        height += 20;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("With Player:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(crystal.getState().isWithPlayer()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(crystal.getState().isWithPlayer() ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Active:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(crystal.getState().isActive()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(crystal.getState().isActive() ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Ring of Life:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(crystal.getState().isRingOfLifeActive()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(crystal.getState().isRingOfLifeActive() ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Left Click Teleport:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(crystal.getState().isLeftClickTeleportEnabled()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(crystal.getState().isLeftClickTeleportEnabled() ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Inactivity Ticks:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(crystal.getState().getInactivityTicks()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(Color.WHITE)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Expected Ticks Until Teleport:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(crystal.getState().getExpectedTicksUntilTeleport()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(crystal.getState().getExpectedTicksUntilTeleport() <= 0 ? Color.RED : Color.WHITE)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Client Inactivity Ticks:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(crystal.getState().getClientInactivityTicks()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(Color.WHITE)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Expected Server Inactivity:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(crystal.getState().getExpectedServerInactivityTicks()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(Color.WHITE)
                .build());
        height += 20; 

        return height;
    }

    private int renderAccountInfoSection() {
        int height = 0;
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("ACCOUNT INFORMATION")
                .leftFont(OVERLAY_PANEL_HEADER_FONT)
                .leftColor(JagexColors.YELLOW_INTERFACE_TEXT)
                .build());
        height += 20;

        String accountTypeText = account.getAccountType().toString();
        boolean isOverridden = config.testingAccountTypeOverride() != EscapeCrystalNotifyConfig.TestingAccountType.DEFAULT;
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Account Type:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(accountTypeText + (isOverridden ? " (OVERRIDDEN)" : ""))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(isOverridden ? Color.ORANGE : Color.WHITE)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Hardcore:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(account.isHardcoreAccountType()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(account.isHardcoreAccountType() ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Ticks Since Login:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(session.getTicksSinceLogin()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(Color.WHITE)
                .build());
        height += 15;

        String loginTimeText = session.getLoginTime() != null ? 
            LocalDateTime.ofInstant(session.getLoginTime(), ZoneId.systemDefault()).format(TIME_FORMATTER) : "null";
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Login Time:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(loginTimeText)
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(Color.WHITE)
                .build());
        height += 20; 

        return height;
    }

    private int renderPossibleEntrancesSection() {
        int height = 0;
        
        Map<Integer, List<LocatedEntrance>> possibleEntrances = entranceMonitor.getPossibleEntrances();
        int totalCount = possibleEntrances.values().stream().mapToInt(List::size).sum();
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("POSSIBLE ENTRANCES (" + totalCount + ")")
                .leftFont(OVERLAY_PANEL_HEADER_FONT)
                .leftColor(JagexColors.YELLOW_INTERFACE_TEXT)
                .build());
        height += 20;

        if (possibleEntrances.isEmpty()) {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("None")
                    .leftFont(OVERLAY_PANEL_FONT)
                    .leftColor(Color.WHITE)
                    .build());
            height += 15;
        } else {
            for (Map.Entry<Integer, List<LocatedEntrance>> entry : possibleEntrances.entrySet()) {
                int regionId = entry.getKey();
                List<LocatedEntrance> entrances = entry.getValue();
                
                panelComponent.getChildren().add(LineComponent.builder()
                        .left("Region " + regionId + " (" + entrances.size() + " entrances):")
                        .leftFont(OVERLAY_PANEL_FONT)
                        .leftColor(JagexColors.DARK_ORANGE_INTERFACE_TEXT)
                        .build());
                height += 15;
                
                for (LocatedEntrance entrance : entrances) {
                    try {
                        String entranceInfo = entrance.getTarget().getId() +
                                            " at " + formatWorldPoint(entrance.getTarget().getWorldLocation(), entrance.getTarget().getZ()) +
                                            " (Valid: " + entrance.isEntranceInValidChunk() +
                                            ", Moved: " + entrance.hasMoved() +
                                            ", Past: " + entrance.isPlayerPastEntrance(location.getCurrentWorldPoint()) +
                                            ", Plane Match: " + entrance.matchesPlayerPlane(location.getCurrentPlaneId()) +
                                            ", Varbits: " + entranceMonitor.getVarbitConstraintValues(entrance.getDefinition().getConstraintVarbitIds()) + ")";
                        
                        panelComponent.getChildren().add(LineComponent.builder()
                            .left("  - " + entranceInfo)
                            .leftFont(OVERLAY_PANEL_FONT)
                            .leftColor(Color.WHITE)
                            .build());
                        height += 15;
                    } catch (Exception ignored) {
                        log.debug("Target={}, Definition={}, Initial World Point={}, Initial Target Id={}", entrance.getTarget(), entrance.getDefinition(), entrance.getInitialWorldPoint(), entrance.getInitialTargetId());
                    }
                }
            }
        }
        height += 20;

        return height;
    }

    private int renderValidEntrancesSection() {
        int height = 0;
        
        List<LocatedEntrance> validEntrances = entranceMonitor.getValidEntrances();
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("VALID ENTRANCES (" + validEntrances.size() + ")")
                .leftFont(OVERLAY_PANEL_HEADER_FONT)
                .leftColor(JagexColors.YELLOW_INTERFACE_TEXT)
                .build());
        height += 20;

        if (validEntrances.isEmpty()) {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("None")
                    .leftFont(OVERLAY_PANEL_FONT)
                    .leftColor(Color.WHITE)
                    .build());
            height += 15;
        } else {
            for (LocatedEntrance entrance : validEntrances) {
                try {
                    String validInfo = entrance.getTarget().getId() + 
                                    " at " + formatWorldPoint(entrance.getTarget().getWorldLocation(), entrance.getTarget().getZ()) +
                                    " (Can Highlight: " + entrance.canHighlight() +
                                    ", Can Deprioritize: " + entrance.canDeprioritize() +
                                    ", Prioritized: " + entrance.isPrioritized() + ")";
                    
                    panelComponent.getChildren().add(LineComponent.builder()
                            .left("- " + validInfo)
                            .leftFont(OVERLAY_PANEL_FONT)
                            .leftColor(Color.WHITE)
                            .build());
                    height += 15;
                } catch (Exception ignored) {
                    log.debug("Target={}, Definition={}, Initial World Point={}, Initial Target Id={}", entrance.getTarget(), entrance.getDefinition(), entrance.getInitialWorldPoint(), entrance.getInitialTargetId());
                }
            }
        }
        height += 20; 

        return height;
    }

    private int renderSpecialRegionSection() {
        int height = 0;
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("SPECIAL REGION STATUS")
                .leftFont(OVERLAY_PANEL_HEADER_FONT)
                .leftColor(JagexColors.YELLOW_INTERFACE_TEXT)
                .build());
        height += 20;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("At Leviathan Region:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(SafeguardBoss.LEVIATHAN.isAtRegion(location)))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(SafeguardBoss.LEVIATHAN.isAtRegion(location) ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("At Leviathan Lobby:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(SafeguardBoss.LEVIATHAN.isAtLobby(location)))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(SafeguardBoss.LEVIATHAN.isAtLobby(location) ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("At Doom Region:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(SafeguardBoss.DOOM.isAtRegion(location)))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(SafeguardBoss.DOOM.isAtRegion(location) ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("At Doom Lobby:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(SafeguardBoss.DOOM.isAtLobby(location)))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(SafeguardBoss.DOOM.isAtLobby(location) ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Doom Floor Cleared:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(safeguard.isDoomFloorCleared()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(safeguard.isDoomFloorCleared() ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("At Safe Region:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(location.isAtSafeRegionId()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(location.isAtSafeRegionId() ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Western Elite Diary Done:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(account.isCompletedWesternEliteDiary()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(account.isCompletedWesternEliteDiary() ? Color.GREEN : Color.RED)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Zulrah Revive Active:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(!account.hasDiedAtZulrah()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(account.hasDiedAtZulrah() ? Color.RED : Color.GREEN)
                .build());
        height += 20;

        return height;
    }

    private int renderNotificationSection() {
        int height = 0;
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("NOTIFICATION STATUS")
                .leftFont(OVERLAY_PANEL_HEADER_FONT)
                .leftColor(JagexColors.YELLOW_INTERFACE_TEXT)
                .build());
        height += 20;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("In Time Remaining Threshold:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(notifications.isInTimeRemainingThreshold()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(notifications.isInTimeRemainingThreshold() ? Color.RED : Color.WHITE)
                .build());
        height += 15;

        panelComponent.getChildren().add(LineComponent.builder()
                .left("Time Remaining Threshold Ticks:")
                .leftFont(OVERLAY_PANEL_FONT)
                .leftColor(Color.WHITE)
                .right(String.valueOf(notifications.getTimeRemainingThresholdTicks()))
                .rightFont(OVERLAY_PANEL_FONT)
                .rightColor(Color.WHITE)
                .build());
        height += 20; 

        return height;
    }

    private String formatWorldPoint(WorldPoint worldPoint, int z) {
        if (worldPoint == null) return "null";
        return String.format("(region=%d, x=%d, y=%d, z=%d, plane=%d)", worldPoint.getRegionID(), worldPoint.getX(), worldPoint.getY(), z, worldPoint.getPlane());
    }
}
