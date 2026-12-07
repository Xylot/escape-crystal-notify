package com.escapecrystalnotify.scenario.simulation;

import com.escapecrystalnotify.testing.TestClock;
import com.escapecrystalnotify.testing.Stubs;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Animation;
import net.runelite.api.Client;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GroundObject;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Scene;
import net.runelite.api.WallObject;
import net.runelite.api.WorldType;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

/**
 * The game as both plugin versions see it: one player, the scene around them, varbits, items, idle time, spawned
 * objects and NPCs, and the open menu. Positions are always given on the real map. Inside an instance the fake
 * maps them to instance coordinates and builds the template chunks that {@code WorldPoint.fromLocalInstance}
 * reads, so the plugin has to translate them back just as it does in game.
 */
public final class FakeGame
{
	/** The top-level world view, as RuneLite numbers it. */
	public static final int TOP_VIEW = net.runelite.api.WorldView.TOPLEVEL;
	/** A second world view, such as a boat, for entities the player is not standing in. */
	static final int OTHER_VIEW = 7;
	private static final int SCENE_SIZE = 104;
	private static final int SCENE_CHUNKS = SCENE_SIZE / 8;
	/** Where instances start on the map; region 25700, which no table lists. */
	private static final int INSTANCE_ORIGIN = 6400;

	public enum Kind { GAME_OBJECT, WALL_OBJECT, DECORATIVE_OBJECT, GROUND_OBJECT, NPC }

	/** A spawned object or NPC. Its ID can change, as an NPC's does when it transforms. */
	public final class Entity
	{
		final Kind kind;
		final int index;
		int id;
		WorldPoint real;
		int view;
		final Object proxy;

		private Entity(Kind kind, int index, int id, WorldPoint real, int view)
		{
			this.kind = kind;
			this.index = index;
			this.id = id;
			this.real = real;
			this.view = view;
			this.proxy = createEntityProxy(this);
		}

		@Override
		public String toString()
		{
			return kind + "#" + id + "@" + real.getX() + "," + real.getY() + "," + real.getPlane();
		}
	}

	private WorldPoint player = new WorldPoint(3222, 3218, 0);
	private boolean playerPresent = true;
	private boolean instanced;
	private int rotation;
	private int baseChunkX;
	private int baseChunkY;
	private final Map<Integer, Integer> varbits = new HashMap<>();
	private final Map<Integer, Integer> varps = new HashMap<>();
	private final Map<Integer, Integer> varcInts = new HashMap<>();
	private final Map<Integer, Integer> questStates = new HashMap<>();
	private final EnumSet<WorldType> worldTypes = EnumSet.noneOf(WorldType.class);
	private final Map<Integer, int[]> containers = new HashMap<>();
	private int keyboardIdleTicks;
	private int mouseIdleTicks;
	private int tickCount;
	private int gameCycle;
	private GameState gameState = GameState.LOGGED_IN;
	private int healthScale = -1;
	private int animation = -1;
	private final List<MenuEntry> menu = new ArrayList<>();
	private final Map<MenuEntry, Map<String, Object>> entryProperties = new java.util.IdentityHashMap<>();
	private net.runelite.api.Point mouse = new net.runelite.api.Point(-1, -1);
	private final List<Entity> entities = new ArrayList<>();
	private int nextIndex = 1;
	private int lastScriptArgument;
	/** Receives what the plugin does that only the client sees, such as creating a scene object. */
	private java.util.function.Consumer<String> recorder = line -> { };
	private int nextRuneLiteObject = 1;
	/** What each object the plugin placed in the scene was last set to, by object. */
	private final Map<String, Map<String, Object>> sceneObjects = new java.util.TreeMap<>();

	private final TestClock clock = new TestClock();
	private final Client client;
	private final WorldView topView;
	private final WorldView otherView;
	private final Player localPlayer;
	private final Menu menuApi;

	public FakeGame()
	{
		rebase(player);
		// Both containers exist once logged in, even when empty.
		containers.put(net.runelite.api.gameval.InventoryID.INV, new int[0]);
		containers.put(net.runelite.api.gameval.InventoryID.WORN, new int[0]);
		topView = createWorldView(TOP_VIEW);
		otherView = createWorldView(OTHER_VIEW);
		localPlayer = createPlayer();
		menuApi = Stubs.proxy(Menu.class, "menu", (proxy, method, args) -> handleMenu(method, args));
		client = Stubs.proxy(Client.class, "client", this::handleClient);
	}

	public Client client()
	{
		return client;
	}

	void setRecorder(java.util.function.Consumer<String> recorder)
	{
		this.recorder = recorder;
	}

	/** The canvas the fake camera projects onto; overlays are drawn on an image of this size. */
	public static final int VIEWPORT_WIDTH = 480;
	public static final int VIEWPORT_HEIGHT = 360;

	// ---- State the scenarios change ----

	/** Moves the player on the real map. The scene recentres around them, as it would after a region load. */
	public void movePlayer(WorldPoint real)
	{
		player = real;
		if (!inScene(real)) rebase(real);
	}

	/** Moves the player without recentring the scene, as walking does. */
	public void walkPlayer(WorldPoint real)
	{
		player = real;
	}

	public void recentre()
	{
		rebase(player);
	}

	public void setInstance(boolean instanced, int rotation)
	{
		this.instanced = instanced;
		this.rotation = rotation & 3;
		rebase(player);
	}

	public void setPlayerPresent(boolean present)
	{
		this.playerPresent = present;
	}

	public void setVarbit(int id, int value)
	{
		varbits.put(id, value);
	}

	public void setVarp(int id, int value)
	{
		varps.put(id, value);
	}

	public void setVarcInt(int id, int value)
	{
		varcInts.put(id, value);
	}

	/** Sets a quest's state as the quest script reports it: 2 finished, 1 not started, anything else in progress. */
	public void setQuestState(int questId, int state)
	{
		questStates.put(questId, state);
	}

	public void setWorldTypes(Set<WorldType> types)
	{
		worldTypes.clear();
		worldTypes.addAll(types);
	}

	public void setContainer(int containerId, int... itemIds)
	{
		containers.put(containerId, itemIds.clone());
	}

	public void setIdleTicks(int keyboard, int mouse)
	{
		this.keyboardIdleTicks = keyboard;
		this.mouseIdleTicks = mouse;
	}

	public void addIdleTicks(int ticks)
	{
		keyboardIdleTicks += ticks;
		mouseIdleTicks += ticks;
	}

	public void setGameState(GameState state)
	{
		this.gameState = state;
	}

	public void setHealthScale(int healthScale)
	{
		this.healthScale = healthScale;
	}

	public void setAnimation(int animation)
	{
		this.animation = animation;
	}

	public void setMouse(int x, int y)
	{
		this.mouse = new net.runelite.api.Point(x, y);
	}

	TestClock clock()
	{
		return clock;
	}

	public void advanceTick()
	{
		tickCount++;
		gameCycle += 30;
		clock.advance(java.time.Duration.ofMillis(600));
	}

	/**
	 * Server ticks that pass while the client hears nothing, as while the connection is lost: wall time and client
	 * cycles move on, idle time grows, but the client counts no ticks.
	 */
	public void advanceWithoutTicks(int ticks)
	{
		gameCycle += 30 * ticks;
		addIdleTicks(30 * ticks);
		clock.advance(java.time.Duration.ofMillis(600L * ticks));
	}

	/** One client frame: the game cycle and both idle counters move on together, as in the client. */
	public void advanceClientTick()
	{
		gameCycle++;
		keyboardIdleTicks++;
		mouseIdleTicks++;
		clock.advance(java.time.Duration.ofMillis(20));
	}

	public Entity spawn(Kind kind, int id, WorldPoint real, int view)
	{
		Entity entity = new Entity(kind, nextIndex++, id, real, view);
		entities.add(entity);
		return entity;
	}

	public void remove(Entity entity)
	{
		entities.remove(entity);
	}

	public List<Entity> entities()
	{
		return List.copyOf(entities);
	}

	public Player player()
	{
		return localPlayer;
	}

	public WorldPoint playerPoint()
	{
		return player;
	}

	/** An interface component that answers every call with a harmless value, for drawing item overlays. */
	public static net.runelite.api.widgets.Widget stubWidget(String label)
	{
		return Stubs.deep(net.runelite.api.widgets.Widget.class, label);
	}

	public int containerCount(int containerId, int itemId)
	{
		int count = 0;
		for (int id : containers.getOrDefault(containerId, new int[0])) if (id == itemId) count++;
		return count;
	}

	public ItemContainer container(int containerId)
	{
		return containers.containsKey(containerId) ? createContainer(containerId) : null;
	}

	// ---- The menu ----

	/** Replaces the open menu. The first entry is the bottom one; the last is the left-click option. */
	public void setMenu(List<MenuEntry> entries)
	{
		menu.clear();
		menu.addAll(entries);
	}

	public List<MenuEntry> menu()
	{
		return List.copyOf(menu);
	}

	/** The click handler the plugin gave a menu entry, or null. */
	Object onClick(MenuEntry entry)
	{
		Map<String, Object> properties = entryProperties.get(entry);
		return properties == null ? null : properties.get("onClick");
	}

	public MenuEntry newMenuEntry(String option, String target, MenuAction type, int identifier, Entity npc)
	{
		Map<String, Object> properties = new LinkedHashMap<>();
		if (npc != null) properties.put("npc", npc.proxy);
		MenuEntry entry = Stubs.bean(MenuEntry.class, "entry:" + option, properties);
		entryProperties.put(entry, properties);
		entry.setOption(option).setTarget(target).setType(type).setIdentifier(identifier);
		return entry;
	}

	/** Links a menu entry to an interface component, as the client does for entries on its interfaces. */
	void linkWidget(MenuEntry entry, int componentId)
	{
		entryProperties.get(entry).put("widget", Stubs.proxy(net.runelite.api.widgets.Widget.class, "widget" + componentId,
			(proxy, method, args) ->
			{
				switch (method.getName())
				{
					case "getId": return componentId;
					case "getIndex": return -1;
					default: return Stubs.UNHANDLED;
				}
			}));
	}

	private MenuEntry createMenuEntry(int idx)
	{
		Map<String, Object> properties = new LinkedHashMap<>();
		MenuEntry entry = Stubs.bean(MenuEntry.class, "entry:created", properties);
		entryProperties.put(entry, properties);
		int position = idx < 0 ? menu.size() + 1 + idx : idx;
		menu.add(Math.max(0, Math.min(position, menu.size())), entry);
		return entry;
	}

	private Object handleMenu(Method method, Object[] args)
	{
		switch (method.getName())
		{
			case "createMenuEntry": return createMenuEntry((Integer) args[0]);
			case "getMenuEntries": return menu.toArray(new MenuEntry[0]);
			case "setMenuEntries":
				setMenu(List.of((MenuEntry[]) args[0]));
				return null;
			case "removeMenuEntry":
				menu.remove((MenuEntry) args[0]);
				return null;
			default: return Stubs.UNHANDLED;
		}
	}

	// ---- Coordinates ----

	private void rebase(WorldPoint centre)
	{
		baseChunkX = (centre.getX() >> 3) - SCENE_CHUNKS / 2;
		baseChunkY = (centre.getY() >> 3) - SCENE_CHUNKS / 2;
	}

	private boolean inScene(WorldPoint real)
	{
		int sceneChunkX = (real.getX() >> 3) - baseChunkX;
		int sceneChunkY = (real.getY() >> 3) - baseChunkY;
		return sceneChunkX >= 1 && sceneChunkY >= 1 && sceneChunkX < SCENE_CHUNKS - 1 && sceneChunkY < SCENE_CHUNKS - 1;
	}

	private int baseX()
	{
		return instanced ? INSTANCE_ORIGIN : baseChunkX << 3;
	}

	private int baseY()
	{
		return instanced ? INSTANCE_ORIGIN : baseChunkY << 3;
	}

	/** The point as the client reports it: the real point, or its copy inside the instance. */
	WorldPoint raw(WorldPoint real)
	{
		if (!instanced) return real;
		int sceneChunkX = (real.getX() >> 3) - baseChunkX;
		int sceneChunkY = (real.getY() >> 3) - baseChunkY;
		// fromLocalInstance rotates by (4 - rotation), so rotating by the rotation first undoes it.
		WorldPoint rotated = rotate(real, rotation);
		return new WorldPoint(INSTANCE_ORIGIN + (sceneChunkX << 3) + (rotated.getX() & 7),
			INSTANCE_ORIGIN + (sceneChunkY << 3) + (rotated.getY() & 7), real.getPlane());
	}

	/** The same rotation within a chunk as RuneLite's private {@code WorldPoint.rotate}. */
	private static WorldPoint rotate(WorldPoint point, int rotation)
	{
		int chunkX = point.getX() & ~7;
		int chunkY = point.getY() & ~7;
		int x = point.getX() & 7;
		int y = point.getY() & 7;
		switch (rotation & 3)
		{
			case 1: return new WorldPoint(chunkX + y, chunkY + (7 - x), point.getPlane());
			case 2: return new WorldPoint(chunkX + (7 - x), chunkY + (7 - y), point.getPlane());
			case 3: return new WorldPoint(chunkX + (7 - y), chunkY + x, point.getPlane());
			default: return point;
		}
	}

	LocalPoint local(WorldPoint real, int view)
	{
		WorldPoint raw = raw(real);
		return new LocalPoint(((raw.getX() - baseX()) << 7) + 64, ((raw.getY() - baseY()) << 7) + 64, view);
	}

	private int[][][] templateChunks()
	{
		int[][][] chunks = new int[4][SCENE_CHUNKS][SCENE_CHUNKS];
		for (int z = 0; z < 4; z++)
		{
			for (int x = 0; x < SCENE_CHUNKS; x++)
			{
				for (int y = 0; y < SCENE_CHUNKS; y++)
				{
					chunks[z][x][y] = (z << 24) | ((baseChunkX + x) << 14) | ((baseChunkY + y) << 3) | (rotation << 1);
				}
			}
		}
		return chunks;
	}

	// ---- Proxies ----

	private Object handleClient(Object proxy, Method method, Object[] args)
	{
		switch (method.getName())
		{
			case "getLocalPlayer": return playerPresent ? localPlayer : null;
			case "getWorldView":
				return args.length == 1 && args[0] instanceof Integer && (Integer) args[0] == OTHER_VIEW ? otherView : topView;
			case "getTopLevelWorldView":
			case "findWorldViewFromWorldPoint":
				return topView;
			case "getScene": return topView.getScene();
			case "isInInstancedRegion": return instanced;
			case "getPlane": return player.getPlane();
			case "getBaseX": return baseX();
			case "getBaseY": return baseY();
			case "getVarbitValue":
			case "getServerVarbitValue":
				return varbits.getOrDefault((Integer) args[args.length - 1], 0);
			case "getVarpValue":
			case "getServerVarpValue":
				return args[0] instanceof Integer ? varps.getOrDefault((Integer) args[0], 0) : Stubs.UNHANDLED;
			case "getVarcIntValue": return varcInts.getOrDefault((Integer) args[0], 0);
			case "getWorldType": return EnumSet.copyOf(worldTypes.isEmpty() ? EnumSet.of(WorldType.MEMBERS) : worldTypes);
			case "getItemContainer":
				return container(args[0] instanceof Integer ? (Integer) args[0] : ((net.runelite.api.InventoryID) args[0]).getId());
			case "getKeyboardIdleTicks": return keyboardIdleTicks;
			case "getMouseIdleTicks": return mouseIdleTicks;
			case "getTickCount": return tickCount;
			case "getGameCycle": return gameCycle;
			case "getGameState": return gameState;
			case "getMenu": return menuApi;
			case "getMenuEntries":
			case "createMenuEntry":
			case "setMenuEntries":
				return handleMenu(method, args);
			case "getMouseCanvasPosition": return mouse;
			case "runScript":
				if (args.length > 0 && args[0] instanceof Object[])
				{
					Object[] script = (Object[]) args[0];
					if (script.length > 1 && script[1] instanceof Integer) lastScriptArgument = (Integer) script[1];
				}
				return null;
			case "getIntStack": return new int[]{questStates.getOrDefault(lastScriptArgument, 1), 0, 0, 0};
			case "getStringStack": return new String[]{"", "", "", ""};
			case "loadAnimation": return Stubs.proxy(Animation.class, "animation", (p, m, a) ->
			{
				switch (m.getName())
				{
					case "isMayaAnim": return false;
					case "getNumFrames": return 4;
					case "getFrameLengths": return new int[]{30, 30, 30, 30};
					default: return Stubs.UNHANDLED;
				}
			});
			case "getRealSkillLevel":
			case "getBoostedSkillLevel":
				return 99;
			case "getNpcs": return npcs();
			case "getPlayers": return new ArrayList<>(List.of(localPlayer));
			// A fixed camera behind and above the player, so Perspective puts the scene around them on the canvas.
			case "isGpu": return false;
			case "getCameraX": return local(player, TOP_VIEW).getX();
			case "getCameraY": return local(player, TOP_VIEW).getY() - 1200;
			case "getCameraZ": return -1100;
			// Perspective reads camera angles in 14-bit units: 2048 is 45 degrees.
			case "getCameraPitch": return 2048;
			case "getCameraYaw": return 0;
			case "getScale": return 512;
			case "getViewportXOffset":
			case "getViewportYOffset":
				return 0;
			case "getCanvasWidth":
			case "getViewportWidth":
				return VIEWPORT_WIDTH;
			case "getCanvasHeight":
			case "getViewportHeight":
				return VIEWPORT_HEIGHT;
			case "createRuneLiteObject": return runeLiteObject();
			// One model is enough for the teleport NPC to be built; the stubs stand in for the model itself.
			case "getNpcDefinition": return Stubs.proxy(net.runelite.api.NPCComposition.class, "npc definition", (p, m, a) ->
				m.getName().equals("getModels") ? new int[]{1} : Stubs.UNHANDLED);
			case "isClientThread": return true;
			case "getRealDimensions":
			case "getStretchedDimensions":
				return new java.awt.Dimension(VIEWPORT_WIDTH, VIEWPORT_HEIGHT);
			default: return Stubs.UNHANDLED;
		}
	}

	private List<NPC> npcs()
	{
		List<NPC> npcs = new ArrayList<>();
		for (Entity entity : entities) if (entity.kind == Kind.NPC && entity.view == TOP_VIEW) npcs.add((NPC) entity.proxy);
		return npcs;
	}

	private WorldView createWorldView(int id)
	{
		byte[][][] tileSettings = new byte[4][SCENE_SIZE][SCENE_SIZE];
		int[][][] tileHeights = new int[4][SCENE_SIZE + 1][SCENE_SIZE + 1];
		int extended = net.runelite.api.Constants.EXTENDED_SCENE_SIZE;
		byte[][][] extendedTileSettings = new byte[4][extended][extended];
		int[][][] extendedTileHeights = new int[4][extended + 1][extended + 1];
		Stubs.Handler sceneLike = (proxy, method, args) ->
		{
			switch (method.getName())
			{
				case "getId": return id;
				case "getBaseX": return baseX();
				case "getBaseY": return baseY();
				case "getPlane": return player.getPlane();
				case "isInstance": return instanced;
				case "getInstanceTemplateChunks": return templateChunks();
				case "getSizeX":
				case "getSizeY":
					return SCENE_SIZE;
				case "getTileSettings": return tileSettings;
				case "getTileHeights": return tileHeights;
				case "getExtendedTileSettings": return extendedTileSettings;
				case "getExtendedTileHeights": return extendedTileHeights;
				case "isTopLevel": return id == TOP_VIEW;
				case "contains":
					if (args.length == 1 && args[0] instanceof WorldPoint)
					{
						WorldPoint point = (WorldPoint) args[0];
						return point.getX() >= baseX() && point.getY() >= baseY()
							&& point.getX() < baseX() + SCENE_SIZE && point.getY() < baseY() + SCENE_SIZE;
					}
					return Stubs.UNHANDLED;
				case "npcs": return npcSet(id);
				case "players": return playerSet(id);
				default: return Stubs.UNHANDLED;
			}
		};
		Scene scene = Stubs.proxy(Scene.class, "scene" + id, sceneLike);
		return Stubs.proxy(WorldView.class, "worldView" + id, (proxy, method, args) ->
			method.getName().equals("getScene") ? scene : sceneLike.handle(proxy, method, args));
	}

	private Object npcSet(int view)
	{
		List<NPC> npcs = new ArrayList<>();
		for (Entity entity : entities) if (entity.kind == Kind.NPC && entity.view == view) npcs.add((NPC) entity.proxy);
		return indexedSet(npcs);
	}

	private Object playerSet(int view)
	{
		return indexedSet(view == TOP_VIEW ? List.of(localPlayer) : List.of());
	}

	private static <T> net.runelite.api.IndexedObjectSet<T> indexedSet(List<T> items)
	{
		return new net.runelite.api.IndexedObjectSet<T>()
		{
			@Override
			public T byIndex(int index)
			{
				return index >= 0 && index < items.size() ? items.get(index) : null;
			}

			@Override
			public java.util.Iterator<T> iterator()
			{
				return items.iterator();
			}
		};
	}

	private Player createPlayer()
	{
		return Stubs.proxy(Player.class, "player", (proxy, method, args) ->
		{
			switch (method.getName())
			{
				case "getLocalLocation": return local(player, TOP_VIEW);
				case "getWorldLocation": return raw(player);
				case "getWorldView": return topView;
				case "getHealthScale": return healthScale;
				case "getHealthRatio": return healthScale == -1 ? -1 : healthScale;
				case "getAnimation": return animation;
				case "getName": return "Tester";
				case "getId": return 1;
				case "getCanvasTilePoly":
				case "getConvexHull":
				case "getModel":
					return null;
				default: return Stubs.UNHANDLED;
			}
		});
	}

	private Object createEntityProxy(Entity entity)
	{
		Class<?> type;
		switch (entity.kind)
		{
			case GAME_OBJECT: type = GameObject.class; break;
			case WALL_OBJECT: type = WallObject.class; break;
			case DECORATIVE_OBJECT: type = DecorativeObject.class; break;
			case GROUND_OBJECT: type = GroundObject.class; break;
			default: type = NPC.class;
		}
		return Stubs.proxy(type, entity.toString(), (proxy, method, args) ->
		{
			switch (method.getName())
			{
				case "getId": return entity.id;
				case "getIndex": return entity.index;
				case "getHash": return (long) entity.index;
				case "getName": return "Entity " + entity.id;
				case "getWorldLocation": return raw(entity.real);
				case "getLocalLocation": return local(entity.real, entity.view);
				// Every fake object is one tile, so its south-west tile is its own.
				case "getSceneMinLocation":
				{
					LocalPoint point = local(entity.real, entity.view);
					return new net.runelite.api.Point(point.getSceneX(), point.getSceneY());
				}
				case "getPlane": return entity.real.getPlane();
				case "getWorldView": return entity.view == OTHER_VIEW ? otherView : topView;
				case "getZ": return 0;
				case "getHealthScale":
				case "getHealthRatio":
				case "getAnimation":
					return -1;
				// The entity's tile as the fake camera sees it, so entrance highlights have somewhere to draw.
				case "getConvexHull":
				case "getClickbox":
				case "getCanvasTilePoly":
					return net.runelite.api.Perspective.getCanvasTilePoly(client, local(entity.real, entity.view));
				case "getCanvasTextLocation":
					return net.runelite.api.Perspective.getCanvasTextLocation(client, (java.awt.Graphics2D) args[0],
						local(entity.real, entity.view), (String) args[1], (Integer) args[2]);
				case "getCanvasLocation":
					return net.runelite.api.Perspective.localToCanvas(client, local(entity.real, entity.view), entity.real.getPlane());
				case "getConvexHull2":
				case "getModel":
				case "getRenderable":
				case "getRenderable1":
				case "getRenderable2":
					return null;
				default: return Stubs.UNHANDLED;
			}
		});
	}

	/**
	 * An object the plugin places in the scene itself, such as the 3D crystal or the teleport NPC. Every setter
	 * the plugin calls on it is recorded, so what it shows, where and when is compared.
	 */
	private Object runeLiteObject()
	{
		String name = "object" + nextRuneLiteObject++;
		recorder.accept("created " + name);
		Map<String, Object> properties = new java.util.TreeMap<>();
		sceneObjects.put(name, properties);
		// RuneLiteObject is a class, so it is a Mockito mock rather than an interface proxy.
		return org.mockito.Mockito.mock(net.runelite.api.RuneLiteObject.class, call ->
		{
			String method = call.getMethod().getName();
			Object[] args = call.getArguments();
			if (method.startsWith("set") && args.length > 0)
			{
				properties.put(method.substring(3), args.length == 1 ? args[0] : List.of(args));
				return null;
			}
			if (method.startsWith("get") && properties.containsKey(method.substring(3))) return properties.get(method.substring(3));
			if (method.startsWith("is") && properties.containsKey(method.substring(2))) return properties.get(method.substring(2));
			if (method.equals("toString")) return name;
			Object zero = Stubs.zero(call.getMethod().getReturnType());
			return zero == Stubs.UNHANDLED ? null : zero;
		});
	}

	/**
	 * Each scene object the plugin placed: whether it is shown, its model and animation, and the tile it is on.
	 * Its rotation and height follow the clock (the crystal spins and bobs), so they are left out.
	 */
	public String sceneObjects()
	{
		List<String> objects = new ArrayList<>();
		sceneObjects.forEach((name, properties) ->
		{
			StringBuilder text = new StringBuilder(name);
			for (Map.Entry<String, Object> property : properties.entrySet())
			{
				String key = property.getKey();
				if (key.equals("Orientation") || key.equals("Radius") || key.equals("Z")) continue;
				Object value = property.getValue();
				if (value instanceof List && !((List<?>) value).isEmpty() && ((List<?>) value).get(0) instanceof LocalPoint)
				{
					value = ((List<?>) value).get(0);
				}
				if (value instanceof LocalPoint)
				{
					LocalPoint point = (LocalPoint) value;
					text.append(" tile=").append(point.getSceneX()).append(',').append(point.getSceneY());
					continue;
				}
				text.append(' ').append(key).append('=').append(RecordedValue.describe(value));
			}
			objects.add(text.toString());
		});
		return String.join(" / ", objects);
	}

	private ItemContainer createContainer(int containerId)
	{
		int[] ids = containers.get(containerId);
		return Stubs.proxy(ItemContainer.class, "container" + containerId, (proxy, method, args) ->
		{
			switch (method.getName())
			{
				case "getId": return containerId;
				case "size": return ids.length;
				case "getItems":
				{
					Item[] items = new Item[ids.length];
					for (int i = 0; i < ids.length; i++) items[i] = new Item(ids[i], 1);
					return items;
				}
				case "getItem": return (Integer) args[0] < ids.length ? new Item(ids[(Integer) args[0]], 1) : null;
				case "contains":
					for (int id : ids) if (id == (Integer) args[0]) return true;
					return false;
				case "count":
					if (args.length == 0) return ids.length;
					int count = 0;
					for (int id : ids) if (id == (Integer) args[0]) count++;
					return count;
				case "find":
					for (int i = 0; i < ids.length; i++) if (ids[i] == (Integer) args[0]) return i;
					return -1;
				default: return Stubs.UNHANDLED;
			}
		});
	}
}
