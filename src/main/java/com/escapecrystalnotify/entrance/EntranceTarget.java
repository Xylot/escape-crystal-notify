package com.escapecrystalnotify.entrance;

import com.escapecrystalnotify.util.RealMap;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.util.EnumSet;
import java.util.Set;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.TileObject;
import net.runelite.api.WallObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

/** The spawned scene object or NPC an entrance definition matched. Exactly one of the two is set. */
public class EntranceTarget
{
	/** Menu actions on an object, whose identifier is the object's ID and whose params are its scene tile. */
	private static final Set<MenuAction> OBJECT_ACTIONS = EnumSet.of(MenuAction.GAME_OBJECT_FIRST_OPTION,
		MenuAction.GAME_OBJECT_SECOND_OPTION, MenuAction.GAME_OBJECT_THIRD_OPTION, MenuAction.GAME_OBJECT_FOURTH_OPTION,
		MenuAction.GAME_OBJECT_FIFTH_OPTION, MenuAction.EXAMINE_OBJECT, MenuAction.WIDGET_TARGET_ON_GAME_OBJECT,
		MenuAction.ITEM_USE_ON_GAME_OBJECT);

	/** A game, wall or decorative object. */
	private final TileObject object;
	private final NPC npc;

	public EntranceTarget(TileObject object)
	{
		this.object = object;
		this.npc = null;
	}

	public EntranceTarget(NPC npc)
	{
		this.object = null;
		this.npc = npc;
	}

	/** True when this target is that spawned object or NPC. */
	public boolean refersTo(Object spawned)
	{
		return spawned != null && (spawned == object || spawned == npc);
	}

	/** True when both targets are the same spawned object or NPC. */
	public boolean sameAs(EntranceTarget other)
	{
		return other != null && (refersTo(other.object) || refersTo(other.npc));
	}

	public NPC getNpc()
	{
		return npc;
	}

	/**
	 * True when the menu entry is an option on this object or NPC. An NPC option names its NPC. An object
	 * option has the object's ID and is on its tile in its world view; other entries can share the ID, such as
	 * an item on the ground or another copy of the same object elsewhere, and do not match.
	 */
	public boolean matches(MenuEntry entry)
	{
		if (entry == null) return false;
		if (npc != null) return entry.getNpc() == npc;
		if (!OBJECT_ACTIONS.contains(entry.getType()) || entry.getIdentifier() != object.getId()) return false;
		WorldView view = object.getWorldView();
		if (view != null && entry.getWorldViewId() != view.getId()) return false;
		net.runelite.api.Point tile = sceneTile();
		return tile != null && entry.getParam0() == tile.getX() && entry.getParam1() == tile.getY();
	}

	/** The scene tile the client gives the object's menu options: a game object's south-west tile, else its own. */
	private net.runelite.api.Point sceneTile()
	{
		if (object instanceof GameObject) return ((GameObject) object).getSceneMinLocation();
		LocalPoint local = object.getLocalLocation();
		return local == null ? null : new net.runelite.api.Point(local.getSceneX(), local.getSceneY());
	}

	public int getId()
	{
		return object != null ? object.getId() : npc.getId();
	}

	public WorldView getWorldView()
	{
		return object != null ? object.getWorldView() : npc.getWorldView();
	}

	public LocalPoint getLocalLocation()
	{
		return object != null ? object.getLocalLocation() : npc.getLocalLocation();
	}

	/** Where the target is on the real map; see {@link RealMap#location}. */
	public WorldPoint getWorldLocation()
	{
		return RealMap.location(getWorldView(), object != null ? object.getWorldLocation() : npc.getWorldLocation(),
			getLocalLocation());
	}

	/** The object's ground height, or -1 for NPCs, which are matched by plane instead. */
	public int getZ()
	{
		return object != null ? object.getZ() : -1;
	}

	public Shape getConvexHull()
	{
		try
		{
			if (npc != null) return npc.getConvexHull();
			if (object instanceof GameObject) return ((GameObject) object).getConvexHull();
			if (object instanceof WallObject) return ((WallObject) object).getConvexHull();
			if (object instanceof DecorativeObject) return ((DecorativeObject) object).getConvexHull();
			return null;
		}
		catch (Exception e)
		{
			return null;
		}
	}

	public net.runelite.api.Point getCanvasTextLocation(Graphics2D graphics, String text, int zOffset)
	{
		return object != null ? object.getCanvasTextLocation(graphics, text, zOffset)
			: npc.getCanvasTextLocation(graphics, text, zOffset);
	}
}
