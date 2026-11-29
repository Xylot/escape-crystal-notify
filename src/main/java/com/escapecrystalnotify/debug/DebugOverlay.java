package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.notification.NotificationMonitor;
import com.escapecrystalnotify.safeguard.SafeguardBoss;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.LineComponent;

/** The developer-mode panel listing what each monitor currently knows, in sections chosen in the debug settings. */
@Slf4j
public class DebugOverlay extends OverlayPanel
{
	private static final Font FONT = FontManager.getRunescapeSmallFont();
	private static final Font HEADER_FONT = FontManager.getRunescapeFont();
	private static final int WIDTH = 400;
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
	public DebugOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config) throws PluginInstantiationException
	{
		super(plugin);
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		setPriority(OverlayPriority.HIGH);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!debugMode.isEnabled()) return null;

		panelComponent.getChildren().clear();
		// Only the width matters; the panel works out its own height.
		panelComponent.setPreferredSize(new Dimension(WIDTH, 0));
		if (config.showPlayerLocationSection()) renderPlayerLocation();
		if (config.showEscapeCrystalSection()) renderEscapeCrystal();
		if (config.showAccountInfoSection()) renderAccountInfo();
		if (config.showPossibleEntrancesSection()) renderPossibleEntrances();
		if (config.showValidEntrancesSection()) renderValidEntrances();
		if (config.showSpecialRegionSection()) renderSpecialRegions();
		if (config.showNotificationSection()) renderNotifications();
		return panelComponent.render(graphics);
	}

	private void renderPlayerLocation()
	{
		header("PLAYER LOCATION");
		WorldPoint point = location.getCurrentWorldPoint();
		row("World Point:", point == null ? "null" : String.format("(x=%d, y=%d, z=%d, plane=%d)",
			point.getX(), point.getY(), location.getCurrentZ(), point.getPlane()));
		row("Region ID:", location.getCurrentRegionId());
		row("Plane:", location.getCurrentPlaneId());
		row("Chunk ID:", location.getCurrentChunkId());
		flag("Location Requirements Met:", location.isRegionLocationRequirementsMet());
		flag("At Notify Region:", location.isAtNotifyRegionId());
		flag("At Entrance Location:", entranceMonitor.isAtEntranceLocation());
	}

	private void renderEscapeCrystal()
	{
		CrystalState state = crystal.getState();
		header("ESCAPE CRYSTAL STATUS");
		flag("With Player:", state.isWithPlayer());
		flag("Active:", state.isActive());
		flag("Ring of Life:", state.isRingOfLifeActive());
		flag("Left Click Teleport:", state.isLeftClickTeleportEnabled());
		row("Inactivity Ticks:", state.getInactivityTicks());
		row("Expected Ticks Until Teleport:", state.getExpectedTicksUntilTeleport(),
			state.getExpectedTicksUntilTeleport() <= 0 ? Color.RED : Color.WHITE);
		row("Client Inactivity Ticks:", state.getClientInactivityTicks());
		row("Expected Server Inactivity:", state.getExpectedServerInactivityTicks());
	}

	private void renderAccountInfo()
	{
		header("ACCOUNT INFORMATION");
		boolean overridden = config.testingAccountTypeOverride() != EscapeCrystalNotifyConfig.TestingAccountType.DEFAULT;
		row("Account Type:", account.getAccountType() + (overridden ? " (OVERRIDDEN)" : ""), overridden ? Color.ORANGE : Color.WHITE);
		flag("Hardcore:", account.isHardcoreAccountType());
		row("Ticks Since Login:", session.getTicksSinceLogin());
		row("Login Time:", session.getLoginTime() == null ? "null"
			: LocalDateTime.ofInstant(session.getLoginTime(), ZoneId.systemDefault()).format(TIME_FORMATTER));
	}

	private void renderPossibleEntrances()
	{
		Map<Integer, List<LocatedEntrance>> possible = entranceMonitor.getPossibleEntrances();
		header("POSSIBLE ENTRANCES (" + possible.values().stream().mapToInt(List::size).sum() + ")");
		if (possible.isEmpty()) note("None", Color.WHITE);
		for (Map.Entry<Integer, List<LocatedEntrance>> region : possible.entrySet())
		{
			note("Region " + region.getKey() + " (" + region.getValue().size() + " entrances):", JagexColors.DARK_ORANGE_INTERFACE_TEXT);
			for (LocatedEntrance entrance : region.getValue())
			{
				entranceNote("  - ", entrance, () -> " (Valid: " + entrance.isEntranceInValidChunk()
					+ ", Moved: " + entrance.hasMoved()
					+ ", Past: " + entrance.isPlayerPastEntrance(location.getCurrentWorldPoint())
					+ ", Plane Match: " + entrance.matchesPlayerPlane(location.getCurrentPlaneId())
					+ ", Varbits: " + entranceMonitor.getVarbitConstraintValues(entrance.getDefinition().getConstraintVarbitIds()) + ")");
			}
		}
	}

	private void renderValidEntrances()
	{
		List<LocatedEntrance> valid = entranceMonitor.getValidEntrances();
		header("VALID ENTRANCES (" + valid.size() + ")");
		if (valid.isEmpty()) note("None", Color.WHITE);
		for (LocatedEntrance entrance : valid)
		{
			entranceNote("- ", entrance, () -> " (Can Highlight: " + entrance.canHighlight()
				+ ", Can Deprioritize: " + entrance.canDeprioritize()
				+ ", Prioritized: " + entrance.isPrioritized() + ")");
		}
	}

	private void renderSpecialRegions()
	{
		header("SPECIAL REGION STATUS");
		flag("At Leviathan Region:", SafeguardBoss.LEVIATHAN.isAtRegion(location));
		flag("At Leviathan Lobby:", SafeguardBoss.LEVIATHAN.isAtLobby(location));
		flag("At Doom Region:", SafeguardBoss.DOOM.isAtRegion(location));
		flag("At Doom Lobby:", SafeguardBoss.DOOM.isAtLobby(location));
		flag("Doom Floor Cleared:", safeguard.isDoomFloorCleared());
		flag("At Safe Region:", location.isAtSafeRegionId());
		flag("Western Elite Diary Done:", account.isCompletedWesternEliteDiary());
		flag("Zulrah Revive Active:", !account.hasDiedAtZulrah());
	}

	private void renderNotifications()
	{
		header("NOTIFICATION STATUS");
		row("In Time Remaining Threshold:", notifications.isInTimeRemainingThreshold(),
			notifications.isInTimeRemainingThreshold() ? Color.RED : Color.WHITE);
		row("Time Remaining Threshold Ticks:", notifications.getTimeRemainingThresholdTicks());
	}

	/** One entrance's ID and location, then its details. A target that fails to report is logged and skipped. */
	private void entranceNote(String prefix, LocatedEntrance entrance, java.util.function.Supplier<String> details)
	{
		try
		{
			note(prefix + entrance.getTarget().getId() + " at "
				+ formatWorldPoint(entrance.getTarget().getWorldLocation(), entrance.getTarget().getZ()) + details.get(), Color.WHITE);
		}
		catch (Exception ignored)
		{
			log.debug("Target={}, Definition={}, Initial World Point={}, Initial Target Id={}", entrance.getTarget(),
				entrance.getDefinition(), entrance.getInitialWorldPoint(), entrance.getInitialTargetId());
		}
	}

	private void header(String text)
	{
		panelComponent.getChildren().add(LineComponent.builder().left(text).leftFont(HEADER_FONT)
			.leftColor(JagexColors.YELLOW_INTERFACE_TEXT).build());
	}

	private void note(String text, Color color)
	{
		panelComponent.getChildren().add(LineComponent.builder().left(text).leftFont(FONT).leftColor(color).build());
	}

	private void row(String label, Object value)
	{
		row(label, value, Color.WHITE);
	}

	private void row(String label, Object value, Color valueColor)
	{
		panelComponent.getChildren().add(LineComponent.builder().left(label).leftFont(FONT).leftColor(Color.WHITE)
			.right(String.valueOf(value)).rightFont(FONT).rightColor(valueColor).build());
	}

	/** A true or false value, green when true and red when false. */
	private void flag(String label, boolean value)
	{
		row(label, value, value ? Color.GREEN : Color.RED);
	}

	private static String formatWorldPoint(WorldPoint worldPoint, int z)
	{
		if (worldPoint == null) return "null";
		return String.format("(region=%d, x=%d, y=%d, z=%d, plane=%d)", worldPoint.getRegionID(), worldPoint.getX(),
			worldPoint.getY(), z, worldPoint.getPlane());
	}
}
