package com.escapecrystalnotify.menu;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.entrances.EntranceIndex;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.entrances.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.entrances.thresholds.ui.WarningThresholdInput;
import com.escapecrystalnotify.location.entrances.warnings.EntranceWarnings;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import com.escapecrystalnotify.safeguard.overlays.SafeguardPanel;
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
	private AccountMonitor account;
	@Inject
	private EntranceMonitor entrance;
	@Inject
	private SafeguardMonitor safeguard;
	@Inject
	private EntranceWarnings warnings;
	@Inject
	private WarningThresholdInput thresholdInput;
	@Inject
	private SafeguardPanel safeguardPanel;

	public void onMenuOpened(MenuOpened event)
	{
		addFixConfirmationMenuEntry(event);
		// Only the account gate, not EntranceWarnings.applyHere: valid entrances also stay in the entrance regions
		// of areas marked alwaysTrackEntrance() where no warning applies, and the maximum can still be set there.
		if (!config.showSetCrystalMaximumOption() || !account.isAccountTypeEnabled()
			|| entrance.getValidEntrances().isEmpty()) return;
		Set<AreaDefinition> added = new HashSet<>();
		for (LocatedEntrance located : entrance.getValidEntrances())
		{
			AreaDefinition encounter = EntranceIndex.encounterOf(located.getDefinition());
			// Offered only where the side panel has a spinner, so never where the crystal does not work.
			if (encounter == null || !encounter.hasMaximumSetting() || added.contains(encounter)) continue;
			for (MenuEntry entry : event.getMenuEntries())
			{
				if (!located.getTarget().matches(entry)) continue;
				// Only add this after right-click opens the menu; preserve normal left-click and safeguards.
				client.createMenuEntry(1).setOption("Set crystal maximum")
					.setTarget(ColorUtil.wrapWithColorTag(encounter.getName(), Color.ORANGE))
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
		SafeguardDefinition boss = safeguard.getLobbyBoss();
		if (boss != null && boss.getFixTarget().equals(event.getEntry().getTarget()) && safeguard.getSettings().displayFixInfo(boss))
		{
			safeguard.getSettings().hideFixInfo(boss);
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
		// Runs every frame; reading the menu copies it, so do that only near an entrance.
		if (entrance.getValidEntrances().isEmpty()) return;

		MenuEntry[] menuEntries = client.getMenuEntries();

		if (menuEntries.length == 0) return;

		MenuEntry topEntry = menuEntries[menuEntries.length - 1];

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
	 * entrances are only those the player is not already past. A crystal warning takes priority, as on the
	 * overlay; the six-hour warning does not depend on the crystal reminder setting or PvP worlds. Where the
	 * crystal does not work, "Enter" keeps its place.
	 */
	public String getEntranceMenuWarning(LocatedEntrance located)
	{
		if (!located.getDefinition().canDeprioritize()) return null;
		boolean crystalWarningsShown = config.deprioritizeEntranceEnterOption() && warnings.applyHere()
			&& !WorldType.isPvpWorld(client.getWorldType());
		EntranceWarnings.Warning warning = warnings.topWarningFor(located, crystalWarningsShown);
		if (warning == null) return null;
		switch (warning.getKind())
		{
			case LOGOUT_BUG:
				SafeguardSettings settings = safeguard.getSettings();
				return ColorUtil.wrapWithColorTag(settings.logoutBugMessage(warning.getBoss()),
					settings.highlightColor(warning.getBoss()).brighter());
			case CRYSTAL_INACTIVE:
				return ColorUtil.wrapWithColorTag(config.deprioritizedMenuText(), config.deprioritizedMenuTextColor().brighter());
			case SETTING_TOO_HIGH:
				return ColorUtil.wrapWithColorTag("Crystal setting too high (" + warning.getCurrentSeconds() + "s > "
					+ warning.getMaximumSeconds() + "s)", config.highSettingMenuTextColor());
			default:
				return null;
		}
	}
}
