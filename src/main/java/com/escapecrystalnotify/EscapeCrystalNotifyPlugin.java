package com.escapecrystalnotify;

import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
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
import com.escapecrystalnotify.entrance.monitors.EntranceMonitor;
import com.escapecrystalnotify.entrance.overlays.EntranceOverlay;
import com.escapecrystalnotify.safeguard.overlays.SixHourEntranceOverlay;
import com.escapecrystalnotify.location.RegionTargets;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.overlays.TeleportDisabledPanel;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.menu.MenuController;
import com.escapecrystalnotify.notification.NotificationMonitor;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import com.escapecrystalnotify.safeguard.overlays.SafeguardPanel;
import com.escapecrystalnotify.entrance.thresholds.WarningThresholds;
import com.escapecrystalnotify.entrance.thresholds.ui.WarningThresholdPanel;
import com.google.inject.Provides;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Named;
import javax.swing.SwingUtilities;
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
import net.runelite.api.gameval.ItemID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.ImageUtil;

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
	private ClientToolbar clientToolbar;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private ItemManager itemManager;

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
	private WarningThresholds thresholds;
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

	private WarningThresholdPanel thresholdPanel;
	private NavigationButton thresholdNavigation;

	@Provides
	EscapeCrystalNotifyConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(EscapeCrystalNotifyConfig.class);
	}

	@Override
	protected void startUp() throws Exception
	{
		setupThresholdPanel();
		entrance.setNearbyBossesListener(this::showNearbyBosses);
		refreshRegionSettings();
		targets.refreshEntranceIds(account.getAccountType());
		notifications.refreshNotificationSettings();
		entrance.reset();

		refreshOnScreenWidgetSettings();
		overlayManager.add(activeOverlay);
		overlayManager.add(inactiveOverlay);
		overlayManager.add(inventoryOverlay);
		overlayManager.add(playerOutlineOverlay);
		overlayManager.add(teleportNpcOverlay);
		overlayManager.add(safeguardPanel);
		overlayManager.add(teleportDisabledPanel);
		overlayManager.add(entranceOverlay);
		overlayManager.add(sixHourEntranceOverlay);
		if (developerMode) overlayManager.add(debugOverlay);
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
		if (thresholdNavigation != null) clientToolbar.removeNavigation(thresholdNavigation);
		thresholdPanel = null;
		thresholdNavigation = null;
		entrance.setNearbyBossesListener(null);
		entrance.reset();
		overlayManager.remove(activeOverlay);
		overlayManager.remove(inactiveOverlay);
		overlayManager.remove(inventoryOverlay);
		overlayManager.remove(playerOutlineOverlay);
		overlayManager.remove(teleportNpcOverlay);
		overlayManager.remove(safeguardPanel);
		overlayManager.remove(teleportDisabledPanel);
		overlayManager.remove(entranceOverlay);
		overlayManager.remove(sixHourEntranceOverlay);
		overlayManager.remove(debugOverlay);
		infoBoxes.removeInfoBoxes();
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		session.onGameTick();
		computeAccountTypeMetrics();
		location.computeLocationMetrics();
		for (NPC npc : entrance.takeNpcsToRecheck())
		{
			onNpcSpawned(new NpcSpawned(npc));
		}
		entrance.computeEntranceObjectMetrics();
		computeEscapeCrystalMetrics();
		updateCrystal3dState();
		notifications.computeNotificationMetrics();
		infoBoxes.update();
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
		CrystalState state = crystal.getState();
		crystal3d.updateState(state.isWithPlayer(), state.isActive(),
			state.getExpectedTicksUntilTeleport(), state.getInactivityTicks());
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
			if (teleportNpc != null) teleportNpc.reset();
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
			SwingUtilities.invokeLater(this::updateThresholdNavigation);
			refreshRegionSettings();
			notifications.refreshNotificationSettings();
			return;
		}
		if (key.startsWith(WarningThresholds.PREFIX))
		{
			refreshThresholdPanel(key);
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
				SwingUtilities.invokeLater(this::updateThresholdNavigation);
				break;
			case "enableDebugMode":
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
		SwingUtilities.invokeLater(this::updateThresholdNavigation);
		refreshThresholdPanel(null);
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

	private void setupThresholdPanel()
	{
		thresholdPanel = new WarningThresholdPanel(thresholds, (id, label) -> itemManager.getImage(id).addTo(label));
		thresholdPanel.setNearbyBosses(entrance.getNearbyBosses());
		WarningThresholdPanel panel = thresholdPanel;
		AsyncBufferedImage crystalIcon = itemManager.getImage(ItemID.TOB_TELEPORT);
		crystalIcon.onLoaded(() -> SwingUtilities.invokeLater(() ->
		{
			if (thresholdPanel != panel) return; // The plugin was stopped or restarted while loading.
			thresholdNavigation = NavigationButton.builder().tooltip("Escape Crystal Notify")
				.icon(ImageUtil.resizeCanvas(ImageUtil.resizeImage(crystalIcon, 16, 16, true), 16, 16))
				.priority(5).panel(panel).build();
			updateThresholdNavigation();
		}));
	}

	private void updateThresholdNavigation()
	{
		if (thresholdNavigation == null) return;
		if (config.showSidePanel())
		{
			clientToolbar.addNavigation(thresholdNavigation);
		}
		else
		{
			clientToolbar.removeNavigation(thresholdNavigation);
		}
	}

	private void refreshThresholdPanel(String key)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (thresholdPanel != null) thresholdPanel.refresh(key);
		});
	}

	private void showNearbyBosses(Set<RegionDefinition> nearby)
	{
		WarningThresholdPanel panel = thresholdPanel;
		if (panel == null) return;
		SwingUtilities.invokeLater(() ->
		{
			if (thresholdPanel == panel) panel.setNearbyBosses(nearby);
		});
	}
}
