package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.List;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GroundObject;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.WallObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;

/**
 * What a scenario step can do. Each method changes the fake game and sends the events the real client would
 * send for that change, in the order it sends them.
 */
public final class Driver
{
	final Session session;
	final FakeGame game;
	/** Whether the player gave input since the last tick; idle time grows only when they did not. */
	private boolean inputThisTick;

	public Driver(Session session)
	{
		this.session = session;
		this.game = session.game;
	}

	// ---- Time ----

	/** One game tick: 30 client cycles pass, idle time grows unless the player gave input, then GameTick. */
	public void tick()
	{
		game.advanceTick();
		if (inputThisTick) game.setIdleTicks(0, 0);
		else game.addIdleTicks(30);
		inputThisTick = false;
		session.post(new GameTick());
		session.flush();
	}

	public void clientTick()
	{
		game.advanceClientTick();
		session.post(new ClientTick());
		session.post(new BeforeRender());
		session.flush();
	}

	/** The player moves the mouse or presses a key before the next tick. */
	public void input()
	{
		inputThisTick = true;
		game.setIdleTicks(0, 0);
	}

	public void pressKey(int keyCode)
	{
		session.pressKey(keyCode);
	}

	public void releaseKey(int keyCode)
	{
		session.releaseKey(keyCode);
	}

	// ---- Where the player is ----

	/** Teleports or walks into a new area: the scene loads, so every spawned object is gone. */
	public void arrive(WorldPoint point)
	{
		gameState(GameState.LOADING);
		for (FakeGame.Entity entity : game.entities()) game.remove(entity);
		session.named.clear();
		game.movePlayer(point);
		game.recentre();
		gameState(GameState.LOGGED_IN);
	}

	/** Something to spawn as part of a region load. */
	public static final class Spawn
	{
		final String name;
		final FakeGame.Kind kind;
		final int id;
		final WorldPoint point;

		public Spawn(String name, FakeGame.Kind kind, int id, WorldPoint point)
		{
			this.name = name;
			this.kind = kind;
			this.id = id;
			this.point = point;
		}
	}

	/**
	 * Arrives the way the client loads a region: the scene's objects and NPCs spawn while the game state is still
	 * LOADING, before LOGGED_IN, which is when the plugin's reload handling runs.
	 */
	public void arriveLoading(WorldPoint point, List<Spawn> spawns)
	{
		gameState(GameState.LOADING);
		for (FakeGame.Entity entity : game.entities()) game.remove(entity);
		session.named.clear();
		game.movePlayer(point);
		game.recentre();
		for (Spawn spawn : spawns) spawn(spawn.name, spawn.kind, spawn.id, spawn.point, FakeGame.TOP_VIEW);
		gameState(GameState.LOGGED_IN);
	}

	/**
	 * Reloads the region the player is in, as crossing a map boundary does: the client sends the scene's objects
	 * again while LOADING, but NPCs that were already there send nothing, which the reload recheck covers.
	 */
	public void reloadKeepingScene()
	{
		gameState(GameState.LOADING);
		for (FakeGame.Entity entity : game.entities())
		{
			if (entity.kind != FakeGame.Kind.NPC) session.post(spawnedEvent(entity));
		}
		session.flush();
		gameState(GameState.LOGGED_IN);
	}

	/**
	 * Walks to a point near the edge of the loaded scene, which makes the client load a new scene centred on
	 * the player, as walking across the map does. The player may now be in a different region from the one the
	 * plugin saw on the last tick. Objects spawn again while LOADING; NPCs still in view stay and send nothing.
	 */
	public void reloadAround(WorldPoint point)
	{
		game.walkPlayer(point);
		gameState(GameState.LOADING);
		game.recentre();
		for (FakeGame.Entity entity : game.entities())
		{
			if (entity.kind != FakeGame.Kind.NPC) session.post(spawnedEvent(entity));
		}
		session.flush();
		gameState(GameState.LOGGED_IN);
	}

	/**
	 * The connection drops and comes back: CONNECTION_LOST, then LOGGED_IN with no login in between. The
	 * server's clock keeps running for these ticks, but the client receives none of them.
	 */
	public void connectionLost(int missedTicks)
	{
		gameState(GameState.CONNECTION_LOST);
		game.advanceWithoutTicks(missedTicks);
		gameState(GameState.LOGGED_IN);
	}

	/** Moves within the loaded scene; nothing reloads. */
	public void walk(WorldPoint point)
	{
		game.walkPlayer(point);
	}

	/** Enters or leaves an instance; this reloads the scene. */
	public void instance(boolean instanced, int rotation, WorldPoint point)
	{
		gameState(GameState.LOADING);
		for (FakeGame.Entity entity : game.entities()) game.remove(entity);
		session.named.clear();
		game.movePlayer(point);
		game.setInstance(instanced, rotation);
		gameState(GameState.LOGGED_IN);
	}

	public void playerPresent(boolean present)
	{
		game.setPlayerPresent(present);
	}

	// ---- Game state ----

	public void gameState(GameState state)
	{
		game.setGameState(state);
		GameStateChanged event = new GameStateChanged();
		event.setGameState(state);
		session.post(event);
		session.flush();
	}

	public void login()
	{
		gameState(GameState.LOGGING_IN);
		gameState(GameState.LOADING);
		gameState(GameState.LOGGED_IN);
	}

	public void logout()
	{
		gameState(GameState.LOGIN_SCREEN);
	}

	public void hop()
	{
		gameState(GameState.HOPPING);
		gameState(GameState.LOADING);
		gameState(GameState.LOGGED_IN);
	}

	public void varbit(int id, int value)
	{
		game.setVarbit(id, value);
		VarbitChanged event = new VarbitChanged();
		event.setVarbitId(id);
		event.setValue(value);
		session.post(event);
	}

	public void account(Scenario.Account account)
	{
		Scenario.applyAccount(game, account);
		varbit(net.runelite.api.Varbits.ACCOUNT_TYPE, account.varbit);
	}

	public void worldTypes(java.util.Set<net.runelite.api.WorldType> types)
	{
		game.setWorldTypes(types);
	}

	public void questState(int questId, int state)
	{
		game.setQuestState(questId, state);
	}

	// ---- Items ----

	public void inventory(int... itemIds)
	{
		game.setContainer(InventoryID.INV, itemIds);
		session.post(new ItemContainerChanged(InventoryID.INV, game.container(InventoryID.INV)));
	}

	/** The game sends the inventory and worn items as they are, as it does just after logging in. */
	public void containersLoad()
	{
		session.post(new ItemContainerChanged(InventoryID.INV, game.container(InventoryID.INV)));
		session.post(new ItemContainerChanged(InventoryID.WORN, game.container(InventoryID.WORN)));
	}

	public void equipment(int... itemIds)
	{
		game.setContainer(InventoryID.WORN, itemIds);
		session.post(new ItemContainerChanged(InventoryID.WORN, game.container(InventoryID.WORN)));
	}

	/** Sets the crystal's three varbits: whether its inactivity teleport is on, its delay and the ring of life. */
	public void crystalSettings(boolean active, int delayTicks, boolean ringOfLife)
	{
		varbit(net.runelite.api.gameval.VarbitID.TELEPORT_CRYSTAL_AFK_MODE, active ? 1 : 0);
		varbit(net.runelite.api.gameval.VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, delayTicks);
		varbit(net.runelite.api.gameval.VarbitID.TELEPORT_CRYSTAL_ROL, ringOfLife ? 1 : 0);
	}

	// ---- Settings ----

	public void setting(String group, String key, String value)
	{
		String old = session.settings.get(group, key);
		session.settings.put(group, key, value);
		ConfigChanged event = new ConfigChanged();
		event.setGroup(group);
		event.setKey(key);
		event.setOldValue(old);
		event.setNewValue(value);
		session.post(event);
		session.flush();
	}

	/**
	 * Switches to another settings profile, whose values differ from this one's by these settings of the group. As
	 * in RuneLite, every setting changes at once with no change event for each, then the profile change is posted.
	 */
	public void switchProfile(String name, String group, java.util.Map<String, String> differences)
	{
		differences.forEach((key, value) -> session.settings.put(group, key, value));
		switchProfile(name);
	}

	public void profileChanged()
	{
		session.post(new ProfileChanged());
		session.flush();
	}

	// ---- Objects and NPCs ----

	public FakeGame.Entity spawn(String name, FakeGame.Kind kind, int id, WorldPoint point, int view)
	{
		FakeGame.Entity entity = game.spawn(kind, id, point, view);
		session.named.put(name, entity);
		session.post(spawnedEvent(entity));
		session.flush();
		return entity;
	}

	public void despawn(String name)
	{
		FakeGame.Entity entity = session.named.remove(name);
		if (entity == null) throw new IllegalArgumentException("Nothing called " + name + " is spawned");
		game.remove(entity);
		session.post(despawnedEvent(entity));
		session.flush();
	}

	/** The NPC transforms: same NPC, new ID. */
	public void changeNpc(String name, int newId)
	{
		FakeGame.Entity entity = session.named.get(name);
		entity.id = newId;
		session.post(new NpcChanged((NPC) entity.proxy, null));
		session.flush();
	}

	/** Changes an object's ID without an event, as when the game despawns it under a different ID. */
	public void setEntityId(String name, int id)
	{
		session.named.get(name).id = id;
	}

	/** The object or NPC moves without despawning. */
	public void moveEntity(String name, WorldPoint point)
	{
		session.named.get(name).real = point;
	}

	private static Object spawnedEvent(FakeGame.Entity entity)
	{
		switch (entity.kind)
		{
			case GAME_OBJECT:
			{
				GameObjectSpawned event = new GameObjectSpawned();
				event.setGameObject((GameObject) entity.proxy);
				return event;
			}
			case WALL_OBJECT:
			{
				WallObjectSpawned event = new WallObjectSpawned();
				event.setWallObject((WallObject) entity.proxy);
				return event;
			}
			case DECORATIVE_OBJECT:
			{
				DecorativeObjectSpawned event = new DecorativeObjectSpawned();
				event.setDecorativeObject((DecorativeObject) entity.proxy);
				return event;
			}
			case GROUND_OBJECT:
			{
				GroundObjectSpawned event = new GroundObjectSpawned();
				event.setGroundObject((GroundObject) entity.proxy);
				return event;
			}
			default:
				return new NpcSpawned((NPC) entity.proxy);
		}
	}

	private static Object despawnedEvent(FakeGame.Entity entity)
	{
		switch (entity.kind)
		{
			case GAME_OBJECT:
			{
				GameObjectDespawned event = new GameObjectDespawned();
				event.setGameObject((GameObject) entity.proxy);
				return event;
			}
			case WALL_OBJECT:
			{
				WallObjectDespawned event = new WallObjectDespawned();
				event.setWallObject((WallObject) entity.proxy);
				return event;
			}
			case DECORATIVE_OBJECT:
			{
				DecorativeObjectDespawned event = new DecorativeObjectDespawned();
				event.setDecorativeObject((DecorativeObject) entity.proxy);
				return event;
			}
			case GROUND_OBJECT:
			{
				GroundObjectDespawned event = new GroundObjectDespawned();
				event.setGroundObject((GroundObject) entity.proxy);
				return event;
			}
			default:
				return new NpcDespawned((NPC) entity.proxy);
		}
	}

	// ---- Menus and the player ----

	/** RuneLite sorts the menu every frame while it is closed; the last entry is the left-click one. */
	public void hover(Scenario.MenuSpec... entries)
	{
		game.setMenu(build(entries));
		session.post(new PostMenuSort());
		session.flush();
	}

	public void rightClick(Scenario.MenuSpec... entries)
	{
		List<MenuEntry> menu = build(entries);
		game.setMenu(menu);
		MenuOpened event = new MenuOpened();
		event.setMenuEntries(menu.toArray(new MenuEntry[0]));
		session.post(event);
		session.flush();
	}

	/**
	 * Clicks the first menu entry with one of these options, running the click handler the plugin gave it, if any.
	 * Give each name the option has had, so the same step clicks it in both versions.
	 */
	public void click(String... options)
	{
		for (MenuEntry entry : game.menu())
		{
			if (!java.util.Arrays.asList(options).contains(entry.getOption())) continue;
			Object handler = game.onClick(entry);
			if (handler instanceof java.util.function.Consumer)
			{
				@SuppressWarnings("unchecked")
				java.util.function.Consumer<MenuEntry> consumer = (java.util.function.Consumer<MenuEntry>) handler;
				session.run("menuClick", () -> consumer.accept(entry));
				session.flush();
			}
			return;
		}
	}

	/** Switches RuneLite to another settings profile, as the profile panel does. */
	public void switchProfile(String name)
	{
		session.switchProfile(name);
		profileChanged();
	}

	/** Types into the chatbox input the plugin opened most recently and presses enter. */
	public void submitChatbox(String text)
	{
		session.submitChatbox(text);
	}

	/**
	 * Picks an entry from an overlay's own menu, as shift-right-clicking the overlay does: RuneLite sends
	 * OverlayMenuClicked. The overlay's entries are those it set when it last drew.
	 */
	public void clickOverlayMenu(String role, String option)
	{
		for (net.runelite.client.ui.overlay.Overlay overlay : session.overlays)
		{
			if (!Roles.overlay(overlay).equals(role)) continue;
			for (net.runelite.client.ui.overlay.OverlayMenuEntry entry : overlay.getMenuEntries())
			{
				if (!option.equals(entry.getOption())) continue;
				session.post(new net.runelite.client.events.OverlayMenuClicked(entry, overlay));
				session.flush();
				return;
			}
		}
		session.outputs.add("no " + option + " on " + role);
	}

	/** Puts the mouse over the middle of an overlay, as placed when it last drew. */
	public void mouseOver(String role)
	{
		for (net.runelite.client.ui.overlay.Overlay overlay : session.overlays)
		{
			if (!Roles.overlay(overlay).equals(role)) continue;
			java.awt.Rectangle bounds = overlay.getBounds();
			game.setMouse((int) bounds.getCenterX(), (int) bounds.getCenterY());
			return;
		}
	}

	public void animation(int animationId)
	{
		game.setAnimation(animationId);
		AnimationChanged event = new AnimationChanged();
		event.setActor(game.player());
		session.post(event);
		session.flush();
	}

	public void healthBar(boolean showing)
	{
		game.setHealthScale(showing ? 30 : -1);
	}

	public void shutDown()
	{
		session.shutDown();
	}

	public void startUp()
	{
		session.startUp();
	}

	private List<MenuEntry> build(Scenario.MenuSpec... entries)
	{
		List<MenuEntry> menu = new ArrayList<>();
		for (Scenario.MenuSpec spec : entries) menu.add(spec.build(this));
		return menu;
	}
}
