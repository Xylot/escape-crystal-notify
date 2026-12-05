package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.differential.FakeGame;
import com.escapecrystalnotify.differential.Settings;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

/** Where the player's escape crystal is and how it is set up. */
public enum Crystal
{
	/** Not carried at all. */
	MISSING(false, false, true),
	/** The game holds the player's items, as some minigames do, and the crystal is among them, inactivity teleport off. */
	STORED(true, false, true),
	/** The game holds the player's items, and the crystal is not among them. */
	STORED_WITHOUT_CRYSTAL(false, false, true),
	/** In the inventory, inactivity teleport off. */
	INACTIVE(true, false, true),
	/** In the inventory, inactivity teleport on. */
	ACTIVE(true, true, true),
	/** As {@link #ACTIVE}, with Menu Entry Swapper set so a left click does not teleport. */
	ACTIVE_NO_LEFT_CLICK(true, true, false),
	/** Worn, inactivity teleport on. */
	EQUIPPED(true, true, true);

	final boolean withPlayer;
	final boolean active;
	final boolean leftClickTeleport;

	Crystal(boolean withPlayer, boolean active, boolean leftClickTeleport)
	{
		this.withPlayer = withPlayer;
		this.active = active;
		this.leftClickTeleport = leftClickTeleport;
	}

	void applyTo(FakeGame game, Settings settings)
	{
		switch (this)
		{
			case MISSING:
				break;
			case STORED:
				game.setVarbit(VarbitID.HOLDING_INVENTORY_LOCATION, 1);
				game.setVarbit(VarbitID.HOLDING_INVENTORY_CONTAINS_TELEPORT_CRYSTAL, 1);
				break;
			case STORED_WITHOUT_CRYSTAL:
				game.setVarbit(VarbitID.HOLDING_INVENTORY_LOCATION, 1);
				break;
			case INACTIVE:
				game.setContainer(InventoryID.INV, ItemID.TOB_TELEPORT);
				break;
			case EQUIPPED:
				game.setContainer(InventoryID.WORN, ItemID.TOB_TELEPORT);
				activate(game);
				break;
			case ACTIVE_NO_LEFT_CLICK:
				settings.put("menuentryswapper", "item_" + ItemID.TOB_TELEPORT, "1");
				// fall through
			case ACTIVE:
				game.setContainer(InventoryID.INV, ItemID.TOB_TELEPORT);
				activate(game);
				break;
		}
	}

	/** Inactivity teleport on, with a delay long enough that no time-remaining warning comes up. */
	private static void activate(FakeGame game)
	{
		game.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, 1);
		game.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, 100);
	}
}
