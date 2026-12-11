package com.escapecrystalnotify.crystal.monitors;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

/**
 * Tracks whether the player carries an Escape Crystal and whether one was just used up.
 */
@RequiredArgsConstructor
final class InventoryMonitor
{
	private final Client client;
	@Getter
	private boolean withPlayer = true;
	/** True while the game holds the player's items, such as after a death in some areas. */
	@Getter
	private boolean itemsStored;
	/** True while the game holds the player's items and a crystal is among them. */
	@Getter
	private boolean crystalStored;
	private int previousCount = -1;
	private boolean crystalCountDecreased;

	void update()
	{
		itemsStored = itemsStored();
		crystalStored = itemsStored && client.getVarbitValue(VarbitID.HOLDING_INVENTORY_CONTAINS_TELEPORT_CRYSTAL) == 1;
		if (itemsStored)
		{
			// While the game holds the player's items, it reports whether a crystal is among them.
			withPlayer = crystalStored;
			return;
		}
		ItemContainer inventory = client.getItemContainer(InventoryID.INVENTORY);
		ItemContainer equipment = client.getItemContainer(InventoryID.EQUIPMENT);
		if (inventory == null && equipment == null)
		{
			// Neither container has loaded yet, such as just after login, so keep the last known value.
			return;
		}
		int total = count(inventory) + count(equipment);
		withPlayer = total > 0;
		if (previousCount < 0) previousCount = total;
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
		int count = inventory == null && equipment == null ? -1 : count(inventory) + count(equipment);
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
		itemsStored = false;
		crystalStored = false;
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
