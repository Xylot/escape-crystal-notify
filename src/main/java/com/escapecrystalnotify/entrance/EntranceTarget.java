package com.escapecrystalnotify.entrance;

import com.escapecrystalnotify.util.RealMap;
import java.awt.Graphics2D;
import java.awt.Shape;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.TileObject;
import net.runelite.api.WallObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

/** The spawned scene object or NPC an entrance definition matched. Exactly one of the two is set. */
public class EntranceTarget
{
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
