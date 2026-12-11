package com.escapecrystalnotify.crystal.monitors;

import com.escapecrystalnotify.CrystalTestSupport;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.EventBus;
import org.junit.Test;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** What the crystal monitor forgets, and keeps, when the game state, the settings profile or the plugin changes. */
public class CrystalResetTest
{
	private int crystals = 1;
	private boolean itemsStored;
	private boolean containersLoaded = true;
	private boolean equipmentLoaded = true;
	private final ItemContainer inventory = answering(ItemContainer.class, (name, args) -> crystals);
	private final ItemContainer equipment = answering(ItemContainer.class, (name, args) -> 0);
	private final Client client = answering(Client.class, (name, args) -> {
		switch (name)
		{
			case "getVarbitValue": return (int) args[0] == VarbitID.HOLDING_INVENTORY_LOCATION && itemsStored ? 1 : 0;
			case "getItemContainer":
				if (!containersLoaded) return null;
				if (args[0] == InventoryID.INVENTORY) return inventory;
				return equipmentLoaded ? equipment : null;
			default: return null;
		}
	});
	private final ClientThread clientThread = new ClientThread()
	{
		@Override
		public void invoke(Runnable runnable)
		{
			runnable.run();
		}
	};
	private final CrystalMonitor crystal;

	public CrystalResetTest() throws Exception
	{
		crystal = new CrystalMonitor(client, clientThread, CrystalTestSupport.createKeyManager(client, new EventBus()),
			(group, key) -> null, () -> CrystalMonitor.TELEPORT_LEAD_TICKS);
		crystal.startUp();
	}

	@Test
	public void onlyStayingLoggedInKeepsAUsedCrystalNotYetReported()
	{
		useCrystal();
		crystal.onGameStateChanged(GameState.LOGGED_IN);
		assertTrue(crystal.pollCrystalCountDecrease());

		for (GameState state : new GameState[]{GameState.LOADING, GameState.LOGIN_SCREEN, GameState.HOPPING})
		{
			useCrystal();
			crystal.onGameStateChanged(state);
			assertFalse(state.name(), crystal.pollCrystalCountDecrease());
		}
	}

	@Test
	public void aProfileChangeForgetsAUsedCrystalNotYetReported()
	{
		useCrystal();
		crystal.onProfileChanged();
		assertFalse(crystal.pollCrystalCountDecrease());
	}

	/** The game takes the player's items into storage, such as on death; giving them back without the crystal is not using it. */
	@Test
	public void storedItemsComingBackWithoutTheCrystalIsNotUsingIt()
	{
		containerChanged();
		itemsStored = true;
		crystals = 0;
		containerChanged();
		itemsStored = false;
		containerChanged();
		assertFalse(crystal.pollCrystalCountDecrease());
	}

	/** A crystal known to be missing is forgotten when the plugin stops, so starting again does not report it missing. */
	@Test
	public void stoppingThePluginForgetsAMissingCrystal()
	{
		crystals = 0;
		crystal.update();
		assertFalse(crystal.getState().isWithPlayer());

		crystal.shutDown();
		crystal.startUp();
		containersLoaded = false;
		crystal.update();
		assertTrue(crystal.getState().isWithPlayer());
	}

	@Test
	public void stoppingThePluginForgetsAUsedCrystalNotYetReported()
	{
		useCrystal();
		crystal.shutDown();
		crystal.startUp();
		assertFalse(crystal.pollCrystalCountDecrease());
	}

	@Test
	public void usingACrystalAfterLoadingOrWithoutEquipmentIsStillDetected()
	{
		crystals = 1;
		crystal.onGameStateChanged(GameState.LOADING);
		crystal.onGameStateChanged(GameState.LOGGED_IN);
		crystal.update();
		crystals = 0;
		containerChanged();
		assertTrue("Baseline seeded on game tick after LOADING", crystal.pollCrystalCountDecrease());

		equipmentLoaded = false;
		crystals = 1;
		containerChanged();
		crystals = 0;
		containerChanged();
		assertTrue("Detected even when equipment container is null", crystal.pollCrystalCountDecrease());
	}

	/** Records one crystal and then none, which reads as the crystal being used. */
	private void useCrystal()
	{
		crystals = 1;
		containerChanged();
		crystals = 0;
		containerChanged();
	}

	private void containerChanged()
	{
		crystal.onItemContainerChanged(new ItemContainerChanged(InventoryID.INVENTORY.getId(), inventory));
	}
}
