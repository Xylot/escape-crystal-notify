package com.escapecrystalnotify.crystal;

import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

/**
 * Tracks whether the player carries an Escape Crystal and whether one was just used up.
 */
final class EscapeCrystalNotifyInventoryMonitor
{
	private final Client client;
	@Getter
	private boolean withPlayer = true;
	private int previousCount = -1;
	private boolean crystalCountDecreased;

	EscapeCrystalNotifyInventoryMonitor(Client client)
	{
		this.client = client;
	}

	void update()
	{
		if (itemsStored())
		{
			// While the game holds the player's items, it reports whether a crystal is among them.
			withPlayer = client.getVarbitValue(VarbitID.HOLDING_INVENTORY_CONTAINS_TELEPORT_CRYSTAL) == 1;
			return;
		}
		ItemContainer inventory = client.getItemContainer(InventoryID.INVENTORY);
		ItemContainer equipment = client.getItemContainer(InventoryID.EQUIPMENT);
		if (inventory == null && equipment == null)
		{
			// Neither container has loaded yet, such as just after login, so keep the last known value.
			return;
		}
		withPlayer = count(inventory) + count(equipment) > 0;
	}

	void onItemContainerChanged(ItemContainerChanged event)
	{
		int containerId = event.getContainerId();
		if (containerId != InventoryID.INVENTORY.getId() && containerId != InventoryID.EQUIPMENT.getId()) return;

		if (itemsStored())
		{
			// Moving items into or out of storage is not consumption; start a new baseline afterwards.
			resetConsumption();
			return;
		}

		ItemContainer inventory = client.getItemContainer(InventoryID.INVENTORY);
		ItemContainer equipment = client.getItemContainer(InventoryID.EQUIPMENT);
		int count = inventory == null || equipment == null ? -1 : count(inventory) + count(equipment);
		if (count != previousCount)
		{
			// An increase cancels the recorded decrease when the crystal moves between containers.
			crystalCountDecreased = previousCount >= 0 && count >= 0 && count < previousCount;
		}
		previousCount = count;
	}

	boolean pollCrystalCountDecrease()
	{
		boolean countDecreased = crystalCountDecreased && !itemsStored();
		crystalCountDecreased = false;
		return countDecreased;
	}

	/**
	 * Forgets possession and consumption. Called when leaving the game, so the next account starts fresh.
	 */
	void reset()
	{
		withPlayer = true;
		resetConsumption();
	}

	void resetConsumption()
	{
		previousCount = -1;
		crystalCountDecreased = false;
	}

	private boolean itemsStored()
	{
		return client.getVarbitValue(VarbitID.HOLDING_INVENTORY_LOCATION) != 0;
	}

	private static int count(ItemContainer container)
	{
		return container == null ? 0 : container.count(ItemID.TOB_TELEPORT);
	}
}
