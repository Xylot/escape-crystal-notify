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
import com.escapecrystalnotify.safeguard.SafeguardBoss;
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
import net.runelite.api.WorldType;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.widgets.InterfaceID;
import net.runelite.api.widgets.Widget;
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
		if (!config.showSetCrystalMaximumOption() || !account.isAccountTypeEnabled()
			|| entrance.getValidEntrances().isEmpty()) return;
		Set<RegionDefinition> added = new HashSet<>();
		for (LocatedEntrance located : entrance.getValidEntrances())
		{
			RegionDefinition encounter = Encounters.forEntrance(located.getDefinition());
			// Offered only where the side panel has a spinner, so never where the crystal does not work.
			if (encounter == null || !Encounters.hasEntrance(encounter) || added.contains(encounter)) continue;
			for (MenuEntry entry : event.getMenuEntries())
			{
				if (!located.getTarget().matches(entry)) continue;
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
		if (safeguard.getPanelBoss() == null) return;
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

		// Only the boss whose lobby the player is in can be confirmed, and only while its notice shows.
		SafeguardBoss boss = SafeguardBoss.atLobby(location);
		if (boss != null && boss.getFixTarget().equals(event.getEntry().getTarget()) && boss.displayFixInfo(config))
		{
			configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, boss.getFixInfoKey(), false);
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
		boolean isLogoutOption = "Logout".equals(topEntry.getOption());
		// Only a world on the world switcher: objects and NPCs can have a "Switch" option too, with no widget.
		Widget widget = topEntry.getWidget();
		boolean isWorldSwitchOption = "Switch".equals(topEntry.getOption()) && widget != null
			&& WidgetUtil.componentToInterface(widget.getId()) == InterfaceID.WORLD_SWITCHER;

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

		for (LocatedEntrance located : entrance.getValidEntrances())
		{
			if (located.getTarget().matches(topEntry))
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

	/**
	 * The text of the warning entry placed above a valid entrance's "Enter" option, or null for none. Valid
	 * entrances are only those the player is not already past.
	 */
	public String getEntranceMenuWarning(LocatedEntrance located)
	{
		if (!located.canDeprioritize()) return null;

		// Logout safeguards take priority and do not depend on the crystal reminder toggle.
		if (located.shouldDeprioritizeForLogoutBug())
		{
			SafeguardBoss boss = safeguard.getLobbySixHourWarning();
			if (boss != null)
			{
				return ColorUtil.wrapWithColorTag(boss.logoutBugMessage(config), boss.highlightColor(config).brighter());
			}
		}

		boolean enabled = config.deprioritizeEntranceEnterOption();
		boolean isInPvpWorld = WorldType.isPvpWorld(client.getWorldType());

		if (!enabled || !account.isAccountTypeEnabled() || !entrance.isAtEntranceLocation() || isInPvpWorld) return null;
		CrystalState state = crystal.getState();
		if (!state.isInactivityTeleportActive())
		{
			return ColorUtil.wrapWithColorTag(config.deprioritizedMenuText(), config.deprioritizedMenuTextColor().brighter());
		}
		int maximum = thresholdCheck.getExceededMaximumSeconds(located);
		return maximum > 0 ? ColorUtil.wrapWithColorTag("Crystal setting too high (" + state.getInactivitySeconds()
			+ "s > " + maximum + "s)", config.highSettingMenuTextColor()) : null;
	}
}
