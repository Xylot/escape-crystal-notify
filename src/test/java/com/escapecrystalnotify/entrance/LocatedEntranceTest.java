package com.escapecrystalnotify.entrance;

import com.escapecrystalnotify.location.regions.EntranceDefinition;
import com.escapecrystalnotify.location.regions.EntranceDirection;
import com.escapecrystalnotify.location.regions.EntrancePlane;
import com.escapecrystalnotify.location.regions.EntranceWarningMode;
import com.escapecrystalnotify.util.Chunks;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * What a located entrance decides on its own: which side of it counts as inside, its floor, whether it has
 * moved or changed, and how it is warned about. Each rule is checked on both sides of its boundary.
 */
public class LocatedEntranceTest
{
	private static final WorldPoint DOOR = new WorldPoint(3200, 3200, 0);

	@Test
	public void eachDirectionCountsOnlyItsOwnSideAsInside()
	{
		assertInside(EntranceDirection.NORTHWARD, false, false, true);
		assertInside(EntranceDirection.SOUTHWARD, true, false, false);
		assertInside(EntranceDirection.EASTWARD, false, false, true);
		assertInside(EntranceDirection.WESTWARD, true, false, false);
	}

	/** An inclusive direction also counts the entrance's own tile as inside, as for a door the player steps into. */
	@Test
	public void anInclusiveDirectionAlsoCountsTheEntrancesTile()
	{
		assertInside(EntranceDirection.NORTHWARD_INCLUSIVE, false, true, true);
		assertInside(EntranceDirection.SOUTHWARD_INCLUSIVE, true, true, false);
		assertInside(EntranceDirection.EASTWARD_INCLUSIVE, false, true, true);
		assertInside(EntranceDirection.WESTWARD_INCLUSIVE, true, true, false);
	}

	@Test
	public void anEntranceWithNoDirectionIsNeverPassed()
	{
		LocatedEntrance entrance = located(EntranceDefinition.object(1), DOOR, 1);
		for (WorldPoint player : new WorldPoint[]{DOOR, DOOR.dx(5), DOOR.dx(-5), DOOR.dy(5), DOOR.dy(-5)})
		{
			assertFalse(String.valueOf(player), entrance.isPlayerPastEntrance(player));
		}
	}

	/** A north or south rule reads only Y, and an east or west rule only X. */
	@Test
	public void eachDirectionReadsOnlyItsOwnAxis()
	{
		LocatedEntrance north = located(EntranceDefinition.object(1).insideWhen(EntranceDirection.NORTHWARD), DOOR, 1);
		assertFalse(north.isPlayerPastEntrance(DOOR.dx(10)));
		assertTrue(north.isPlayerPastEntrance(DOOR.dx(-10).dy(1)));
		LocatedEntrance east = located(EntranceDefinition.object(1).insideWhen(EntranceDirection.EASTWARD), DOOR, 1);
		assertFalse(east.isPlayerPastEntrance(DOOR.dy(10)));
		assertTrue(east.isPlayerPastEntrance(DOOR.dy(-10).dx(1)));
	}

	@Test
	public void theFloorRuleMatchesOnlyItsFloor()
	{
		assertTrue(EntrancePlane.ANY.matchesPlane(0));
		assertTrue(EntrancePlane.ANY.matchesPlane(3));
		assertTrue(EntrancePlane.SECOND_FLOOR.matchesPlane(2));
		assertFalse(EntrancePlane.SECOND_FLOOR.matchesPlane(1));
		assertFalse(EntrancePlane.GROUND.matchesPlane(1));
		assertEquals(Integer.valueOf(2), EntrancePlane.SECOND_FLOOR.getPlaneLevel());
		assertNull(EntrancePlane.ANY.getPlaneLevel());

		LocatedEntrance roof = located(EntranceDefinition.object(1).onPlane(EntrancePlane.SECOND_FLOOR), DOOR, 1);
		assertTrue(roof.matchesPlayerPlane(2));
		assertFalse(roof.matchesPlayerPlane(0));
	}

	@Test
	public void movingToAnotherChunkCountsAsMovedButMovingWithinOneDoesNot()
	{
		WorldPoint[] where = {DOOR};
		LocatedEntrance entrance = new LocatedEntrance(new EntranceTarget(object(1, () -> where[0])),
			EntranceDefinition.object(1), DOOR, 1);
		assertFalse(entrance.hasMoved());
		where[0] = new WorldPoint(3207, 3207, 0);
		assertFalse("Same chunk", entrance.hasMoved());
		where[0] = DOOR.dx(8);
		assertTrue("Next chunk east", entrance.hasMoved());
		where[0] = DOOR.dy(8);
		assertTrue("Next chunk north", entrance.hasMoved());
	}

	@Test
	public void aChangedIdIsNoticed()
	{
		int[] id = {1};
		LocatedEntrance entrance = new LocatedEntrance(new EntranceTarget(object(() -> id[0], () -> DOOR)),
			EntranceDefinition.object(1, 2), DOOR, 1);
		assertFalse(entrance.hasChangedTargetId());
		id[0] = 2;
		assertTrue(entrance.hasChangedTargetId());
	}

	@Test
	public void theChunkRuleAcceptsOnlyItsChunks()
	{
		int chunk = Chunks.id(DOOR);
		assertEquals(((3200 >> 3) << 11) | (3200 >> 3), chunk);
		assertTrue(located(EntranceDefinition.object(1), DOOR, 1).isEntranceInValidChunk());
		assertTrue(located(EntranceDefinition.object(1).chunks(chunk), DOOR, 1).isEntranceInValidChunk());
		assertFalse(located(EntranceDefinition.object(1).chunks(chunk + 1), DOOR, 1).isEntranceInValidChunk());
	}

	@Test
	public void theWarningModeDecidesHighlightAndOrder()
	{
		LocatedEntrance normal = located(EntranceDefinition.object(1), DOOR, 1);
		assertTrue(normal.canHighlight());
		assertTrue(normal.canDeprioritize());
		assertFalse(normal.isPrioritized());

		LocatedEntrance prioritized = located(EntranceDefinition.object(1).prioritized(), DOOR, 1);
		assertTrue(prioritized.canHighlight());
		assertFalse(prioritized.canDeprioritize());
		assertTrue(prioritized.isPrioritized());

		assertFalse(EntranceWarningMode.NONE.canHighlight());
		assertFalse(EntranceWarningMode.NONE.canDeprioritize());
		assertFalse(EntranceWarningMode.DEPRIORITIZED_NO_HIGHLIGHT.canHighlight());
		assertTrue(EntranceWarningMode.DEPRIORITIZED_NO_HIGHLIGHT.canDeprioritize());

		// Where the crystal does not work, its "Enter" option is left alone, logout bug or not.
		LocatedEntrance disabled = located(EntranceDefinition.object(1).crystalDisabled().logoutBug(), DOOR, 1);
		assertFalse(disabled.canDeprioritize());
		assertFalse(disabled.shouldDeprioritizeForLogoutBug());
		assertTrue(located(EntranceDefinition.object(1).logoutBug(), DOOR, 1).shouldDeprioritizeForLogoutBug());
		assertFalse(normal.shouldDeprioritizeForLogoutBug());
	}

	@Test
	public void varbitRulesMustAllMatch()
	{
		Map<Integer, Integer> varbits = new java.util.HashMap<>(Map.of(10, 0, 11, 0));
		Client client = (Client) Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class},
			(proxy, method, args) -> method.getName().equals("getVarbitValue") ? varbits.getOrDefault((Integer) args[0], 0) : null);
		EntranceDefinition definition = EntranceDefinition.object(1).whenVarbit(10, 0).whenVarbit(11, 0);
		assertEquals(Set.of(10, 11), definition.getConstraintVarbitIds());
		assertTrue(VarbitConstraints.matches(client, definition.getVarbitConstraints()));
		varbits.put(11, 1);
		assertFalse(VarbitConstraints.matches(client, definition.getVarbitConstraints()));
		varbits.put(10, 1);
		varbits.put(11, 0);
		assertFalse(VarbitConstraints.matches(client, definition.getVarbitConstraints()));
		assertTrue("No rules", VarbitConstraints.matches(client, null));
		assertEquals(Set.of(), EntranceDefinition.object(1).getConstraintVarbitIds());

		assertEquals(Map.of(10, 1, 11, 0), VarbitConstraints.currentValues(client, Set.of(10, 11)));
		assertEquals(Map.of(), VarbitConstraints.currentValues(client, null));
	}

	@Test
	public void aTargetIsTheObjectOrNpcItWasMadeFrom()
	{
		GameObject door = object(7, () -> DOOR);
		EntranceTarget target = new EntranceTarget(door);
		assertTrue(target.refersTo(door));
		assertFalse(target.refersTo(object(7, () -> DOOR)));
		assertFalse(target.refersTo(null));
		assertTrue(target.sameAs(new EntranceTarget(door)));
		assertFalse(target.sameAs(new EntranceTarget(object(7, () -> DOOR))));
		assertFalse(target.sameAs(null));
		assertNull(target.getNpc());
		assertEquals(7, target.getId());
		assertEquals(DOOR, target.getWorldLocation());
		assertEquals("An object's own height", 0, target.getZ());
	}

	/** A menu entry is the target's own option only when it names that NPC, or is an action on that object's tile. */
	@Test
	public void aMenuEntryMatchesOnlyItsOwnObjectOrNpc()
	{
		net.runelite.api.NPC npc = (net.runelite.api.NPC) Proxy.newProxyInstance(getClass().getClassLoader(),
			new Class<?>[]{net.runelite.api.NPC.class}, (proxy, method, args) -> method.getName().equals("getId") ? 5 : null);
		net.runelite.api.NPC twin = (net.runelite.api.NPC) Proxy.newProxyInstance(getClass().getClassLoader(),
			new Class<?>[]{net.runelite.api.NPC.class}, (proxy, method, args) -> method.getName().equals("getId") ? 5 : null);
		EntranceTarget npcTarget = new EntranceTarget(npc);
		assertTrue(npcTarget.matches(entry(net.runelite.api.MenuAction.NPC_FIRST_OPTION, 0, 0, 0, -1, npc)));
		assertFalse("Another NPC with the same ID", npcTarget.matches(entry(net.runelite.api.MenuAction.NPC_FIRST_OPTION, 5, 0, 0, -1, twin)));
		assertFalse(npcTarget.matches(null));

		net.runelite.api.WorldView top = view(-1);
		GameObject gate = (GameObject) Proxy.newProxyInstance(GameObject.class.getClassLoader(), new Class<?>[]{GameObject.class},
			(proxy, method, args) ->
			{
				switch (method.getName())
				{
					case "getId": return 7;
					case "getWorldView": return top;
					// A two-tile object: its options are on its south-west tile, not its centre.
					case "getSceneMinLocation": return new net.runelite.api.Point(10, 20);
					case "getLocalLocation": return new net.runelite.api.coords.LocalPoint(11 * 128, 20 * 128, -1);
					default: return null;
				}
			});
		EntranceTarget object = new EntranceTarget(gate);
		assertTrue(object.matches(entry(net.runelite.api.MenuAction.GAME_OBJECT_FIRST_OPTION, 7, 10, 20, -1, null)));
		assertTrue(object.matches(entry(net.runelite.api.MenuAction.EXAMINE_OBJECT, 7, 10, 20, -1, null)));
		assertTrue(object.matches(entry(net.runelite.api.MenuAction.WIDGET_TARGET_ON_GAME_OBJECT, 7, 10, 20, -1, null)));
		assertFalse("Its centre tile", object.matches(entry(net.runelite.api.MenuAction.GAME_OBJECT_FIRST_OPTION, 7, 11, 20, -1, null)));
		assertFalse("Another ID", object.matches(entry(net.runelite.api.MenuAction.GAME_OBJECT_FIRST_OPTION, 8, 10, 20, -1, null)));
		assertFalse("Another world view", object.matches(entry(net.runelite.api.MenuAction.GAME_OBJECT_FIRST_OPTION, 7, 10, 20, 3, null)));
		assertFalse("A ground item", object.matches(entry(net.runelite.api.MenuAction.GROUND_ITEM_THIRD_OPTION, 7, 10, 20, -1, null)));
		assertFalse("An NPC option", object.matches(entry(net.runelite.api.MenuAction.NPC_FIRST_OPTION, 7, 10, 20, -1, null)));
	}

	/** A wall or decorative object's options are on its own tile. */
	@Test
	public void aWallObjectsOptionsAreOnItsOwnTile()
	{
		net.runelite.api.WallObject door = (net.runelite.api.WallObject) Proxy.newProxyInstance(getClass().getClassLoader(),
			new Class<?>[]{net.runelite.api.WallObject.class}, (proxy, method, args) ->
			{
				switch (method.getName())
				{
					case "getId": return 9;
					case "getLocalLocation": return new net.runelite.api.coords.LocalPoint(30 * 128 + 64, 40 * 128 + 64, -1);
					default: return null;
				}
			});
		EntranceTarget target = new EntranceTarget(door);
		assertTrue(target.matches(entry(net.runelite.api.MenuAction.GAME_OBJECT_FIRST_OPTION, 9, 30, 40, -1, null)));
		assertFalse(target.matches(entry(net.runelite.api.MenuAction.GAME_OBJECT_FIRST_OPTION, 9, 30, 41, -1, null)));

		net.runelite.api.WallObject unplaced = (net.runelite.api.WallObject) Proxy.newProxyInstance(getClass().getClassLoader(),
			new Class<?>[]{net.runelite.api.WallObject.class}, (proxy, method, args) -> method.getName().equals("getId") ? 9 : null);
		assertFalse("Not in the scene", new EntranceTarget(unplaced).matches(entry(net.runelite.api.MenuAction.GAME_OBJECT_FIRST_OPTION, 9, 0, 0, -1, null)));
	}

	private static net.runelite.api.WorldView view(int id)
	{
		return (net.runelite.api.WorldView) Proxy.newProxyInstance(net.runelite.api.WorldView.class.getClassLoader(),
			new Class<?>[]{net.runelite.api.WorldView.class}, (proxy, method, args) -> method.getName().equals("getId") ? id : null);
	}

	private static net.runelite.api.MenuEntry entry(net.runelite.api.MenuAction type, int identifier, int param0, int param1,
		int worldViewId, net.runelite.api.NPC npc)
	{
		return (net.runelite.api.MenuEntry) Proxy.newProxyInstance(net.runelite.api.MenuEntry.class.getClassLoader(),
			new Class<?>[]{net.runelite.api.MenuEntry.class}, (proxy, method, args) ->
			{
				switch (method.getName())
				{
					case "getType": return type;
					case "getIdentifier": return identifier;
					case "getParam0": return param0;
					case "getParam1": return param1;
					case "getWorldViewId": return worldViewId;
					case "getNpc": return npc;
					default: return null;
				}
			});
	}

	/** Checks a direction on the tile before, on and after the entrance, along its axis. */
	private static void assertInside(EntranceDirection direction, boolean before, boolean on, boolean after)
	{
		LocatedEntrance entrance = located(EntranceDefinition.object(1).insideWhen(direction), DOOR, 1);
		boolean northSouth = direction.name().startsWith("NORTH") || direction.name().startsWith("SOUTH");
		WorldPoint lower = northSouth ? DOOR.dy(-1) : DOOR.dx(-1);
		WorldPoint higher = northSouth ? DOOR.dy(1) : DOOR.dx(1);
		assertEquals(direction + " one tile below", before, entrance.isPlayerPastEntrance(lower));
		assertEquals(direction + " on the tile", on, entrance.isPlayerPastEntrance(DOOR));
		assertEquals(direction + " one tile above", after, entrance.isPlayerPastEntrance(higher));
	}

	private static LocatedEntrance located(EntranceDefinition definition, WorldPoint at, int id)
	{
		return new LocatedEntrance(new EntranceTarget(object(id, () -> at)), definition, at, id);
	}

	private static GameObject object(int id, java.util.function.Supplier<WorldPoint> where)
	{
		return object(() -> id, where);
	}

	private static GameObject object(java.util.function.IntSupplier id, java.util.function.Supplier<WorldPoint> where)
	{
		return (GameObject) Proxy.newProxyInstance(GameObject.class.getClassLoader(), new Class<?>[]{GameObject.class},
			(proxy, method, args) ->
			{
				switch (method.getName())
				{
					case "getId": return id.getAsInt();
					case "getWorldLocation": return where.get();
					case "getZ": return 0;
					case "equals": return proxy == args[0];
					case "hashCode": return System.identityHashCode(proxy);
					default: return null;
				}
			});
	}
}
