package com.escapecrystalnotify.crystal.monitors;

import java.util.function.BiFunction;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.input.KeyManager;

/**
 * Owns the Escape Crystal's status. {@link #update()} runs once per game tick on the client thread and
 * publishes a new {@link CrystalState}. The plugin passes it the game events it needs, like every monitor.
 */
@Singleton
public final class CrystalMonitor
{
	static final String MENU_SWAPPER_GROUP = "menuentryswapper";
	static final String LEFT_CLICK_SWAP_KEY = "item_" + ItemID.TOB_TELEPORT;

	private final Client client;
	private final ClientThread clientThread;
	private final KeyManager keyManager;
	private final BiFunction<String, String, String> configLookup;
	private final InventoryMonitor inventoryMonitor;
	private final ActivityMonitor activityMonitor;
	// Written from whichever thread posts the config change, read on the client thread.
	private volatile boolean leftClickTeleportEnabled = true;
	private volatile CrystalState state = CrystalState.INITIAL;
	// DELETE BEFORE MERGE: only the doc screenshot sweep sets this, to show each crystal state on demand.
	private volatile CrystalState stateOverride;

	@Inject
	public CrystalMonitor(Client client, ClientThread clientThread, KeyManager keyManager, ConfigManager configManager)
	{
		this(client, clientThread, keyManager, (group, key) -> configManager.getConfiguration(group, key));
	}

	public CrystalMonitor(Client client, ClientThread clientThread, KeyManager keyManager,
		BiFunction<String, String, String> configLookup)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.keyManager = keyManager;
		this.configLookup = configLookup;
		inventoryMonitor = new InventoryMonitor(client);
		activityMonitor = new ActivityMonitor(client);
	}

	/** The crystal's status, or the doc screenshot sweep's stand-in while it runs. */
	public CrystalState getState()
	{
		CrystalState override = stateOverride;
		return override != null ? override : state;
	}

	/** DELETE BEFORE MERGE: for the doc screenshot sweep only. Null goes back to the real state. */
	public void setStateOverride(CrystalState override)
	{
		stateOverride = override;
	}

	public void startUp()
	{
		refreshLeftClickTeleport();
		keyManager.registerKeyListener(activityMonitor);
	}

	public void shutDown()
	{
		keyManager.unregisterKeyListener(activityMonitor);
		clientThread.invoke(this::reset);
	}

	public void update()
	{
		inventoryMonitor.update();
		int inactivityTicks = client.getVarbitValue(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY);
		activityMonitor.update();
		int expectedServerInactivityTicks = activityMonitor.getExpectedServerInactivityTicks();
		state = CrystalState.builder()
			.withPlayer(inventoryMonitor.isWithPlayer())
			.active(client.getVarbitValue(VarbitID.TELEPORT_CRYSTAL_AFK_MODE) == 1)
			.ringOfLifeActive(client.getVarbitValue(VarbitID.TELEPORT_CRYSTAL_ROL) == 1)
			.leftClickTeleportEnabled(leftClickTeleportEnabled)
			.inactivityTicks(inactivityTicks)
			.clientIdleCycles(activityMonitor.getClientIdleCycles())
			.expectedServerInactivityTicks(expectedServerInactivityTicks)
			.expectedTicksUntilTeleport(Math.max(0, inactivityTicks - expectedServerInactivityTicks))
			.build();
	}

	public boolean pollCrystalCountDecrease()
	{
		return inventoryMonitor.pollCrystalCountDecrease();
	}

	public void onItemContainerChanged(ItemContainerChanged event)
	{
		inventoryMonitor.onItemContainerChanged(event);
	}

	public void onGameStateChanged(GameState gameState)
	{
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

	/** Called for every settings change, including other plugins', since the left-click swap is Menu Entry Swapper's. */
	public void onConfigChanged(String group, String key)
	{
		if (MENU_SWAPPER_GROUP.equals(group) && LEFT_CLICK_SWAP_KEY.equals(key))
		{
			refreshLeftClickTeleport();
		}
	}

	public void onProfileChanged()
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
		state = CrystalState.INITIAL;
		stateOverride = null;
	}
}
