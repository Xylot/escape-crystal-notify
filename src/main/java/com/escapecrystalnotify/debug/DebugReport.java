package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.entrance.thresholds.WarningThresholdCheck;
import com.escapecrystalnotify.entrance.thresholds.WarningThresholds;
import com.escapecrystalnotify.location.RegionTargets;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.regions.Encounters;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.RegionIndex;
import com.escapecrystalnotify.notification.NotificationMonitor;
import com.escapecrystalnotify.safeguard.SafeguardBoss;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import java.awt.Color;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.JagexColors;

/**
 * Reads every monitor into debug sections. The overlay and the debug panel both draw from here, so they always
 * agree. Reads game state, so it must run on the client thread.
 */
@Slf4j
@Singleton
public class DebugReport
{
	static final Color WARNING = Color.ORANGE;
	private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

	@Inject
	private Client client;
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	@Named("developerMode")
	private boolean developerMode;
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
	private RegionTargets targets;
	@Inject
	private EntranceMonitor entranceMonitor;
	@Inject
	private SafeguardMonitor safeguard;
	@Inject
	private NotificationMonitor notifications;
	@Inject
	private WarningThresholds thresholds;
	@Inject
	private WarningThresholdCheck thresholdCheck;

	/** Every section, for the panel. */
	public DebugSnapshot snapshot()
	{
		List<DebugSection> sections = new ArrayList<>();
		for (DebugTopic topic : DebugTopic.values()) sections.add(section(topic));
		return new DebugSnapshot(client.getTickCount(), Instant.now(), List.copyOf(sections));
	}

	public DebugSection section(DebugTopic topic)
	{
		Lines lines = new Lines();
		String title;
		switch (topic)
		{
			case PLAYER_LOCATION: title = playerLocation(lines); break;
			case ESCAPE_CRYSTAL: title = escapeCrystal(lines); break;
			case ACCOUNT_INFO: title = accountInfo(lines); break;
			case POSSIBLE_ENTRANCES: title = possibleEntrances(lines); break;
			case VALID_ENTRANCES: title = validEntrances(lines); break;
			case SPECIAL_REGIONS: title = specialRegions(lines); break;
			case NOTIFICATIONS: title = notificationStatus(lines); break;
			case REGION_RULES: title = regionRules(lines); break;
			case WARNING_THRESHOLDS: title = warningThresholds(lines); break;
			case SAFEGUARDS: title = safeguards(lines); break;
			case REGION_TARGETS: title = regionTargets(lines); break;
			case CLIENT: title = clientState(lines); break;
			default: throw new IllegalArgumentException(String.valueOf(topic));
		}
		return new DebugSection(topic, title, List.copyOf(lines.lines));
	}

	private String playerLocation(Lines lines)
	{
		WorldPoint point = location.getCurrentWorldPoint();
		lines.untracked().row("World Point:", point == null ? "null" : String.format("(x=%d, y=%d, z=%d, plane=%d)",
			point.getX(), point.getY(), location.getCurrentZ(), point.getPlane()));
		lines.row("Region ID:", location.getCurrentRegionId());
		lines.row("Plane:", location.getCurrentPlaneId());
		lines.row("Chunk ID:", location.getCurrentChunkId());
		lines.flag("Location Requirements Met:", location.isRegionLocationRequirementsMet());
		lines.flag("At Notify Region:", location.isAtNotifyRegionId());
		lines.flag("At Entrance Location:", entranceMonitor.isAtEntranceLocation());
		return "Player Location";
	}

	private String escapeCrystal(Lines lines)
	{
		CrystalState state = crystal.getState();
		lines.flag("With Player:", state.isWithPlayer());
		lines.flag("Active:", state.isActive());
		lines.flag("Ring of Life:", state.isRingOfLifeActive());
		lines.flag("Left Click Teleport:", state.isLeftClickTeleportEnabled());
		lines.row("Inactivity Ticks:", state.getInactivityTicks());
		lines.panel().row("Inactivity Seconds:", state.getInactivitySeconds());
		lines.untracked().row("Expected Ticks Until Teleport:", state.getExpectedTicksUntilTeleport(),
			state.getExpectedTicksUntilTeleport() <= 0 ? Color.RED : Color.WHITE);
		lines.panel().untracked().row("Expected Seconds Until Teleport:", state.getExpectedSecondsUntilTeleport());
		lines.untracked().row("Client Inactivity Ticks:", state.getClientInactivityTicks());
		lines.untracked().row("Expected Server Inactivity:", state.getExpectedServerInactivityTicks());
		lines.panel().untracked().row("Expected Server Inactivity Seconds:", state.getExpectedServerInactivitySeconds());
		lines.panel().flag("Inactivity Teleport Active:", state.isInactivityTeleportActive());
		lines.panel().row("Time Expired:", state.isTimeExpired(), state.isTimeExpired() ? Color.RED : Color.WHITE);
		return "Escape Crystal Status";
	}

	private String accountInfo(Lines lines)
	{
		boolean overridden = config.testingAccountTypeOverride() != EscapeCrystalNotifyConfig.TestingAccountType.DEFAULT;
		lines.row("Account Type:", account.getAccountType() + (overridden ? " (OVERRIDDEN)" : ""), overridden ? WARNING : Color.WHITE);
		lines.flag("Hardcore:", account.isHardcoreAccountType());
		lines.panel().flag("Account Type Enabled:", account.isAccountTypeEnabled());
		int ticks = session.getTicksSinceLogin();
		lines.untracked().row("Ticks Since Login:", ticks < 0 ? "unknown" : String.valueOf(ticks));
		int override = config.ticksSinceLoginOverride();
		if (override >= 0) lines.panel().row("Ticks Since Login Override:", override, WARNING);
		Instant login = session.getLoginTime();
		lines.row("Login Time:", login == null ? "unknown"
			: LocalDateTime.ofInstant(login, ZoneId.systemDefault()).format(TIME_FORMATTER));
		Duration length = session.getTimeSinceLogin();
		lines.panel().untracked().row("Session Length:", length == null ? "unknown" : formatDuration(length));
		return "Account Information";
	}

	private String possibleEntrances(Lines lines)
	{
		List<LocatedEntrance> possible = entranceMonitor.getPossibleEntrances();
		if (possible.isEmpty()) lines.note("None", Color.WHITE);
		// Grouped by the region each was first seen in, in the order they were recorded.
		Map<Integer, List<LocatedEntrance>> byRegion = new java.util.LinkedHashMap<>();
		for (LocatedEntrance entrance : possible)
		{
			byRegion.computeIfAbsent(entrance.getInitialWorldPoint().getRegionID(), k -> new ArrayList<>()).add(entrance);
		}
		for (Map.Entry<Integer, List<LocatedEntrance>> region : byRegion.entrySet())
		{
			lines.note("Region " + region.getKey() + " (" + region.getValue().size() + " entrances):", JagexColors.DARK_ORANGE_INTERFACE_TEXT);
			for (LocatedEntrance entrance : region.getValue())
			{
				String group = "Possible " + entranceName(entrance);
				lines.addAll(entranceLines(group, entrance, true));
			}
		}
		return "Possible Entrances (" + possible.size() + ")";
	}

	private String validEntrances(Lines lines)
	{
		List<LocatedEntrance> valid = entranceMonitor.getValidEntrances();
		if (valid.isEmpty()) lines.note("None", Color.WHITE);
		for (LocatedEntrance entrance : valid)
		{
			String group = "Valid " + entranceName(entrance);
			lines.addAll(entranceLines(group, entrance, false));
		}
		return "Valid Entrances (" + valid.size() + ")";
	}

	/**
	 * One entrance: a single long line for the overlay, and a heading with one row per detail for the panel. A
	 * target that fails to report is logged and left out.
	 */
	private List<DebugLine> entranceLines(String group, LocatedEntrance entrance, boolean possible)
	{
		Lines lines = new Lines();
		try
		{
			WorldPoint playerPoint = location.getCurrentWorldPoint();
			int id = entrance.getTarget().getId();
			String where = formatWorldPoint(entrance.getTarget().getWorldLocation(), entrance.getTarget().getZ());
			boolean valid = entrance.isEntranceInValidChunk();
			boolean moved = entrance.hasMoved();
			boolean past = entrance.isPlayerPastEntrance(playerPoint);
			boolean planeMatch = entrance.matchesPlayerPlane(location.getCurrentPlaneId());
			boolean forAccount = entranceMonitor.countsForAccount(entrance.getDefinition());
			Map<Integer, Integer> varbits = entranceMonitor.getVarbitConstraintValues(entrance.getDefinition().getConstraintVarbitIds());
			RegionDefinition owner = RegionIndex.owner(entrance.getDefinition());

			String details = possible
				? " (For Account: " + forAccount + ", Valid: " + valid + ", Moved: " + moved + ", Past: " + past + ", Plane Match: " + planeMatch
					+ ", Varbits: " + varbits + ")"
				: " (Can Highlight: " + entrance.canHighlight() + ", Can Deprioritize: " + entrance.canDeprioritize()
					+ ", Prioritized: " + entrance.isPrioritized() + ")";
			lines.overlay().note((possible ? "  - " : "- ") + id + " at " + where + details, Color.WHITE);

			lines.group(group).panel().note(id + (owner == null ? "" : " - " + owner.getRegionName()), JagexColors.DARK_ORANGE_INTERFACE_TEXT);
			lines.group(group).panel().row("Location:", where);
			if (entrance.hasChangedTargetId()) lines.group(group).panel().row("Initial ID:", entrance.getInitialTargetId(), WARNING);
			if (possible)
			{
				lines.group(group).panel().flag("For Account:", forAccount);
				lines.group(group).panel().flag("Valid Chunk:", valid);
				lines.group(group).panel().row("Moved:", moved);
				lines.group(group).panel().row("Player Past:", past);
				lines.group(group).panel().flag("Plane Match:", planeMatch);
				if (!varbits.isEmpty()) lines.group(group).panel().row("Varbits:", varbits);
			}
			else
			{
				lines.group(group).panel().row("Can Highlight:", entrance.canHighlight());
				lines.group(group).panel().row("Can Deprioritize:", entrance.canDeprioritize());
				lines.group(group).panel().row("Prioritized:", entrance.isPrioritized());
				lines.group(group).panel().row("Logout Bug:", entrance.shouldDeprioritizeForLogoutBug());
				int exceeded = thresholdCheck.getExceededMaximumSeconds(entrance);
				lines.group(group).panel().row("Threshold Exceeded:", exceeded == 0 ? "No" : "Yes (max " + exceeded + "s)",
					exceeded == 0 ? Color.WHITE : Color.RED);
			}
			return lines.lines;
		}
		catch (Exception ignored)
		{
			log.debug("Target={}, Definition={}, Initial World Point={}, Initial Target Id={}", entrance.getTarget(),
				entrance.getDefinition(), entrance.getInitialWorldPoint(), entrance.getInitialTargetId());
			return List.of();
		}
	}

	private String specialRegions(Lines lines)
	{
		lines.flag("At Leviathan Region:", SafeguardBoss.LEVIATHAN.isAtRegion(location));
		lines.flag("At Leviathan Lobby:", SafeguardBoss.LEVIATHAN.isAtLobby(location));
		lines.flag("At Doom Region:", SafeguardBoss.DOOM.isAtRegion(location));
		lines.flag("At Doom Lobby:", SafeguardBoss.DOOM.isAtLobby(location));
		lines.flag("Doom Floor Cleared:", safeguard.isDoomFloorCleared());
		lines.flag("At Safe Region:", location.isAtSafeRegionId());
		lines.flag("Western Elite Diary Done:", account.isCompletedWesternEliteDiary());
		lines.flag("Zulrah Revive Active:", !account.hasDiedAtZulrah());
		lines.panel().row("In TzHaar Entrance Region:", location.isInTzhaarEntranceRegion());
		lines.panel().row("At Teleport Disabled Region:", location.isAtTeleportDisabledRegion(),
			location.isAtTeleportDisabledRegion() ? WARNING : Color.WHITE);
		return "Special Region Status";
	}

	private String notificationStatus(Lines lines)
	{
		lines.row("In Time Remaining Threshold:", notifications.isInTimeRemainingThreshold(),
			notifications.isInTimeRemainingThreshold() ? Color.RED : Color.WHITE);
		lines.row("Time Remaining Threshold Ticks:", notifications.getTimeRemainingThresholdTicks());
		lines.panel().row("Pending Missing:", notifications.isNotifyMissing(), pending(notifications.isNotifyMissing()));
		lines.panel().row("Pending Inactive:", notifications.isNotifyInactive(), pending(notifications.isNotifyInactive()));
		lines.panel().row("Pending Time Remaining:", notifications.isNotifyTimeRemainingThreshold(),
			pending(notifications.isNotifyTimeRemainingThreshold()));
		lines.panel().row("Pending Not Left Click:", notifications.isNotifyNonLeftClickTeleport(),
			pending(notifications.isNotifyNonLeftClickTeleport()));
		lines.panel().row("Combat Required:", config.requireCombatForNotifications());
		if (config.requireCombatForNotifications())
		{
			int seconds = notifications.getSecondsSinceLastCombat();
			boolean open = seconds <= config.combatGracePeriodSeconds();
			lines.panel().untracked().row("Seconds Since Combat:", seconds >= NotificationMonitor.NO_COMBAT_SECONDS ? "never" : seconds);
			lines.panel().flag("Within Combat Grace:", open);
		}
		return "Notification Status";
	}

	private String regionRules(Lines lines)
	{
		int regionId = location.getCurrentRegionId();
		lines.row("Regions In Table:", regionNames(regionId));
		lines.row("Display Everywhere:", config.displayEverywhere(), config.displayEverywhere() ? WARNING : Color.WHITE);
		lines.flag("Target Region:", targets.isTargetRegion(regionId, account.isCompletedWesternEliteDiary(), account::hasDiedAtZulrah));
		lines.row("Entrance Only:", targets.getEntranceOnlyRegionIds().contains(regionId));
		boolean instancedOnly = targets.getInstancedOnlyRegionIds().contains(regionId);
		lines.row("Instanced Only:", instancedOnly);
		lines.row("In Instance:", client.isInInstancedRegion(), instancedOnly && !client.isInInstancedRegion() ? Color.RED : Color.WHITE);
		boolean excluded = targets.getManuallyExcludedRegionIds().contains(regionId);
		lines.row("Manually Excluded:", excluded, excluded ? WARNING : Color.WHITE);
		List<Integer> chunks = targets.getChunkRequirements().get(regionId);
		lines.row("Required Chunks:", chunks == null ? "Any" : chunks);
		if (chunks != null) lines.flag("In Required Chunk:", chunks.contains(location.getCurrentChunkId()));
		lines.row("Entered Notify Region:", location.isEnteredNotifyRegionId());
		lines.row("Teleport Disabled Panel:", location.isTeleportDisabledPanelEnabled());
		return "Region Rules";
	}

	private String warningThresholds(Lines lines)
	{
		CrystalState state = crystal.getState();
		lines.row("Crystal Setting:", state.getInactivitySeconds() + "s");
		lines.flag("Inactivity Teleport Active:", state.isInactivityTeleportActive());
		Set<RegionDefinition> nearby = entranceMonitor.getNearbyBosses();
		if (nearby.isEmpty()) lines.note("No supported entrances nearby", Color.WHITE);
		for (RegionDefinition boss : nearby)
		{
			int maximum = thresholds.get(boss);
			boolean over = state.isInactivityTeleportActive() && state.getInactivitySeconds() > maximum;
			lines.group("Nearby").row(boss.getRegionName() + ":", "max " + maximum + "s (default " + Encounters.defaultSeconds(boss) + "s)",
				over ? Color.RED : Color.WHITE);
		}
		return "Warning Thresholds (" + nearby.size() + " nearby)";
	}

	private String safeguards(Lines lines)
	{
		lines.row("Logout Blocked:", safeguard.isLogoutBlocked(), safeguard.isLogoutBlocked() ? Color.RED : Color.WHITE);
		lines.row("Lobby Panel:", name(safeguard.getPanelBoss()));
		lines.row("Lobby Six-Hour Warning:", name(safeguard.getLobbySixHourWarning()));
		for (SafeguardBoss boss : SafeguardBoss.values())
		{
			String group = boss.name();
			lines.group(group).note(boss.getFixTarget(), JagexColors.DARK_ORANGE_INTERFACE_TEXT);
			lines.group(group).row("Logout Mode:", boss.logoutMode(config));
			lines.group(group).flag("Safeguard Enabled:", safeguard.isSafeguardEnabled(boss));
			lines.group(group).row("Six-Hour Mode:", boss.sixHourMode(config));
			lines.group(group).flag("Six-Hour Enabled:", safeguard.isSixHourWarningEnabled(boss));
			lines.group(group).row("Six-Hour Warning Ticks:", boss.sixHourWarningTicks(config));
			lines.group(group).row("Close To Six Hours:", safeguard.isCloseToSixHourLogout(boss),
				safeguard.isCloseToSixHourLogout(boss) ? WARNING : Color.WHITE);
		}
		return "Safeguards";
	}

	private String regionTargets(Lines lines)
	{
		lines.row("Target Regions:", targets.getTargetRegionIds().size());
		lines.row("Entrance-Only Regions:", targets.getEntranceOnlyRegionIds().size());
		lines.row("Instanced-Only Regions:", targets.getInstancedOnlyRegionIds().size());
		lines.row("Manually Excluded:", sorted(targets.getManuallyExcludedRegionIds()));
		lines.row("Chunk-Limited Regions:", targets.getChunkRequirements().size());
		lines.row("Object Entrance IDs:", targets.getGameObjectEntranceIds().size());
		lines.row("NPC Entrance IDs:", targets.getNpcEntranceIds().size());
		lines.row("Debug Object IDs:", sorted(targets.getDebugGameObjectEntranceIds()));
		lines.row("Debug NPC IDs:", sorted(targets.getDebugNpcEntranceIds()));
		return "Region Targets";
	}

	private String clientState(Lines lines)
	{
		lines.row("Game State:", client.getGameState());
		lines.row("World:", client.getWorld());
		lines.untracked().row("Game Tick:", client.getTickCount());
		lines.row("Developer Mode:", developerMode);
		lines.flag("Debug Mode:", debugMode.isEnabled());
		lines.row("Teleport NPC On Any Teleport:", config.debugTeleportNpcOnAnyTeleport());
		return "Client";
	}

	/** Names an entrance by the ID and tile it was first seen with, which stay the same while it is tracked. */
	private static String entranceName(LocatedEntrance entrance)
	{
		WorldPoint point = entrance.getInitialWorldPoint();
		return entrance.getInitialTargetId() + (point == null ? ""
			: " at " + point.getX() + "," + point.getY() + "," + point.getPlane());
	}

	private static Color pending(boolean value)
	{
		return value ? WARNING : Color.WHITE;
	}

	private static String name(SafeguardBoss boss)
	{
		return boss == null ? "None" : boss.getFixTarget();
	}

	private static String sorted(Collection<Integer> ids)
	{
		return ids.isEmpty() ? "None" : new TreeSet<>(ids).toString();
	}

	/** The names of the region table's entries that cover this region. */
	static String regionNames(int regionId)
	{
		String names = java.util.Arrays.stream(RegionDefinition.values())
			.filter(region -> region.getRegionIdSet().contains(regionId))
			.map(RegionDefinition::getRegionName)
			.distinct()
			.collect(Collectors.joining(", "));
		return names.isEmpty() ? "None" : names;
	}

	static String formatDuration(Duration duration)
	{
		long seconds = Math.max(0, duration.getSeconds());
		return String.format("%d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60);
	}

	private static String formatWorldPoint(WorldPoint worldPoint, int z)
	{
		if (worldPoint == null) return "null";
		return String.format("(region=%d, x=%d, y=%d, z=%d, plane=%d)", worldPoint.getRegionID(), worldPoint.getX(),
			worldPoint.getY(), z, worldPoint.getPlane());
	}

	/** Collects lines. Each modifier, such as {@link #panel()}, applies to the next line only. */
	private static final class Lines
	{
		private final List<DebugLine> lines = new ArrayList<>();
		private DebugLine.Scope scope = DebugLine.Scope.BOTH;
		private String group;
		private boolean tracked = true;

		Lines panel()
		{
			scope = DebugLine.Scope.PANEL;
			return this;
		}

		Lines overlay()
		{
			scope = DebugLine.Scope.OVERLAY;
			return this;
		}

		Lines group(String group)
		{
			this.group = group;
			return this;
		}

		Lines untracked()
		{
			tracked = false;
			return this;
		}

		void row(String label, Object value)
		{
			row(label, value, Color.WHITE);
		}

		void row(String label, Object value, Color color)
		{
			add(new DebugLine(DebugLine.Kind.ROW, group, label, String.valueOf(value), color, scope, tracked));
		}

		/** A true or false value, green when true and red when false. */
		void flag(String label, boolean value)
		{
			row(label, value, value ? Color.GREEN : Color.RED);
		}

		void note(String text, Color color)
		{
			add(new DebugLine(DebugLine.Kind.NOTE, group, text, null, color, scope, false));
		}

		void addAll(List<DebugLine> more)
		{
			lines.addAll(more);
		}

		private void add(DebugLine line)
		{
			lines.add(line);
			scope = DebugLine.Scope.BOTH;
			group = null;
			tracked = true;
		}
	}
}
