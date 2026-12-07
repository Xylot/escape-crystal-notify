package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.scenario.simulation.FakeGame;
import com.escapecrystalnotify.scenario.simulation.Settings;
import java.util.List;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

/**
 * The player's escape crystal: where it is, whether its inactivity teleport is on, its delay, and whether Menu
 * Entry Swapper leaves a left click teleporting. Immutable; the named crystals cover the common cases.
 */
public final class Crystal
{
	/** Where the crystal is. */
	public enum Location
	{
		/** Not carried at all. */
		NONE(false),
		INVENTORY(true),
		WORN(true),
		/** The game holds the player's items, as some minigames do, and the crystal is among them. */
		STORED(true),
		/** The game holds the player's items, and the crystal is not among them. */
		STORED_WITHOUT_CRYSTAL(false);

		final boolean withPlayer;

		Location(boolean withPlayer)
		{
			this.withPlayer = withPlayer;
		}
	}

	/** The delay used unless a test sets one: long enough that no time-remaining warning comes up in a few ticks. */
	public static final int DEFAULT_DELAY_TICKS = 100;

	public static final Crystal MISSING = new Crystal(Location.NONE, false, true, DEFAULT_DELAY_TICKS);
	public static final Crystal STORED = new Crystal(Location.STORED, false, true, DEFAULT_DELAY_TICKS);
	public static final Crystal STORED_WITHOUT_CRYSTAL = new Crystal(Location.STORED_WITHOUT_CRYSTAL, false, true, DEFAULT_DELAY_TICKS);
	public static final Crystal INACTIVE = new Crystal(Location.INVENTORY, false, true, DEFAULT_DELAY_TICKS);
	public static final Crystal ACTIVE = new Crystal(Location.INVENTORY, true, true, DEFAULT_DELAY_TICKS);
	public static final Crystal ACTIVE_NO_LEFT_CLICK = ACTIVE.leftClick(false);
	public static final Crystal EQUIPPED = new Crystal(Location.WORN, true, true, DEFAULT_DELAY_TICKS);

	/** One crystal in each place it can be. */
	public static final List<Crystal> NAMED = List.of(MISSING, STORED, STORED_WITHOUT_CRYSTAL, INACTIVE, ACTIVE,
		ACTIVE_NO_LEFT_CLICK, EQUIPPED);

	final Location location;
	/** The inactivity teleport varbit is on. */
	final boolean active;
	/** Menu Entry Swapper leaves a left click teleporting. */
	final boolean leftClickTeleport;
	final int delayTicks;

	private Crystal(Location location, boolean active, boolean leftClickTeleport, int delayTicks)
	{
		this.location = location;
		this.active = active;
		this.leftClickTeleport = leftClickTeleport;
		this.delayTicks = delayTicks;
	}

	public static Crystal at(Location location)
	{
		return new Crystal(location, false, true, DEFAULT_DELAY_TICKS);
	}

	public Crystal active(boolean active) { return new Crystal(location, active, leftClickTeleport, delayTicks); }
	public Crystal leftClick(boolean leftClick) { return new Crystal(location, active, leftClick, delayTicks); }
	public Crystal delay(int ticks) { return new Crystal(location, active, leftClickTeleport, ticks); }

	public boolean withPlayer()
	{
		return location.withPlayer;
	}

	void applyTo(FakeGame game, Settings settings)
	{
		switch (location)
		{
			case NONE:
				break;
			case INVENTORY:
				game.setContainer(InventoryID.INV, ItemID.TOB_TELEPORT);
				break;
			case WORN:
				game.setContainer(InventoryID.WORN, ItemID.TOB_TELEPORT);
				break;
			case STORED:
				game.setVarbit(VarbitID.HOLDING_INVENTORY_LOCATION, 1);
				game.setVarbit(VarbitID.HOLDING_INVENTORY_CONTAINS_TELEPORT_CRYSTAL, 1);
				break;
			case STORED_WITHOUT_CRYSTAL:
				game.setVarbit(VarbitID.HOLDING_INVENTORY_LOCATION, 1);
				break;
		}
		game.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, active ? 1 : 0);
		game.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, delayTicks);
		if (!leftClickTeleport) settings.put("menuentryswapper", "item_" + ItemID.TOB_TELEPORT, "1");
	}

	@Override
	public String toString()
	{
		String where = location.name().toLowerCase().replace('_', ' ');
		return "crystal " + where + (active ? " active" : " inactive") + (leftClickTeleport ? "" : " no-left-click")
			+ (delayTicks != DEFAULT_DELAY_TICKS ? " delay " + delayTicks + "t" : "");
	}
}
