package com.escapecrystalnotify.menu;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.regions.Encounters;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import com.escapecrystalnotify.safeguard.overlays.SafeguardPanel;
import com.escapecrystalnotify.entrance.thresholds.WarningThresholdCheck;
import com.escapecrystalnotify.entrance.thresholds.ui.WarningThresholdInput;
import java.awt.Color;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.WorldType;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.widgets.InterfaceID;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.ui.overlay.OverlayMenuEntry;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.Text;

/**
 * All of the plugin's menu changes. They live in one place because their order matters:
 * a blocked logout is moved down before entrance warnings are added.
 */
@Singleton
public class MenuController
{
	@Inject
	private Client client;
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private ConfigManager configManager;
	@Inject
	private AccountMonitor account;
	@Inject
	private LocationMonitor location;
	@Inject
	private EntranceMonitor entrance;
	@Inject
	private SafeguardMonitor safeguard;
	@Inject
	private CrystalMonitor crystal;
	@Inject
	private WarningThresholdCheck thresholdCheck;
	@Inject
	private WarningThresholdInput thresholdInput;
	@Inject
	private SafeguardPanel safeguardPanel;

	public void onMenuOpened(MenuOpened event)
	{
		addFixConfirmationMenuEntry(event);
		if (!config.showSetCrystalMaximumOption() || entrance.getValidEntrances().isEmpty()) return;
		Set<RegionDefinition> added = new HashSet<>();
		for (LocatedEntrance located : entrance.getValidEntrances())
		{
			RegionDefinition encounter = Encounters.forEntrance(located.getDefinition());
			if (encounter == null || added.contains(encounter)) continue;
			for (MenuEntry entry : event.getMenuEntries())
			{
				if (menuEntryTargetId(entry) != located.getTarget().getId()) continue;
				// Only add this after right-click opens the menu; preserve normal left-click and safeguards.
				client.createMenuEntry(1).setOption("Set crystal maximum")
					.setTarget(ColorUtil.wrapWithColorTag(encounter.getRegionName(), Color.ORANGE))
					.setType(MenuAction.RUNELITE).onClick(e -> thresholdInput.openThresholdInput(encounter));
				added.add(encounter);
				break;
			}
		}
	}

	private void addFixConfirmationMenuEntry(MenuOpened event)
	{
		if (safeguardPanel == null
			|| (!safeguard.isLeviathanSafeguardPanelEnabled() && !safeguard.isDoomSafeguardPanelEnabled())) return;
		net.runelite.api.Point mouse = client.getMouseCanvasPosition();
		if (!safeguardPanel.getBounds().contains(mouse.getX(), mouse.getY())) return;

		for (OverlayMenuEntry fixEntry : safeguardPanel.getMenuEntries())
		{
			// RuneLite already adds overlay actions when Shift is held.
			boolean alreadyAdded = Arrays.stream(event.getMenuEntries()).anyMatch(entry ->
				fixEntry.getOption().equals(entry.getOption())
					&& fixEntry.getTarget().equals(Text.removeTags(entry.getTarget())));
			if (!alreadyAdded)
			{
				client.createMenuEntry(1).setOption(fixEntry.getOption())
					.setTarget(ColorUtil.wrapWithColorTag(fixEntry.getTarget(), Color.ORANGE))
					.setType(fixEntry.getMenuAction())
					.onClick(entry -> onOverlayMenuClicked(new OverlayMenuClicked(fixEntry, safeguardPanel)));
			}
		}
	}

	public void onOverlayMenuClicked(OverlayMenuClicked event)
	{
		if (event.getOverlay() != safeguardPanel
			|| event.getEntry().getMenuAction() != MenuAction.RUNELITE_OVERLAY
			|| !SafeguardPanel.CONFIRM_FIX_OPTION.equals(event.getEntry().getOption())) return;

		if (SafeguardPanel.LEVIATHAN_FIX_TARGET.equals(event.getEntry().getTarget())
			&& location.isAtLeviathanLobby() && config.displayLeviathanFixInfo())
		{
			configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, "displayLeviathanFixInfo", false);
		}
		else if (SafeguardPanel.DOOM_FIX_TARGET.equals(event.getEntry().getTarget())
			&& location.isAtDoomLobby() && config.displayDoomFixInfo())
		{
			configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, "displayDoomFixInfo", false);
		}
	}

	public void onPostMenuSort()
	{
		if (safeguard.isLogoutBlocked())
		{
			deprioritizeLogoutButton();
		}

		deprioritizeEnterOption();
	}

	private void deprioritizeLogoutButton()
	{
		MenuEntry[] menuEntries = client.getMenuEntries();

		if (menuEntries.length == 0) return;

		int topEntryIndex = menuEntries.length - 1;
		MenuEntry topEntry = menuEntries[topEntryIndex];
		boolean isLogoutOption = topEntry.getOption().equals("Logout");
		boolean isWorldSwitchOption = topEntry.getOption().equals("Switch")
			&& WidgetUtil.componentToInterface(topEntry.getWidget().getId()) == InterfaceID.WORLD_SWITCHER;

		if (!isLogoutOption && !isWorldSwitchOption) return;

		if (menuEntries.length == 1)
		{
			client.getMenu().createMenuEntry(0).setType(MenuAction.CANCEL);
		}
		else
		{
			MenuEntry cancelEntry = menuEntries[0];
			menuEntries[topEntryIndex] = cancelEntry;
			menuEntries[0] = topEntry;
			client.setMenuEntries(menuEntries);
		}
	}

	private void deprioritizeEnterOption()
	{
		MenuEntry[] menuEntries = client.getMenuEntries();

		if (menuEntries.length == 0) return;

		MenuEntry topEntry = menuEntries[menuEntries.length - 1];

		if (entrance.getValidEntrances().isEmpty()) return;

		String optionText = null;
		int entryId = menuEntryTargetId(topEntry);

		for (LocatedEntrance located : entrance.getValidEntrances())
		{
			if (entryId == located.getTarget().getId())
			{
				optionText = getEntranceMenuWarning(located);
				if (optionText != null) break;
			}
		}

		if (optionText == null) return;

		MenuEntry[] newEntries = new MenuEntry[menuEntries.length + 1];
		System.arraycopy(menuEntries, 0, newEntries, 0, menuEntries.length);
		newEntries[newEntries.length - 1] = client.createMenuEntry(0).setType(MenuAction.CANCEL).setOption(optionText).setTarget("");

		client.setMenuEntries(newEntries);
	}

	/** The text of the warning entry placed above an entrance's "Enter" option, or null for none. */
	public String getEntranceMenuWarning(LocatedEntrance located)
	{
		if (!located.canDeprioritize() || located.isPlayerPastEntrance(location.getCurrentWorldPoint())) return null;

		// Logout safeguards take priority and do not depend on the crystal reminder toggle.
		if (located.shouldDeprioritizeForLogoutBug())
		{
			if (safeguard.isLeviathanSixHourWarningEnabled() && location.isAtLeviathanLobby() && safeguard.isCloseToLeviathanSixHourLogout())
			{
				return ColorUtil.wrapWithColorTag(config.leviathanLogoutBugMessage(), config.leviathanLogoutBugHighlightColor().brighter());
			}
			if (safeguard.isDoomSixHourWarningEnabled() && location.isAtDoomLobby() && safeguard.isCloseToDoomSixHourLogout())
			{
				return ColorUtil.wrapWithColorTag(config.doomLogoutBugMessage(), config.doomLogoutBugHighlightColor().brighter());
			}
		}

		boolean enabled = config.deprioritizeEntranceEnterOption();
		boolean isInPvpWorld = WorldType.isPvpWorld(client.getWorldType());

		if (!enabled || account.isExcludedByHardcoreRequirement() || !entrance.isAtEntranceLocation() || isInPvpWorld) return null;
		CrystalState state = crystal.getState();
		if (!state.isInactivityTeleportActive())
		{
			return ColorUtil.wrapWithColorTag(config.deprioritizedMenuText(), config.deprioritizedMenuTextColor().brighter());
		}
		int maximum = thresholdCheck.getExceededMaximumSeconds(located);
		return maximum > 0 ? ColorUtil.wrapWithColorTag("Crystal setting too high (" + state.getInactivitySeconds()
			+ "s > " + maximum + "s)", config.highSettingMenuTextColor()) : null;
	}

	private static int menuEntryTargetId(MenuEntry entry)
	{
		NPC npc = entry.getNpc();
		return npc != null ? npc.getId() : entry.getIdentifier();
	}
}
