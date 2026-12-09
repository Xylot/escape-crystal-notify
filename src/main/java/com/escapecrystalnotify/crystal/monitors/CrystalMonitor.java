package com.escapecrystalnotify.crystal.monitors;

import com.escapecrystalnotify.debug.DebugMode;
import java.util.function.BiFunction;
import java.util.function.IntSupplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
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
	/**
	 * Game ticks the server starts the teleport after its inactivity count reaches the delay: the smallest measured,
	 * which was 3 to 5. Testing mode can override it.
	 */
	public static final int TELEPORT_LEAD_TICKS = 3;
	/**
	 * Of the lead, the ticks the overlays show 0 before "Tele". The rest of the lead holds the countdown at the
	 * in-game setting when it starts, so a 16-tick delay shows 16, 16, 16, 15 ... 1, 0, Tele.
	 */
	public static final int SHOWN_ZERO_TICKS = 1;

	private final Client client;
	private final ClientThread clientThread;
	private final KeyManager keyManager;
	private final BiFunction<String, String, String> configLookup;
	private final IntSupplier leadTicks;
	private final InventoryMonitor inventoryMonitor;
	private final ActivityMonitor activityMonitor;
	private final MovementMonitor movementMonitor;
	// Written from whichever thread posts the config change, read on the client thread.
	private volatile boolean leftClickTeleportEnabled = true;
	@Getter
	private volatile CrystalState state = CrystalState.INITIAL;

	@Inject
	public CrystalMonitor(Client client, ClientThread clientThread, KeyManager keyManager, ConfigManager configManager,
		DebugMode debugMode)
	{
		this(client, clientThread, keyManager, (group, key) -> configManager.getConfiguration(group, key),
			() -> debugMode.teleportLeadTicksOverride().orElse(TELEPORT_LEAD_TICKS));
	}

	public CrystalMonitor(Client client, ClientThread clientThread, KeyManager keyManager,
		BiFunction<String, String, String> configLookup, IntSupplier leadTicks)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.keyManager = keyManager;
		this.configLookup = configLookup;
		this.leadTicks = leadTicks;
		inventoryMonitor = new InventoryMonitor(client);
		activityMonitor = new ActivityMonitor(client);
		movementMonitor = new MovementMonitor(client);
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
		movementMonitor.update();
		int teleportHoldTicks = movementMonitor.getTeleportHoldTicks();
		int lead = leadTicks.getAsInt();
		state = CrystalState.builder()
			.withPlayer(inventoryMonitor.isWithPlayer())
			.itemsStored(inventoryMonitor.isItemsStored())
			.crystalStored(inventoryMonitor.isCrystalStored())
			.active(client.getVarbitValue(VarbitID.TELEPORT_CRYSTAL_AFK_MODE) == 1)
			.ringOfLifeActive(client.getVarbitValue(VarbitID.TELEPORT_CRYSTAL_ROL) == 1)
			.leftClickTeleportEnabled(leftClickTeleportEnabled)
			.inactivityTicks(inactivityTicks)
			.clientIdleCycles(activityMonitor.getClientIdleCycles())
			.expectedServerInactivityTicks(expectedServerInactivityTicks)
			.moving(movementMonitor.isMoving())
			.teleportHoldTicks(teleportHoldTicks)
			.teleportLeadTicks(lead)
			.expectedTicksUntilTeleport(Math.max(teleportHoldTicks, countdown(inactivityTicks, expectedServerInactivityTicks, lead)))
			.build();
	}

	/** Ticks until the inactivity teleport, lead included; 0 when no delay is set. */
	static int countdown(int inactivityTicks, int expectedServerInactivityTicks, int leadTicks)
	{
		if (inactivityTicks <= 0) return 0;
		return Math.max(0, inactivityTicks + leadTicks - expectedServerInactivityTicks);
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
			movementMonitor.reset();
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
		movementMonitor.reset();
		inventoryMonitor.reset();
		state = CrystalState.INITIAL;
	}
}
