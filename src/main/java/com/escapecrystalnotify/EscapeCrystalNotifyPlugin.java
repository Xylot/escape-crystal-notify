package com.escapecrystalnotify;

import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.infobox.InfoBoxController;
import com.escapecrystalnotify.crystal.overlays.inventory.InventoryOverlay;
import com.escapecrystalnotify.crystal.overlays.model.Crystal3d;
import com.escapecrystalnotify.crystal.overlays.player.PlayerOutlineOverlay;
import com.escapecrystalnotify.crystal.overlays.widget.ActiveCrystalOverlay;
import com.escapecrystalnotify.crystal.overlays.widget.InactiveCrystalOverlay;
import com.escapecrystalnotify.crystal.teleport.TeleportNpc;
import com.escapecrystalnotify.crystal.teleport.TeleportNpcOverlay;
import com.escapecrystalnotify.crystal.teleport.TeleportNpcTrigger;
import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.debug.DebugOverlay;
import com.escapecrystalnotify.debug.panel.DebugPanelController;
import com.escapecrystalnotify.debug.screenshots.DocScreenshotSweep;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.limits.ui.CrystalLimitPanelController;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.entrances.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.entrances.overlays.EntranceOverlay;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.monitors.SelectedRegions;
import com.escapecrystalnotify.location.overlays.TeleportDisabledPanel;
import com.escapecrystalnotify.menu.MenuController;
import com.escapecrystalnotify.notification.NotificationMonitor;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import com.escapecrystalnotify.safeguard.overlays.SafeguardPanel;
import com.google.inject.Provides;
import java.util.List;
import javax.inject.Inject;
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
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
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
	private AreaTable table;
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private DebugMode debugMode;
	@Inject
	private ClientThread clientThread;
	@Inject
	private OverlayManager overlayManager;

	@Inject
	private AccountMonitor account;
	@Inject
	private SessionMonitor session;
	@Inject
	private SelectedRegions selectedRegions;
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
	private CrystalLimits limits;
	@Inject
	private CrystalLimitPanelController limitPanel;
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
	private DebugOverlay debugOverlay;
	@Inject
	private DebugPanelController debugPanel;
	// DELETE BEFORE MERGE: the doc screenshot sweep.
	@Inject
	private DocScreenshotSweep docScreenshots;

	@Provides
	EscapeCrystalNotifyConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(EscapeCrystalNotifyConfig.class);
	}

	@Override
	protected void startUp() throws Exception
	{
		account.watchQuests(table.getAreas().getAreaQuests());
		// RuneLite keeps the plugin's parts while it is switched off, and they heard nothing meanwhile.
		session.startUp();
		location.reset();
		safeguard.reset();
		notifications.reset();
		limitPanel.startUp();
		refreshRegionSettings();
		notifications.refreshNotificationSettings();
		entrance.reset();

		refreshOnScreenWidgetSettings();
		overlays().forEach(overlayManager::add);
		if (debugMode.isDeveloperMode()) overlayManager.add(debugOverlay);
		if (docScreenshots != null) docScreenshots.setOverlays(inventoryOverlay, activeOverlay, inactiveOverlay, playerOutlineOverlay, crystal3d);
		debugPanel.startUp();
		crystal.startUp();
	}

	@Override
	protected void shutDown() throws Exception
	{
		if (docScreenshots != null) clientThread.invoke(docScreenshots::shutDown);
		crystal.shutDown();
		overlays().forEach(overlayManager::remove);
		overlayManager.remove(debugOverlay);
		// The overlays and the tick walk the entrance lists on the client thread, so they are cleared there too.
		clientThread.invoke(() ->
		{
			crystal3d.reset();
			teleportNpc.shutDown();
			entrance.reset();
		});
		limitPanel.shutDown();
		debugPanel.shutDown();
		infoBoxes.removeInfoBoxes();
	}

	/** Every overlay but the debug one, which is only added in developer mode. */
	private List<Overlay> overlays()
	{
		return List.of(activeOverlay, inactiveOverlay, inventoryOverlay, playerOutlineOverlay, teleportNpcOverlay,
			safeguardPanel, teleportDisabledPanel, entranceOverlay);
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (docScreenshots != null) docScreenshots.onGameTick();
		updateAccount();
		if (!location.update()) return;
		// NPCs still standing after a load sent no spawn event, so they are handled as new spawns now.
		entrance.takeNpcsToRecheck().forEach(this::npcSpawned);
		entrance.update();
		crystal.update();
		updateCrystal3dState();
		notifications.update();
		infoBoxes.update();
		debugPanel.onGameTick();
		notifications.sendRequestedNotifications();
	}

	void updateAccount()
	{
		if (account.update())
		{
			refreshSelectedRegions();
		}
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
		// Another account may have logged in, or quests been completed elsewhere.
		if (state == GameState.LOGGED_IN) account.readQuestsSoon();
		crystal.onGameStateChanged(state);
		if (state != GameState.LOGGED_IN)
		{
			teleportNpc.reset();
			crystal3d.reset();
		}

		boolean newSession = session.onGameStateChanged(state);
		notifications.onGameStateChanged(state, newSession);

		entrance.onGameStateChanged(state);
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.QUESTSCROLL) account.readQuestsSoon();
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		crystal.onItemContainerChanged(event);
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		entrance.onObjectSpawned(event.getGameObject());
		safeguard.onGameObjectSpawned(event.getGameObject());
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		entrance.onObjectDespawned(event.getGameObject());
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		npcSpawned(event.getNpc());
	}

	/** Every monitor that hears of an NPC spawning, for real spawns and for NPCs rechecked after a load. */
	private void npcSpawned(NPC npc)
	{
		entrance.onNpcSpawned(npc);
		safeguard.onNpcSpawned(npc);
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
		entrance.onObjectSpawned(event.getDecorativeObject());
	}

	@Subscribe
	public void onDecorativeObjectDespawned(DecorativeObjectDespawned event)
	{
		entrance.onObjectDespawned(event.getDecorativeObject());
	}

	@Subscribe
	public void onWallObjectSpawned(WallObjectSpawned event)
	{
		entrance.onObjectSpawned(event.getWallObject());
	}

	@Subscribe
	public void onWallObjectDespawned(WallObjectDespawned event)
	{
		entrance.onObjectDespawned(event.getWallObject());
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
		// A crystal limit changes with every step of its spinner and only the side panel shows it.
		if (key != null && key.startsWith(CrystalLimits.PREFIX))
		{
			limits.refresh();
			limitPanel.refreshLimits(key);
			return;
		}
		refreshSettings();
	}

	/**
	 * Rebuilds everything the plugin works out from its settings. Each step is cheap and does nothing when its
	 * settings are unchanged, so any change to the plugin's settings runs them all, and a new setting cannot be
	 * missed. Settings read where they are used need nothing here, except the crystal limits, which are read by key
	 * every frame and kept until cleared here. Runs on whichever thread changed the settings, such as the settings
	 * panel's.
	 */
	private void refreshSettings()
	{
		// First, so nothing after reads a limit kept from before the change. Safe on any thread.
		limits.refresh();
		// The toolbar buttons hand their changes to the Swing thread themselves.
		limitPanel.refreshNavigation();
		debugPanel.refreshNavigation();
		// Under the overlay manager's lock.
		refreshOnScreenWidgetSettings();
		// The tick reads these, and walks the entrance lists the debug entrances are refreshed into.
		clientThread.invoke(() ->
		{
			refreshRegionSettings();
			notifications.refreshNotificationSettings();
		});
	}

	@Subscribe
	/** Another settings profile can change every setting at once, so everything worked out from them is rebuilt. */
	public void onProfileChanged(ProfileChanged event)
	{
		crystal.onProfileChanged();
		refreshSettings();
		limitPanel.refreshLimits(null);
	}

	private void refreshRegionSettings()
	{
		refreshSelectedRegions();
		debugMode.refresh();
		entrance.refreshDebugEntrances();
	}

	private void refreshSelectedRegions()
	{
		selectedRegions.refresh(account.getAccountType(), account.getCompletedQuests());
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
