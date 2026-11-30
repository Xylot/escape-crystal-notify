package com.escapecrystalnotify;

import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.infobox.InfoBoxController;
import com.escapecrystalnotify.crystal.overlays.inventory.InventoryOverlay;
import com.escapecrystalnotify.crystal.overlays.widget.ActiveCrystalOverlay;
import com.escapecrystalnotify.crystal.overlays.widget.InactiveCrystalOverlay;
import com.escapecrystalnotify.crystal.overlays.player.PlayerOutlineOverlay;
import com.escapecrystalnotify.crystal.overlays.model.Crystal3d;
import com.escapecrystalnotify.crystal.teleport.TeleportNpc;
import com.escapecrystalnotify.crystal.teleport.TeleportNpcOverlay;
import com.escapecrystalnotify.crystal.teleport.TeleportNpcTrigger;
import com.escapecrystalnotify.debug.DebugOverlay;
import com.escapecrystalnotify.debug.panel.DebugPanelController;
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.entrance.overlays.EntranceOverlay;
import com.escapecrystalnotify.safeguard.overlays.SixHourEntranceOverlay;
import com.escapecrystalnotify.location.RegionTargets;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.overlays.TeleportDisabledPanel;
import com.escapecrystalnotify.menu.MenuController;
import com.escapecrystalnotify.notification.NotificationMonitor;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import com.escapecrystalnotify.safeguard.overlays.SafeguardPanel;
import com.escapecrystalnotify.entrance.thresholds.WarningThresholds;
import com.escapecrystalnotify.entrance.thresholds.ui.SidePanelController;
import com.google.inject.Provides;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Named;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;

/**
 * Starts and stops the plugin's parts and routes game events to them in a fixed order, so every
 * monitor sees the same state within a game tick. Each feature's logic lives in its own package.
 */
@PluginDescriptor(
	name = "Escape Crystal Notify"
)
public class EscapeCrystalNotifyPlugin extends Plugin
{
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	@Named("developerMode")
	private boolean developerMode;
	@Inject
	private ClientThread clientThread;
	@Inject
	private OverlayManager overlayManager;

	@Inject
	private AccountMonitor account;
	@Inject
	private SessionMonitor session;
	@Inject
	private RegionTargets targets;
	@Inject
	private LocationMonitor location;
	@Inject
	private EntranceMonitor entrance;
	@Inject
	private CrystalMonitor crystal;
	@Inject
	private SafeguardMonitor safeguard;
	@Inject
	private NotificationMonitor notifications;
	@Inject
	private MenuController menus;
	@Inject
	private SidePanelController sidePanel;
	@Inject
	private InfoBoxController infoBoxes;
	@Inject
	private Crystal3d crystal3d;
	@Inject
	private TeleportNpc teleportNpc;
	@Inject
	private TeleportNpcTrigger teleportNpcTrigger;

	@Inject
	private ActiveCrystalOverlay activeOverlay;
	@Inject
	private InactiveCrystalOverlay inactiveOverlay;
	@Inject
	private InventoryOverlay inventoryOverlay;
	@Inject
	private PlayerOutlineOverlay playerOutlineOverlay;
	@Inject
	private TeleportNpcOverlay teleportNpcOverlay;
	@Inject
	private SafeguardPanel safeguardPanel;
	@Inject
	private TeleportDisabledPanel teleportDisabledPanel;
	@Inject
	private EntranceOverlay entranceOverlay;
	@Inject
	private SixHourEntranceOverlay sixHourEntranceOverlay;
	@Inject
	private DebugOverlay debugOverlay;
	@Inject
	private DebugPanelController debugPanel;

	@Provides
	EscapeCrystalNotifyConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(EscapeCrystalNotifyConfig.class);
	}

	@Override
	protected void startUp() throws Exception
	{
		sidePanel.startUp();
		refreshRegionSettings();
		targets.refreshEntranceIds(account.getAccountType());
		notifications.refreshNotificationSettings();
		entrance.reset();

		refreshOnScreenWidgetSettings();
		overlays().forEach(overlayManager::add);
		if (developerMode) overlayManager.add(debugOverlay);
		debugPanel.startUp();
		crystal.startUp();
	}

	@Override
	protected void shutDown() throws Exception
	{
		crystal.shutDown();
		clientThread.invoke(() ->
		{
			crystal3d.reset();
			teleportNpc.shutDown();
		});
		sidePanel.shutDown();
		debugPanel.shutDown();
		entrance.reset();
		overlays().forEach(overlayManager::remove);
		overlayManager.remove(debugOverlay);
		infoBoxes.removeInfoBoxes();
	}

	/** Every overlay but the debug one, which is only added in developer mode. */
	private List<Overlay> overlays()
	{
		return List.of(activeOverlay, inactiveOverlay, inventoryOverlay, playerOutlineOverlay, teleportNpcOverlay,
			safeguardPanel, teleportDisabledPanel, entranceOverlay, sixHourEntranceOverlay);
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		session.onGameTick();
		computeAccountTypeMetrics();
		if (!location.computeLocationMetrics()) return;
		for (NPC npc : entrance.takeNpcsToRecheck())
		{
			onNpcSpawned(new NpcSpawned(npc));
		}
		entrance.computeEntranceObjectMetrics();
		computeEscapeCrystalMetrics();
		updateCrystal3dState();
		notifications.computeNotificationMetrics();
		infoBoxes.update();
		debugPanel.onGameTick();
		notifications.sendRequestedNotifications();
	}

	void computeAccountTypeMetrics()
	{
		if (account.computeAccountTypeMetrics())
		{
			refreshRegionTargets();
			targets.refreshEntranceIds(account.getAccountType());
		}
	}

	void computeEscapeCrystalMetrics()
	{
		crystal.update();
		notifications.onCrystalUpdated();
	}

	void updateCrystal3dState()
	{
		crystal3d.updateState(crystal.getState());
	}

	@Subscribe
	public void onBeforeRender(BeforeRender event)
	{
		crystal3d.update();
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		teleportNpcTrigger.onClientTick();
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		teleportNpcTrigger.onAnimationChanged(event);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		GameState state = event.getGameState();
		crystal.onGameStateChanged(state);
		if (state != GameState.LOGGED_IN)
		{
			teleportNpc.reset();
			crystal3d.reset();
		}

		boolean newSession = session.onGameStateChanged(state);
		if (newSession || state == GameState.LOGGING_IN || state == GameState.HOPPING)
		{
			notifications.resetCombatTime();
		}

		entrance.onGameStateChanged(state);
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		crystal.onItemContainerChanged(event);
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		entrance.onGameObjectSpawned(event.getGameObject());
		safeguard.onGameObjectSpawned(event.getGameObject());
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		entrance.onGameObjectDespawned(event.getGameObject());
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		entrance.onNpcSpawned(event.getNpc());
		safeguard.onNpcSpawned(event.getNpc());
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		entrance.onNpcDespawned(event.getNpc());
	}

	@Subscribe
	public void onNpcChanged(NpcChanged event)
	{
		entrance.onNpcChanged(event.getNpc());
	}

	@Subscribe
	public void onDecorativeObjectSpawned(DecorativeObjectSpawned event)
	{
		entrance.onDecorativeObjectSpawned(event.getDecorativeObject());
	}

	@Subscribe
	public void onDecorativeObjectDespawned(DecorativeObjectDespawned event)
	{
		entrance.onDecorativeObjectDespawned(event.getDecorativeObject());
	}

	@Subscribe
	public void onWallObjectSpawned(WallObjectSpawned event)
	{
		entrance.onWallObjectSpawned(event.getWallObject());
	}

	@Subscribe
	public void onWallObjectDespawned(WallObjectDespawned event)
	{
		entrance.onWallObjectDespawned(event.getWallObject());
	}

	@Subscribe
	public void onMenuOpened(MenuOpened event)
	{
		menus.onMenuOpened(event);
	}

	@Subscribe(priority = -2)
	public void onPostMenuSort(PostMenuSort event)
	{
		menus.onPostMenuSort();
	}

	@Subscribe
	public void onOverlayMenuClicked(OverlayMenuClicked event)
	{
		menus.onOverlayMenuClicked(event);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		// The crystal watches another plugin's setting, so it hears about every group.
		if (event != null) crystal.onConfigChanged(event.getGroup(), event.getKey());
		if (event != null && !EscapeCrystalNotifyConfig.GROUP.equals(event.getGroup())) return;
		String key = event == null ? null : event.getKey();
		if (key == null)
		{
			sidePanel.refreshNavigation();
			debugPanel.refreshNavigation();
			refreshRegionSettings();
			notifications.refreshNotificationSettings();
			return;
		}
		if (key.startsWith(WarningThresholds.PREFIX))
		{
			sidePanel.refreshThresholds(key);
			return;
		}
		switch (key)
		{
			case "activeWidgetPriority":
			case "activeWidgetLayer":
			case "inactiveWidgetPriority":
			case "inactiveWidgetLayer":
				refreshOnScreenWidgetSettings();
				break;
			case "showSidePanel":
				sidePanel.refreshNavigation();
				break;
			case "showDebugPanel":
				debugPanel.refreshNavigation();
				break;
			case "enableDebugMode":
				debugPanel.refreshNavigation();
				refreshRegionSettings();
				break;
			case "displayBosses":
			case "displayRaids":
			case "displayDungeons":
			case "displayMinigames":
			case "displayTeleportDisabled":
			case "excludeZulrahWithEliteDiary":
			case "includeRegionIds":
			case "excludeRegionIds":
			case "debugEntranceObjects":
			case "debugEntranceNpcs":
				refreshRegionSettings();
				break;
			case "notifyTimeUntilTeleportThreshold":
			case "notificationInactivityTimeFormat":
				notifications.refreshNotificationSettings();
				break;
			default:
				// Other settings are read when used, or account state is refreshed on the next tick.
		}
	}

	@Subscribe
	public void onProfileChanged(ProfileChanged event)
	{
		crystal.onProfileChanged();
		refreshOnScreenWidgetSettings();
		sidePanel.refreshNavigation();
		sidePanel.refreshThresholds(null);
		debugPanel.refreshNavigation();
	}

	private void refreshRegionSettings()
	{
		refreshRegionTargets();
		entrance.refreshDebugEntrances();
	}

	private void refreshRegionTargets()
	{
		targets.refreshRegions(account.getAccountType());
	}

	private synchronized void refreshOnScreenWidgetSettings()
	{
		updateWidgetOverlay(activeOverlay,
			config.activeWidgetPriority().getPriority(), config.activeWidgetLayer().getLayer());
		updateWidgetOverlay(inactiveOverlay,
			config.inactiveWidgetPriority().getPriority(), config.inactiveWidgetLayer().getLayer());
	}

	private void updateWidgetOverlay(Overlay overlay, float priority, OverlayLayer layer)
	{
		if (overlay == null || (overlay.getPriority() == priority && overlay.getLayer() == layer)) return;
		synchronized (overlayManager)
		{
			// RuneLite groups and sorts overlays when they are registered.
			boolean registered = overlayManager.remove(overlay);
			overlay.setPriority(priority);
			overlay.setLayer(layer);
			if (registered) overlayManager.add(overlay);
		}
	}
}
