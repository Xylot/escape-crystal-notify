package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.PlaceConditions;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.areas.AreaResult;
import com.escapecrystalnotify.location.areas.AreaSelection;
import com.escapecrystalnotify.location.areas.Place;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.entrances.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.entrances.warnings.EntranceWarnings;
import com.escapecrystalnotify.location.monitors.GameReads;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.monitors.LocationState;
import com.escapecrystalnotify.location.monitors.SelectedRegions;
import com.escapecrystalnotify.location.overlays.TeleportDisabledPanel;
import com.escapecrystalnotify.notification.NotificationMonitor;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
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
import java.util.TreeMap;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import javax.inject.Inject;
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
	private AreaTable table;
	@Inject
	private Client client;
	@Inject
	private EscapeCrystalNotifyConfig config;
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
	private GameReads reads;
	@Inject
	private SelectedRegions selectedRegions;
	@Inject
	private TeleportDisabledPanel teleportDisabledPanel;
	@Inject
	private EntranceMonitor entranceMonitor;
	@Inject
	private SafeguardMonitor safeguard;
	@Inject
	private NotificationMonitor notifications;
	@Inject
	private CrystalLimits limits;
	@Inject
	private EntranceWarnings warnings;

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
			case TRACKED_READS: title = trackedReads(lines); break;
			case CRYSTAL_LIMITS: title = crystalLimits(lines); break;
			case SAFEGUARDS: title = safeguards(lines); break;
			case SELECTED_REGIONS: title = selectedRegions(lines); break;
			case CLIENT: title = clientState(lines); break;
			default: throw new IllegalArgumentException(String.valueOf(topic));
		}
		return new DebugSection(topic, title, List.copyOf(lines.lines));
	}

	private String playerLocation(Lines lines)
	{
		LocationState state = location.getState();
		WorldPoint point = state.getWorldPoint();
		lines.untracked().row("World Point:", point == null ? "null" : String.format("(x=%d, y=%d, z=%d, plane=%d)",
			point.getX(), point.getY(), state.getZ(), point.getPlane()));
		lines.row("Region ID:", state.getRegionId());
		lines.row("Plane:", state.getPlaneId());
		lines.row("Instance Plane:", state.getInstancePlaneId());
		lines.row("Chunk ID:", state.getChunkId());
		lines.row("Area Result:", state.getMatch().getResult());
		lines.flag("In Warning Region:", state.isInWarningRegion());
		lines.flag("At Entrance Location:", location.isAtEntranceLocation());
		return "Player Location";
	}

	private String escapeCrystal(Lines lines)
	{
		CrystalState state = crystal.getState();
		lines.flag("With Player:", state.isWithPlayer());
		lines.panel().row("Items Stored:", state.isItemsStored(), state.isItemsStored() ? WARNING : Color.WHITE);
		lines.panel().row("Crystal Stored:", state.isCrystalStored(), state.isCrystalStored() ? WARNING : Color.WHITE);
		lines.flag("Active:", state.isActive());
		lines.flag("Ring of Life:", state.isRingOfLifeActive());
		lines.flag("Left Click Teleport:", state.isLeftClickTeleportEnabled());
		lines.row("Inactivity Ticks:", state.getInactivityTicks());
		lines.panel().row("Inactivity Seconds:", state.getInactivitySeconds());
		lines.untracked().row("Expected Ticks Until Teleport:", state.getExpectedTicksUntilTeleport(),
			state.getExpectedTicksUntilTeleport() <= 0 ? Color.RED : Color.WHITE);
		lines.panel().untracked().row("Expected Seconds Until Teleport:", state.getExpectedSecondsUntilTeleport());
		lines.untracked().row("Displayed Ticks:", state.getDisplayedTicksUntilTeleport(),
			state.isTimeExpired() ? Color.RED : state.isTeleportPending() ? WARNING : Color.WHITE);
		lines.untracked().row("Client Idle Cycles:", state.getClientIdleCycles());
		lines.untracked().row("Expected Server Inactivity:", state.getExpectedServerInactivityTicks());
		lines.panel().untracked().row("Expected Server Inactivity Seconds:", state.getExpectedServerInactivitySeconds());
		lines.untracked().row("Moving:", state.isMoving());
		lines.untracked().row("Teleport Hold Ticks:", state.getTeleportHoldTicks(), state.getTeleportHoldTicks() > 0 ? WARNING : Color.WHITE);
		lines.row("Teleport Lead Ticks:", state.getTeleportLeadTicks(),
			state.getTeleportLeadTicks() != CrystalMonitor.TELEPORT_LEAD_TICKS ? WARNING : Color.WHITE);
		lines.panel().flag("Inactivity Teleport Active:", state.isInactivityTeleportActive());
		lines.panel().row("Teleport Pending:", state.isTeleportPending(), state.isTeleportPending() ? WARNING : Color.WHITE);
		lines.panel().row("Time Expired:", state.isTimeExpired(), state.isTimeExpired() ? Color.RED : Color.WHITE);
		return "Escape Crystal Status";
	}

	private String accountInfo(Lines lines)
	{
		boolean overridden = debugMode.accountTypeOverride() != null;
		lines.row("Account Type:", account.getAccountType() + (overridden ? " (OVERRIDDEN)" : ""), overridden ? WARNING : Color.WHITE);
		lines.flag("Hardcore:", account.isHardcoreAccountType());
		lines.panel().flag("Account Type Enabled:", account.isAccountTypeEnabled());
		int ticks = session.getTicksSinceLogin();
		lines.untracked().row("Ticks Since Login:", ticks < 0 ? "unknown" : String.valueOf(ticks));
		int override = config.ticksSinceLoginOverride();
		if (debugMode.timeSinceLoginOverride() != null) lines.panel().row("Ticks Since Login Override:", override, WARNING);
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
			WorldPoint playerPoint = location.getState().getWorldPoint();
			int id = entrance.getTarget().getId();
			String where = formatWorldPoint(entrance.getTarget().getWorldLocation(), entrance.getTarget().getZ());
			boolean valid = entrance.isEntranceInValidChunk();
			boolean moved = entrance.hasMoved();
			boolean past = entrance.isPlayerPastEntrance(playerPoint);
			PlaceConditions conditions = entrance.getDefinition().getConditions();
			boolean conditionsMet = conditions.holdAt(location.getState().getPlace(), reads);
			boolean forAccount = entranceMonitor.countsForAccount(entrance.getDefinition());
			Map<Integer, Integer> varbits = new TreeMap<>();
			for (int varbit : conditions.getVarbits().keySet()) varbits.put(varbit, client.getVarbitValue(varbit));
			Map<Integer, Boolean> carried = new TreeMap<>();
			for (int itemId : conditions.getCarriedItems()) carried.put(itemId, reads.carries(itemId));
			AreaDefinition owner = table.getEntrances().owner(entrance.getDefinition());

			String details = possible
				? " (For Account: " + forAccount + ", Valid: " + valid + ", Moved: " + moved + ", Past: " + past + ", Conditions Met: " + conditionsMet
					+ ", Varbits: " + varbits + (carried.isEmpty() ? "" : ", Carried: " + carried) + ")"
				: " (Can Deprioritize: " + entrance.getDefinition().canDeprioritize()
					+ ", Prioritized: " + entrance.getDefinition().isPrioritized() + ")";
			lines.overlay().note((possible ? "  - " : "- ") + id + " at " + where + details, Color.WHITE);

			lines.group(group).panel().note(id + (owner == null ? "" : " - " + owner.getName()), JagexColors.DARK_ORANGE_INTERFACE_TEXT);
			lines.group(group).panel().row("Location:", where);
			if (entrance.hasChangedTargetId()) lines.group(group).panel().row("Initial ID:", entrance.getInitialTargetId(), WARNING);
			if (possible)
			{
				lines.group(group).panel().flag("For Account:", forAccount);
				lines.group(group).panel().flag("Valid Chunk:", valid);
				lines.group(group).panel().row("Moved:", moved);
				lines.group(group).panel().row("Player Past:", past);
				lines.group(group).panel().flag("Conditions Met:", conditionsMet);
				if (!varbits.isEmpty()) lines.group(group).panel().row("Varbits:", varbits);
				if (!carried.isEmpty()) lines.group(group).panel().row("Carried:", carried);
			}
			else
			{
				lines.group(group).panel().row("Can Deprioritize:", entrance.getDefinition().canDeprioritize());
				lines.group(group).panel().row("Prioritized:", entrance.getDefinition().isPrioritized());
				lines.group(group).panel().row("Logout Bug:", entrance.getDefinition().shouldDeprioritizeForLogoutBug());
				int exceeded = warnings.getExceededLimitSeconds(entrance);
				lines.group(group).panel().row("Limit Exceeded:", exceeded == 0 ? "No" : "Yes (max " + exceeded + "s)",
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
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			lines.flag("At " + boss.getShortName() + " Region:", safeguard.isAtRegion(boss));
			lines.flag("At " + boss.getShortName() + " Lobby:", safeguard.isAtLobby(boss));
		}
		lines.flag("Disabled By Spawn:", safeguard.isDisabledBySpawn());
		lines.flag("In Safe Region:", location.getState().isInSafeRegion());
		boolean teleportDisabled = location.getState().isInTeleportDisabledRegion();
		lines.panel().row("In Teleport Disabled Region:", teleportDisabled, teleportDisabled ? WARNING : Color.WHITE);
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
		int regionId = location.getState().getRegionId();
		lines.row("Regions In Table:", regionNames(location.getState().getPlace()));
		lines.row("Display Everywhere:", config.displayEverywhere(), config.displayEverywhere() ? WARNING : Color.WHITE);
		location.getState().getMatch().getAreas().forEach((area, result) ->
			lines.row(area.getName() + ":", result, result == AreaResult.DANGEROUS ? Color.RED : Color.WHITE));
		lines.row("In Instance:", client.isInInstancedRegion());
		boolean included = selectedRegions.getIncludedRegionIds().contains(regionId);
		lines.row("Manually Included:", included, included ? WARNING : Color.WHITE);
		boolean excluded = selectedRegions.getExcludedRegionIds().contains(regionId);
		lines.row("Manually Excluded:", excluded, excluded ? WARNING : Color.WHITE);
		lines.row("Teleport Disabled Panel:", teleportDisabledPanel.isWarningShown());
		return "Region Rules";
	}

	/** Every varbit and item the area, entrance and safe rules check, with the areas that check it and its value now. */
	private String trackedReads(Lines lines)
	{
		table.getTrackedVarbits().forEach((id, areas) ->
			lines.group("Varbits").row(id + " (" + String.join(", ", areas) + "):", reads.varbit(id)));
		table.getTrackedItems().forEach((id, areas) ->
			lines.group("Carried Items").flag(id + " (" + String.join(", ", areas) + "):", reads.carries(id)));
		return "Tracked Varbits & Items";
	}

	private String crystalLimits(Lines lines)
	{
		CrystalState state = crystal.getState();
		lines.row("Crystal Setting:", state.getInactivitySeconds() + "s");
		lines.flag("Inactivity Teleport Active:", state.isInactivityTeleportActive());
		Set<AreaDefinition> nearby = entranceMonitor.getNearbyBosses();
		if (nearby.isEmpty()) lines.note("No supported entrances nearby", Color.WHITE);
		for (AreaDefinition boss : nearby)
		{
			int limit = limits.get(boss);
			boolean over = state.isInactivityTeleportActive() && state.getInactivitySeconds() > limit;
			lines.group("Nearby").row(boss.getName() + ":", "max " + limit + "s (default " + boss.getDefaultLimitSeconds() + "s)",
				over ? Color.RED : Color.WHITE);
		}
		return "Crystal Limits (" + nearby.size() + " nearby)";
	}

	private String safeguards(Lines lines)
	{
		lines.row("Logout Blocked:", safeguard.isLogoutBlocked(), safeguard.isLogoutBlocked() ? Color.RED : Color.WHITE);
		lines.row("Lobby Panel:", name(safeguard.getPanelBoss()));
		lines.row("Lobby Six-Hour Warning:", name(safeguard.getLobbySixHourWarning()));
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			String group = boss.getShortName().toUpperCase();
			lines.group(group).note(boss.getFixTarget(), JagexColors.DARK_ORANGE_INTERFACE_TEXT);
			lines.group(group).row("Logout Mode:", safeguard.getSettings().logoutMode(boss));
			lines.group(group).flag("Safeguard Enabled:", safeguard.isSafeguardEnabled(boss));
			lines.group(group).row("Six-Hour Mode:", safeguard.getSettings().sixHourMode(boss));
			lines.group(group).flag("Six-Hour Enabled:", safeguard.isSixHourWarningEnabled(boss));
			lines.group(group).row("Six-Hour Warning Ticks:", safeguard.getSettings().sixHourWarningTicks(boss));
			lines.group(group).row("Close To Six Hours:", safeguard.isCloseToSixHourLogout(boss),
				safeguard.isCloseToSixHourLogout(boss) ? WARNING : Color.WHITE);
		}
		return "Safeguards";
	}

	private String selectedRegions(Lines lines)
	{
		AreaSelection selection = selectedRegions.getSelection();
		lines.row("Area Types:", selection.getTypes().isEmpty() ? "None" : new TreeSet<>(selection.getTypes()).toString());
		lines.row("Safe For Regular Hardcore:", selection.isSafeForRegularHardcore());
		lines.row("Manually Included:", sorted(selectedRegions.getIncludedRegionIds()));
		lines.row("Manually Excluded:", sorted(selectedRegions.getExcludedRegionIds()));
		lines.row("Object Entrance IDs:", table.getEntrances().getObjectEntranceIds().size());
		lines.row("NPC Entrance IDs:", table.getEntrances().getNpcEntranceIds().size());
		lines.row("Debug Object IDs:", sorted(debugMode.getDebugGameObjectEntranceIds()));
		lines.row("Debug NPC IDs:", sorted(debugMode.getDebugNpcEntranceIds()));
		return "Selected Regions";
	}

	private String clientState(Lines lines)
	{
		lines.row("Game State:", client.getGameState());
		lines.row("World:", client.getWorld());
		lines.untracked().row("Game Tick:", client.getTickCount());
		lines.row("Developer Mode:", debugMode.isDeveloperMode());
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

	private static String name(SafeguardDefinition boss)
	{
		return boss == null ? "None" : boss.getFixTarget();
	}

	private static String sorted(Collection<Integer> ids)
	{
		return ids.isEmpty() ? "None" : new TreeSet<>(ids).toString();
	}

	/** The names of the area table's entries that cover this region. */
	/**
	 * The areas whose rules all hold at this place, not just those listing its region: Nightmare Zone and the King
	 * Black Dragon share region 9033 and are only told apart by the floor of the scene.
	 */
	String regionNames(Place place)
	{
		String names = table.getDefinitions().stream()
			.filter(area -> area.partAt(place, reads) != null)
			.map(AreaDefinition::getName)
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
