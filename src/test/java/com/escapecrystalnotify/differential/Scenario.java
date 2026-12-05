package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;

/**
 * A named list of steps, each of which changes the game and then records what the plugin knows and did. The
 * same scenario runs against every version; nothing in it refers to plugin classes.
 */
public final class Scenario
{
	/** Account types as the game reports them. */
	public enum Account
	{
		REGULAR(0, false),
		IRONMAN(1, false),
		HARDCORE(3, false),
		GROUP_IRONMAN(4, false),
		GROUP_HARDCORE(5, false),
		HARDCORE_MAIN(0, true);

		final int varbit;
		final boolean hardcoreWorld;

		Account(int varbit, boolean hardcoreWorld)
		{
			this.varbit = varbit;
			this.hardcoreWorld = hardcoreWorld;
		}
	}

	static final class Step
	{
		final String label;
		final Consumer<Driver> action;
		final boolean record;

		Step(String label, Consumer<Driver> action, boolean record)
		{
			this.label = label;
			this.action = action;
			this.record = record;
		}
	}

	final String name;
	final boolean sweep;
	final Settings settings = new Settings();
	boolean developerMode;
	Account account = Account.REGULAR;
	WorldPoint start = new WorldPoint(3222, 3218, 0);
	Snapshots.Detail detail = Snapshots.Detail.FULL;
	final List<Consumer<FakeGame>> setup = new ArrayList<>();
	final List<Step> steps = new ArrayList<>();
	/**
	 * The plugin starts while the player is already logged in, as when it is switched on or updated mid-session,
	 * so it sees no login. Otherwise it starts on the login screen and sees the login.
	 */
	boolean startedWhileLoggedIn;
	/** Changes the session right after start-up; used only by the harness self-test. */
	Consumer<Session> mutation;
	/** For checks that read a version's tables rather than play events: builds the whole trace itself. */
	java.util.function.Function<PluginVersion, Trace> custom;

	private Scenario(String name, boolean sweep)
	{
		this.name = name;
		this.sweep = sweep;
	}

	public static Scenario named(String name)
	{
		return new Scenario(name, false);
	}

	/** A check that reads each version directly, such as its settings, into a one-step trace. */
	static Scenario reading(String name, java.util.function.Function<PluginVersion, java.util.Map<String, String>> read)
	{
		Scenario scenario = new Scenario(name, false);
		scenario.custom = version ->
		{
			Trace trace = new Trace(name, version.name());
			trace.add("read", read.apply(version));
			return trace;
		};
		return scenario;
	}

	static Scenario sweep(String name)
	{
		Scenario scenario = new Scenario(name, true);
		scenario.detail = Snapshots.Detail.STATE;
		return scenario;
	}

	@Override
	public String toString()
	{
		return name;
	}

	// ---- Before the plugin starts ----

	public Scenario account(Account account)
	{
		this.account = account;
		return this;
	}

	public Scenario developerMode()
	{
		this.developerMode = true;
		return this;
	}

	/** A saved plugin setting, before the plugin starts. */
	public Scenario setting(String key, Object value)
	{
		settings.put("escapecrystalnotify", key, String.valueOf(value));
		return this;
	}

	/** A saved setting of another plugin, such as Menu Entry Swapper, before the plugin starts. */
	public Scenario otherSetting(String group, String key, Object value)
	{
		settings.put(group, key, value == null ? null : String.valueOf(value));
		return this;
	}

	public Scenario startAt(int x, int y, int plane)
	{
		this.start = new WorldPoint(x, y, plane);
		return this;
	}

	/** Game state set up before the plugin starts, such as items or varbits. No events are sent. */
	public Scenario before(Consumer<FakeGame> change)
	{
		setup.add(change);
		return this;
	}

	/** Starts the plugin with the player already logged in; see {@link #startedWhileLoggedIn}. */
	public Scenario startedWhileLoggedIn()
	{
		this.startedWhileLoggedIn = true;
		return this;
	}

	public Scenario detail(Snapshots.Detail detail)
	{
		this.detail = detail;
		return this;
	}

	// ---- Steps ----

	public Scenario step(String label, Consumer<Driver> action)
	{
		steps.add(new Step(label, action, true));
		return this;
	}

	/** A step that changes the game without recording, for setting up the next recorded step. */
	public Scenario quietly(String label, Consumer<Driver> action)
	{
		steps.add(new Step(label, action, false));
		return this;
	}

	public Scenario tick()
	{
		return step("tick", Driver::tick);
	}

	public Scenario ticks(int count)
	{
		for (int i = 1; i <= count; i++) step("tick " + i + "/" + count, Driver::tick);
		return this;
	}

	public Scenario arrive(int x, int y, int plane)
	{
		return step("arrive " + x + "," + y + "," + plane, d -> d.arrive(new WorldPoint(x, y, plane))).tick();
	}

	public Scenario walk(int x, int y, int plane)
	{
		return step("walk " + x + "," + y + "," + plane, d ->
		{
			d.walk(new WorldPoint(x, y, plane));
			d.tick();
		});
	}

	public Scenario spawn(String name, FakeGame.Kind kind, int id, int x, int y, int plane)
	{
		return step("spawn " + name + " " + kind + " " + id + " at " + x + "," + y + "," + plane,
			d -> d.spawn(name, kind, id, new WorldPoint(x, y, plane), FakeGame.TOP_VIEW));
	}

	public Scenario despawn(String name)
	{
		return step("despawn " + name, d -> d.despawn(name));
	}

	public Scenario setVarbit(int id, int value)
	{
		return step("varbit " + id + "=" + value, d -> d.varbit(id, value));
	}

	public Scenario change(String key, Object value)
	{
		return step("setting " + key + "=" + value, d -> d.setting("escapecrystalnotify", key, value == null ? null : String.valueOf(value)));
	}

	/** The player hovers a menu whose left-click entry is the last one given, as RuneLite sorts it each frame. */
	public Scenario hover(String label, MenuSpec... entries)
	{
		return step("hover " + label, d -> d.hover(entries));
	}

	/** The player right-clicks, opening the menu. */
	public Scenario rightClick(String label, MenuSpec... entries)
	{
		return step("right-click " + label, d -> d.rightClick(entries));
	}

	/** One menu entry, by option, target, type and identifier; a name targets a spawned NPC. */
	public static final class MenuSpec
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

	/** Sets the varbit and world type the plugin reads the account type from. */
	static void applyAccount(FakeGame game, Account account)
	{
		game.setVarbit(net.runelite.api.Varbits.ACCOUNT_TYPE, account.varbit);
		game.setWorldTypes(account.hardcoreWorld ? EnumSet.of(WorldType.MEMBERS, WorldType.HARDCORE_MAIN) : EnumSet.of(WorldType.MEMBERS));
	}
}
