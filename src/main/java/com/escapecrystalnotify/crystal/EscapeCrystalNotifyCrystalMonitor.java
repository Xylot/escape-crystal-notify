package com.escapecrystalnotify.crystal;

import java.util.function.BiFunction;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.input.KeyManager;

/**
 * Owns the Escape Crystal's status. {@link #update()} runs once per game tick on the client thread and
 * publishes a new {@link EscapeCrystalNotifyCrystalState}.
 */
@Singleton
public final class EscapeCrystalNotifyCrystalMonitor
{
	static final String MENU_SWAPPER_GROUP = "menuentryswapper";
	static final String LEFT_CLICK_SWAP_KEY = "item_" + ItemID.TOB_TELEPORT;

	private final Client client;
	private final ClientThread clientThread;
	private final EventBus eventBus;
	private final KeyManager keyManager;
	private final BiFunction<String, String, String> configLookup;
	private final EscapeCrystalNotifyInventoryMonitor inventoryMonitor;
	private final EscapeCrystalNotifyActivityMonitor activityMonitor;
	// Written from whichever thread posts the config change, read on the client thread.
	private volatile boolean leftClickTeleportEnabled = true;
	@Getter
	private volatile EscapeCrystalNotifyCrystalState state = EscapeCrystalNotifyCrystalState.INITIAL;

	@Inject
	public EscapeCrystalNotifyCrystalMonitor(Client client, ClientThread clientThread, EventBus eventBus,
		KeyManager keyManager, ConfigManager configManager)
	{
		this(client, clientThread, eventBus, keyManager, (group, key) -> configManager.getConfiguration(group, key));
	}

	public EscapeCrystalNotifyCrystalMonitor(Client client, ClientThread clientThread, EventBus eventBus,
		KeyManager keyManager, BiFunction<String, String, String> configLookup)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.eventBus = eventBus;
		this.keyManager = keyManager;
		this.configLookup = configLookup;
		inventoryMonitor = new EscapeCrystalNotifyInventoryMonitor(client);
		activityMonitor = new EscapeCrystalNotifyActivityMonitor(client);
	}

	public void startUp()
	{
		refreshLeftClickTeleport();
		eventBus.register(this);
		keyManager.registerKeyListener(activityMonitor);
	}

	public void shutDown()
	{
		keyManager.unregisterKeyListener(activityMonitor);
		eventBus.unregister(this);
		clientThread.invoke(this::reset);
	}

	public void update()
	{
		inventoryMonitor.update();
		int inactivityTicks = client.getVarbitValue(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY);
		activityMonitor.update();
		int expectedServerInactivityTicks = activityMonitor.getExpectedServerInactivityTicks();
		state = EscapeCrystalNotifyCrystalState.builder()
			.withPlayer(inventoryMonitor.isWithPlayer())
			.active(client.getVarbitValue(VarbitID.TELEPORT_CRYSTAL_AFK_MODE) == 1)
			.ringOfLifeActive(client.getVarbitValue(VarbitID.TELEPORT_CRYSTAL_ROL) == 1)
			.leftClickTeleportEnabled(leftClickTeleportEnabled)
			.inactivityTicks(inactivityTicks)
			.clientInactivityTicks(activityMonitor.getClientInactivityTicks())
			.expectedServerInactivityTicks(expectedServerInactivityTicks)
			.expectedTicksUntilTeleport(Math.max(0, inactivityTicks - expectedServerInactivityTicks))
			.build();
	}

	public boolean pollCrystalCountDecrease()
	{
		return inventoryMonitor.pollCrystalCountDecrease();
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		inventoryMonitor.onItemContainerChanged(event);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		GameState gameState = event.getGameState();
		// Region loading keeps the player in the game, so the server's count carries on.
		if (gameState != GameState.LOGGED_IN && gameState != GameState.LOADING)
		{
			activityMonitor.reset();
			inventoryMonitor.reset();
		}
		if (gameState != GameState.LOGGED_IN)
		{
			inventoryMonitor.resetConsumption();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (MENU_SWAPPER_GROUP.equals(event.getGroup()) && LEFT_CLICK_SWAP_KEY.equals(event.getKey()))
		{
			refreshLeftClickTeleport();
		}
	}

	@Subscribe
	public void onProfileChanged(ProfileChanged event)
	{
		refreshLeftClickTeleport();
		clientThread.invoke(inventoryMonitor::resetConsumption);
	}

	private void refreshLeftClickTeleport()
	{
		leftClickTeleportEnabled = configLookup.apply(MENU_SWAPPER_GROUP, LEFT_CLICK_SWAP_KEY) == null;
	}

	private void reset()
	{
		activityMonitor.reset();
		inventoryMonitor.reset();
		state = EscapeCrystalNotifyCrystalState.INITIAL;
	}
}
