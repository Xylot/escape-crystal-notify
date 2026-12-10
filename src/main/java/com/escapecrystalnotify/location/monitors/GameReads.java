package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.location.areas.LiveReads;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemContainer;

/** The varbits and carried items the area and entrance rules read, straight from the game as they are checked. */
@Singleton
public class GameReads implements LiveReads
{
	@Inject
	private Client client;

	@Override
	public int varbit(int varbitId)
	{
		return client.getVarbitValue(varbitId);
	}

	@Override
	public boolean carries(int itemId)
	{
		return contains(InventoryID.INVENTORY, itemId) || contains(InventoryID.EQUIPMENT, itemId);
	}

	private boolean contains(InventoryID id, int itemId)
	{
		ItemContainer container = client.getItemContainer(id);
		return container != null && container.contains(itemId);
	}
}
