package com.escapecrystalnotify.scenario.simulation;

import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;

/** One menu entry, by option, target, type and identifier; a name targets a spawned NPC. */
public final class MenuSpec
{
	final String option;
	final String target;
	final MenuAction type;
	final int identifier;
	final String npcName;
	/** How the entry finds its scene tile, which the client puts in param0 and param1. */
	private Where where = Where.NONE;
	/** The named object this entry is for, when {@link #where} is NAMED. */
	private String objectName;
	/** The interface component this entry belongs to, or -1 for none. */
	private int widgetId = -1;

	private enum Where
	{
		/** No tile: params stay 0, as for walk, cancel and NPC entries. */
		NONE,
		/** The first spawned object with this entry's ID, in spawn order. */
		FIRST_WITH_ID,
		/** The object spawned under {@link #objectName}. */
		NAMED,
		/** The player's own tile, as for an item on the ground under them. */
		PLAYER
	}

	private MenuSpec(String option, String target, MenuAction type, int identifier, String npcName)
	{
		this.option = option;
		this.target = target;
		this.type = type;
		this.identifier = identifier;
		this.npcName = npcName;
	}

	public static MenuSpec cancel()
	{
		return new MenuSpec("Cancel", "", MenuAction.CANCEL, 0, null);
	}

	public static MenuSpec walkHere()
	{
		return new MenuSpec("Walk here", "", MenuAction.WALK, 0, null);
	}

	/**
	 * An option on an object, at the tile of the first object spawned with that ID, as the client fills in
	 * param0 and param1 with the object's scene tile. Use {@link #objectNamed} when copies share an ID.
	 */
	public static MenuSpec object(String option, int objectId)
	{
		MenuSpec spec = new MenuSpec(option, "<col=ffff>Object", MenuAction.GAME_OBJECT_FIRST_OPTION, objectId, null);
		spec.where = Where.FIRST_WITH_ID;
		return spec;
	}

	/** An option on one particular spawned object, by the name it was spawned under. */
	public static MenuSpec objectNamed(String option, int objectId, String name)
	{
		MenuSpec spec = new MenuSpec(option, "<col=ffff>Object", MenuAction.GAME_OBJECT_FIRST_OPTION, objectId, null);
		spec.where = Where.NAMED;
		spec.objectName = name;
		return spec;
	}

	/** An item on the ground under the player. Its identifier is the item ID, which can equal an object ID. */
	public static MenuSpec groundItem(String option, int itemId)
	{
		MenuSpec spec = new MenuSpec(option, "<col=ff9040>Item", MenuAction.GROUND_ITEM_THIRD_OPTION, itemId, null);
		spec.where = Where.PLAYER;
		return spec;
	}

	/** An option on an interface component, which the entry links to as its widget. */
	public static MenuSpec widget(String option, int componentId)
	{
		MenuSpec spec = new MenuSpec(option, "", MenuAction.CC_OP, 1, null);
		spec.widgetId = componentId;
		return spec;
	}

	public static MenuSpec npc(String option, String npcName, int npcId)
	{
		return new MenuSpec(option, "<col=ffff00>Npc", MenuAction.NPC_FIRST_OPTION, npcId, npcName);
	}

	public static MenuSpec widget(String option)
	{
		return new MenuSpec(option, "", MenuAction.CC_OP, 1, null);
	}

	MenuEntry build(Driver driver)
	{
		MenuEntry entry = driver.game.newMenuEntry(option, target, type, identifier,
			npcName == null ? null : driver.session.named.get(npcName));
		// The client gives an object or ground item option its scene tile and world view.
		FakeGame.Entity entity = entity(driver);
		if (entity != null)
		{
			net.runelite.api.coords.LocalPoint tile = driver.game.local(entity.real, entity.view);
			entry.setParam0(tile.getSceneX()).setParam1(tile.getSceneY()).setWorldViewId(entity.view);
		}
		else if (where == Where.PLAYER)
		{
			net.runelite.api.coords.LocalPoint tile = driver.game.local(driver.game.playerPoint(), FakeGame.TOP_VIEW);
			entry.setParam0(tile.getSceneX()).setParam1(tile.getSceneY()).setWorldViewId(FakeGame.TOP_VIEW);
		}
		if (widgetId != -1)
		{
			driver.game.linkWidget(entry, widgetId);
			entry.setParam1(widgetId);
		}
		return entry;
	}

	/** The object this entry is an option on, or null for an entry on no object. */
	private FakeGame.Entity entity(Driver driver)
	{
		switch (where)
		{
			case FIRST_WITH_ID:
				for (FakeGame.Entity entity : driver.game.entities())
				{
					if (entity.kind != FakeGame.Kind.NPC && entity.id == identifier) return entity;
				}
				return null;
			case NAMED:
			{
				FakeGame.Entity entity = driver.session.named.get(objectName);
				if (entity == null) throw new IllegalArgumentException("Nothing called " + objectName + " is spawned");
				return entity;
			}
			default:
				return null;
		}
	}
}
