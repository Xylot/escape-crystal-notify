package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.testing.Reflect;
import java.util.HashSet;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.ItemID;
import org.junit.Before;
import org.junit.Test;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The varbits and carried items the area and entrance rules read from the game. */
public class GameReadsTest
{
	private final Set<Integer> inventoryItems = new HashSet<>();
	private final Set<Integer> wornItems = new HashSet<>();
	private boolean containersLoaded = true;
	private final ItemContainer inventory = container(inventoryItems);
	private final ItemContainer equipment = container(wornItems);
	private final GameReads reads = new GameReads();

	@Before
	public void setUp() throws Exception
	{
		Reflect.set(reads, "client", answering(Client.class, (name, args) -> {
			switch (name)
			{
				case "getVarbitValue": return (int) args[0] * 2;
				case "getItemContainer":
					if (!containersLoaded) return null;
					return args[0] == InventoryID.INVENTORY ? inventory : equipment;
				default: return null;
			}
		}));
	}

	@Test
	public void varbitsAreReadFromTheGame()
	{
		assertEquals(14, reads.varbit(7));
	}

	@Test
	public void anItemInTheInventoryOrWornIsCarried()
	{
		assertFalse("Nothing held", reads.carries(ItemID.CATA_TOTEM));

		inventoryItems.add(ItemID.CATA_TOTEM);
		assertTrue("In the inventory", reads.carries(ItemID.CATA_TOTEM));
		assertFalse("Only what is held", reads.carries(ItemID.CATA_TOTEM1));

		inventoryItems.clear();
		wornItems.add(ItemID.CATA_TOTEM);
		assertTrue("Worn", reads.carries(ItemID.CATA_TOTEM));

		wornItems.clear();
		assertFalse("Used up", reads.carries(ItemID.CATA_TOTEM));
	}

	@Test
	public void nothingIsCarriedBeforeTheContainersLoad()
	{
		inventoryItems.add(ItemID.CATA_TOTEM);
		containersLoaded = false;
		assertFalse(reads.carries(ItemID.CATA_TOTEM));
	}

	private static ItemContainer container(Set<Integer> items)
	{
		return answering(ItemContainer.class, (name, args) -> {
			if (name.equals("contains")) return items.contains((int) args[0]);
			throw new AssertionError("Unexpected container call: " + name);
		});
	}
}
