package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.scenario.simulation.Driver;
import com.escapecrystalnotify.scenario.simulation.FakeGame;
import com.escapecrystalnotify.scenario.simulation.Session;
import com.escapecrystalnotify.scenario.simulation.Settings;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.scenario.simulation.MenuSpec;
import com.escapecrystalnotify.location.AreaTable;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.runelite.api.MenuEntry;
import net.runelite.api.Quest;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.WidgetItemOverlay;
import net.runelite.client.ui.overlay.infobox.InfoBox;

/**
 * The plugin running in the simulated RuneLite client, driven by high-level events: arriving somewhere,
 * walking from one place to another over some ticks, logging in, fighting. Each event sends what the real client
 * would, through the harness's {@link Driver}. Everything the plugin notifies is kept, with the tick it came on.
 * An exception thrown by the plugin fails the event that caused it.
 */
public final class Game implements AutoCloseable
{
	/** Past this many tiles from where the scene was last loaded, walking loads a new scene, as in game. */
	private static final int SCENE_RELOAD_DISTANCE = 40;

	/** One notification, and the tick it was sent on, counted from the start. */
	public static final class Sent
	{
		public final int tick;
		public final Notice notice;
		/** The message as sent. */
		public final String message;

		Sent(int tick, Notice notice, String message)
		{
			this.tick = tick;
			this.notice = notice;
			this.message = message;
		}

		@Override
		public String toString()
		{
			return notice + "@" + tick;
		}
	}

	private final FakeGame fake;
	private final Session session;
	private final Driver driver;
	private final List<Sent> sent = new ArrayList<>();
	private final String description;
	private int tick;
	private WorldPoint sceneCentre;
	private boolean loggedIn;

	private Game(FakeGame fake, Session session, String description)
	{
		this.fake = fake;
		this.session = session;
		this.driver = new Driver(session);
		this.description = description;
	}

	/** Starts the plugin on the login screen, with the player standing {@link Places#NOWHERE}, on the supported areas. */
	public static Game start(Player player, Config config) throws Exception
	{
		return start(player, config, null);
	}

	/** As above, on this area table instead, or the supported areas when it is null. */
	public static Game start(Player player, Config config, AreaTable table) throws Exception
	{
		FakeGame fake = new FakeGame();
		fake.movePlayer(Places.NOWHERE.point);
		fake.recentre();
		Settings settings = new Settings();
		player.applyTo(fake, settings);
		config.applyTo(settings);
		Session session = new Session(fake, settings, config.developerMode,
			binder -> { if (table != null) binder.bind(AreaTable.class).toInstance(table); });
		Game game = new Game(fake, session, player + " | " + config);
		game.sceneCentre = Places.NOWHERE.point;
		game.check("start-up");
		return game;
	}

	// ---- Events ----

	/** Logs in where the player stands. */
	public Game login()
	{
		act("log in", () ->
		{
			driver.login();
			driver.containersLoad();
		});
		loggedIn = true;
		return this;
	}

	public Game reconnectAfter(int missedTicks)
	{
		act("connection lost and restored", () -> driver.connectionLost(missedTicks));
		return this;
	}

	public Game reloadAt(WorldPoint point)
	{
		act("map rebuild after walking", () -> driver.reloadAround(point));
		sceneCentre = point;
		return this;
	}

	public Game logout()
	{
		act("log out", driver::logout);
		loggedIn = false;
		return this;
	}

	/**
	 * Starts afresh at the place: logs out if logged in, stands there, and logs in, so the plugin sees the
	 * player arrive with nothing carried over from where they were.
	 */
	public Game loginAt(Place place)
	{
		if (loggedIn) logout();
		fake.movePlayer(place.point);
		fake.setInstance(place.instanced, 0);
		sceneCentre = place.point;
		return login();
	}

	/** Teleports there, or enters it as an instance: the scene loads around the player. */
	public Game teleportTo(Place place)
	{
		act("arrive at " + place, () ->
		{
			if (place.instanced) driver.instance(true, 0, place.point);
			else driver.arrive(place.point);
		});
		sceneCentre = place.point;
		return this;
	}

	/**
	 * Walks in a straight line to the place over this many ticks, one step per tick, loading a new scene when the
	 * walk leaves the loaded one, as crossing the map does.
	 */
	public Game walkTo(Place place, int ticks)
	{
		WorldPoint from = fake.playerPoint();
		for (int step = 1; step <= ticks; step++)
		{
			WorldPoint at = new WorldPoint(
				from.getX() + (place.point.getX() - from.getX()) * step / ticks,
				from.getY() + (place.point.getY() - from.getY()) * step / ticks,
				place.point.getPlane());
			boolean reload = Math.abs(at.getX() - sceneCentre.getX()) > SCENE_RELOAD_DISTANCE
				|| Math.abs(at.getY() - sceneCentre.getY()) > SCENE_RELOAD_DISTANCE;
			act("walk to " + at, () ->
			{
				if (reload) driver.reloadAround(at);
				else driver.walk(at);
			});
			if (reload) sceneCentre = at;
			tick();
		}
		return this;
	}

	public Game tick()
	{
		tick++;
		act("tick " + tick, driver::tick);
		return this;
	}

	public Game ticks(int count)
	{
		for (int i = 0; i < count; i++) tick();
		return this;
	}

	/** Logs in afresh at the place and waits; returns what was sent, as "notice@tick" counting the arrival as 1. */
	public List<String> arriveAndWait(Place place, int ticks)
	{
		loginAt(place);
		int arrival = tick;
		ticks(ticks);
		return since(arrival);
	}

	/** The player moves the mouse or presses a key before the next tick. */
	public Game input()
	{
		driver.input();
		return this;
	}

	/** Hops to another world where the player stands. */
	public Game hop()
	{
		act("hop", driver::hop);
		return this;
	}

	/** Switches the plugin off and on again. */
	public Game restartPlugin()
	{
		act("shut down", driver::shutDown);
		act("start up", driver::startUp);
		return this;
	}

	/** The player's health bar shows, as it does in combat. */
	public Game fight()
	{
		fake.setHealthScale(30);
		return this;
	}

	public Game stopFighting()
	{
		fake.setHealthScale(-1);
		return this;
	}

	/** Changes a setting while the plugin runs, as the settings panel does. */
	public Game change(String key, Object value)
	{
		act("set " + key + " to " + value, () -> driver.setting(EscapeCrystalNotifyConfig.GROUP, key, Config.saved(value)));
		return this;
	}

	/**
	 * Gives the player this crystal instead, as the game would: the item moving between the inventory, the worn
	 * items and the game's holding, its varbits changing, and Menu Entry Swapper's left click.
	 */
	public Game crystal(Crystal crystal)
	{
		act("crystal becomes " + crystal, () ->
		{
			boolean stored = crystal.location == Crystal.Location.STORED || crystal.location == Crystal.Location.STORED_WITHOUT_CRYSTAL;
			driver.varbit(VarbitID.HOLDING_INVENTORY_LOCATION, stored ? 1 : 0);
			driver.varbit(VarbitID.HOLDING_INVENTORY_CONTAINS_TELEPORT_CRYSTAL, crystal.location == Crystal.Location.STORED ? 1 : 0);
			if (crystal.location == Crystal.Location.INVENTORY) driver.inventory(ItemID.TOB_TELEPORT);
			else driver.inventory();
			if (crystal.location == Crystal.Location.WORN) driver.equipment(ItemID.TOB_TELEPORT);
			else driver.equipment();
			driver.varbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, crystal.active ? 1 : 0);
			driver.varbit(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, crystal.delayTicks);
			driver.setting("menuentryswapper", "item_" + ItemID.TOB_TELEPORT, crystal.leftClickTeleport ? null : "1");
		});
		return this;
	}

	/** The player puts this item in their inventory, beside what is already there. */
	public Game pickUp(int itemId)
	{
		act("pick up item " + itemId, () -> driver.addToInventory(itemId));
		return this;
	}

	/** The item leaves the player's inventory, such as when it is used up. */
	public Game drop(int itemId)
	{
		act("drop item " + itemId, () -> driver.removeFromInventory(itemId));
		return this;
	}

	/** A varbit changes, as the server sends it. */
	public Game varbit(int id, int value)
	{
		act("varbit " + id + " = " + value, () -> driver.varbit(id, value));
		return this;
	}

	/** The quest becomes finished, and its completion scroll opens, as in game. */
	public Game finish(Quest quest)
	{
		act("finish " + quest, () ->
		{
			driver.questState(quest.getId(), 2);
			net.runelite.api.events.WidgetLoaded scroll = new net.runelite.api.events.WidgetLoaded();
			scroll.setGroupId(net.runelite.api.gameval.InterfaceID.QUESTSCROLL);
			session.post(scroll);
		});
		return this;
	}

	/** Hops to a world of these types. */
	public Game world(Set<WorldType> types)
	{
		act("world " + types, () -> driver.worldTypes(types));
		return this;
	}

	/** An object or NPC appears at this point. */
	public Game spawn(String name, FakeGame.Kind kind, int id, WorldPoint point)
	{
		act("spawn " + name, () -> driver.spawn(name, kind, id, point, FakeGame.TOP_VIEW));
		return this;
	}

	public Game despawn(String name)
	{
		act("despawn " + name, () -> driver.despawn(name));
		return this;
	}

	/** The NPC transforms into another, keeping its place, as some entrances do. */
	public Game changeNpc(String name, int newId)
	{
		act("change " + name + " to " + newId, () -> driver.changeNpc(name, newId));
		return this;
	}

	/**
	 * The scene loads again around the player, as on a map rebuild: objects are sent again, but NPCs still standing
	 * send nothing.
	 */
	public Game reloadScene()
	{
		act("reload the scene", driver::reloadKeepingScene);
		return this;
	}

	/** The player starts an animation, such as {@code AnimationID.HUMAN_CASTTELEPORT}. */
	public Game animation(int animationId)
	{
		act("animation " + animationId, () -> driver.animation(animationId));
		return this;
	}

	/** One client frame passes, between game ticks. */
	public Game frame()
	{
		act("frame", driver::clientTick);
		return this;
	}

	/** Logs out, and logs in where the player stands on another account. */
	public Game switchAccount(Account account)
	{
		if (loggedIn) logout();
		account.applyTo(fake);
		return login();
	}

	/** Switches to another settings profile, whose settings differ from this one's by these. */
	public Game switchProfile(String name, Map<String, Object> differences)
	{
		Map<String, String> saved = new TreeMap<>();
		differences.forEach((key, value) -> saved.put(key, Config.saved(value)));
		act("switch to profile " + name, () -> driver.switchProfile(name, EscapeCrystalNotifyConfig.GROUP, saved));
		return this;
	}

	/** The scene objects the plugin placed, such as the teleport NPC, as {@link FakeGame#sceneObjects} lists them. */
	public String sceneObjects()
	{
		return fake.sceneObjects();
	}

	/** Draws one frame of the named overlay, such as "TeleportNpcOverlay", and says whether it drew anything. */
	public boolean drew(String overlayName)
	{
		act("frame", driver::clientTick);
		Overlay overlay = session.overlays().stream().filter(o -> o.getClass().getSimpleName().equals(overlayName))
			.findFirst().orElseThrow(() -> new IllegalStateException("No " + overlayName + " is registered"));
		BufferedImage canvas = new BufferedImage(FakeGame.VIEWPORT_WIDTH, FakeGame.VIEWPORT_HEIGHT, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = canvas.createGraphics();
		try
		{
			overlay.render(graphics);
		}
		finally
		{
			graphics.dispose();
		}
		check("draw " + overlayName);
		for (int pixel : ((java.awt.image.DataBufferInt) canvas.getRaster().getDataBuffer()).getData())
		{
			if ((pixel >>> 24) != 0) return true;
		}
		return false;
	}

	/**
	 * Draws the entrance overlay once and says what it filled each spawned object or NPC with: the colour at the
	 * middle of its tile, as eight hex digits. One the overlay left alone is absent; one off screen fails, as the
	 * overlay could not have drawn it.
	 */
	public Map<String, String> entranceHighlights()
	{
		act("frame", driver::clientTick);
		Overlay overlay = session.overlays().stream().filter(o -> o.getClass().getSimpleName().equals("EntranceOverlay"))
			.findFirst().orElseThrow(() -> new IllegalStateException("No entrance overlay is registered"));
		BufferedImage canvas = new BufferedImage(FakeGame.VIEWPORT_WIDTH, FakeGame.VIEWPORT_HEIGHT, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = canvas.createGraphics();
		try
		{
			overlay.render(graphics);
		}
		finally
		{
			graphics.dispose();
		}
		check("draw EntranceOverlay");
		Map<String, String> filled = new TreeMap<>();
		for (String name : session.entityNames())
		{
			Object entity = session.entity(name);
			java.awt.Shape tile = entity instanceof net.runelite.api.Actor ? ((net.runelite.api.Actor) entity).getCanvasTilePoly()
				: ((net.runelite.api.TileObject) entity).getCanvasTilePoly();
			Rectangle bounds = tile == null ? null : tile.getBounds();
			int x = bounds == null ? -1 : bounds.x + bounds.width / 2, y = bounds == null ? -1 : bounds.y + bounds.height / 2;
			if (x < 0 || y < 0 || x >= canvas.getWidth() || y >= canvas.getHeight())
			{
				throw new IllegalStateException(name + " is off screen; spawn it nearer the player");
			}
			int pixel = canvas.getRGB(x, y);
			if ((pixel >>> 24) != 0) filled.put(name, String.format("%08x", pixel));
		}
		return filled;
	}

	/** Hovers over a menu with these entries, bottom first; returns the menu as the plugin leaves it, top first. */
	public List<String> hover(MenuSpec... entries)
	{
		act("hover", () -> driver.hover(entries));
		return menu();
	}

	/** Right-clicks with these entries, bottom first; returns the menu as the plugin leaves it, top first. */
	public List<String> rightClick(MenuSpec... entries)
	{
		act("right-click", () -> driver.rightClick(entries));
		return menu();
	}

	/** The open menu, top first, each entry as its option, with its target when it has one. */
	public List<String> menu()
	{
		List<String> options = new ArrayList<>();
		for (MenuEntry entry : fake.menu())
		{
			String target = entry.getTarget() == null || entry.getTarget().isEmpty() ? "" : " " + entry.getTarget();
			options.add(0, entry.getOption() + target);
		}
		return options;
	}

	// ---- What is shown ----

	/**
	 * Draws one frame and says what each display shows, by name: whether it drew anything, and what. The info box
	 * reads "shown: text" or "hidden". A panel reads its lines. The inventory reads the colour drawn in the
	 * crystal's slot, and the player outline the colour it outlined in, so a test tells which display drew by
	 * giving each its own colour. The entrance overlay and ground circle read every colour they drew. The 3D
	 * crystal reads whether its scene object is shown. A display that drew nothing is absent.
	 */
	public Map<String, String> displays()
	{
		act("frame", driver::clientTick);
		Map<String, String> shown = new TreeMap<>();
		for (InfoBox box : session.infoBoxes())
		{
			if (box.render()) shown.put("InfoBox", box.getText());
		}
		BufferedImage canvas = new BufferedImage(FakeGame.VIEWPORT_WIDTH, FakeGame.VIEWPORT_HEIGHT, BufferedImage.TYPE_INT_ARGB);
		for (Overlay overlay : session.overlays())
		{
			String name = overlay.getClass().getSimpleName();
			java.util.Arrays.fill(((java.awt.image.DataBufferInt) canvas.getRaster().getDataBuffer()).getData(), 0);
			session.outlines().clear();
			Graphics2D graphics = canvas.createGraphics();
			Dimension size;
			try
			{
				if (overlay instanceof WidgetItemOverlay)
				{
					drawCrystalSlot((WidgetItemOverlay) overlay, graphics);
					size = null;
				}
				else size = overlay.render(graphics);
			}
			finally
			{
				graphics.dispose();
			}
			check("draw " + name);
			String what;
			if (overlay instanceof WidgetItemOverlay) what = colourAt(canvas, SLOT.x + 1, SLOT.y + 1);
			else if (name.equals("PlayerOutlineOverlay")) what = outlineAndCircle(canvas);
			else if (name.equals("EntranceOverlay")) what = colours(canvas);
			else if (size == null) what = null;
			else if (overlay instanceof OverlayPanel) what = panelText((OverlayPanel) overlay);
			else what = "shown";
			if (what != null) shown.put(name, what);
		}
		String objects = fake.sceneObjects();
		if (objects.contains("Active=true")) shown.put("Crystal3d", "shown");
		return shown;
	}

	/** Where the crystal's inventory slot is drawn. */
	private static final Rectangle SLOT = new Rectangle(20, 20, 36, 32);

	/** Draws the item overlay over the crystal, wherever the player carries it, as RuneLite draws it over each item. */
	private void drawCrystalSlot(WidgetItemOverlay overlay, Graphics2D graphics)
	{
		boolean carried = fake.containerCount(InventoryID.INV, ItemID.TOB_TELEPORT) > 0
			|| fake.containerCount(InventoryID.WORN, ItemID.TOB_TELEPORT) > 0;
		if (!carried) return;
		net.runelite.api.widgets.Widget widget = FakeGame.stubWidget("slot");
		overlay.renderItemOverlay(graphics, ItemID.TOB_TELEPORT, new net.runelite.api.widgets.WidgetItem(ItemID.TOB_TELEPORT, 1, SLOT, widget, SLOT));
	}

	/** The outline's colour, from the outline renderer, and every colour drawn on the ground. */
	private String outlineAndCircle(BufferedImage canvas)
	{
		List<String> parts = new ArrayList<>();
		for (String line : session.outlines()) parts.add("outline " + line.replaceAll(".*(#[0-9a-fA-F]{8}|java\\.awt\\.Color\\[[^]]*]).*", "$1"));
		String ground = colours(canvas);
		if (ground != null) parts.add("ground " + ground);
		return parts.isEmpty() ? null : String.join("; ", parts);
	}

	/** Every fully opaque colour drawn, as hex, or null when nothing opaque was drawn. */
	private static String colours(BufferedImage canvas)
	{
		Set<String> found = new TreeSet<>();
		int[] pixels = ((java.awt.image.DataBufferInt) canvas.getRaster().getDataBuffer()).getData();
		for (int pixel : pixels) if ((pixel >>> 24) == 0xff) found.add(String.format("%08x", pixel));
		return found.isEmpty() ? null : String.join(" ", found);
	}

	private static String colourAt(BufferedImage canvas, int x, int y)
	{
		int pixel = canvas.getRGB(x, y);
		return (pixel >>> 24) == 0 ? null : String.format("%08x", pixel);
	}

	/** A panel's lines, each its text and its left and right parts. */
	private static String panelText(OverlayPanel panel)
	{
		List<String> lines = new ArrayList<>();
		for (Object child : panel.getPanelComponent().getChildren())
		{
			List<String> parts = new ArrayList<>();
			for (String field : new String[]{"text", "left", "right"})
			{
				try
				{
					java.lang.reflect.Field part = child.getClass().getDeclaredField(field);
					part.setAccessible(true);
					Object text = part.get(child);
					if (text != null && !text.toString().isBlank()) parts.add(text.toString().trim());
				}
				catch (ReflectiveOperationException e)
				{
					// This component has no such part.
				}
			}
			if (!parts.isEmpty()) lines.add(String.join(" ", parts));
		}
		return String.join(" / ", lines);
	}

	// ---- What happened ----

	/** Every crystal notification so far, in order. */
	public List<Sent> sent()
	{
		return Collections.unmodifiableList(sent);
	}

	/** The crystal notifications sent after this tick, in order. */
	public List<Notice> sentAfter(int tick)
	{
		return sent.stream().filter(s -> s.tick > tick).map(s -> s.notice).collect(Collectors.toList());
	}

	/** Each notification sent after this tick, as "notice@n" where n counts ticks from it. */
	public List<String> since(int tick)
	{
		return sent.stream().filter(s -> s.tick > tick).map(s -> s.notice + "@" + (s.tick - tick)).collect(Collectors.toList());
	}

	/** The current tick, counted from the start; 0 before the first. */
	public int now()
	{
		return tick;
	}

	@Override
	public void close()
	{
		session.close();
	}

	@Override
	public String toString()
	{
		return description;
	}

	// ---- Plumbing ----

	private void act(String what, Runnable action)
	{
		session.beginStep();
		action.run();
		session.flush();
		check(what);
	}

	/** Keeps the crystal notifications the plugin sent, and fails on any exception it threw. */
	private void check(String what)
	{
		if (!session.errors().isEmpty())
		{
			throw new IllegalStateException("The plugin threw at \"" + what + "\" (" + description + "): " + session.errors());
		}
		for (String output : session.outputs())
		{
			if (!output.startsWith("notify ")) continue;
			String message = output.substring("notify ".length());
			Notice notice = Notice.of(message);
			if (notice != null) sent.add(new Sent(tick, notice, message));
		}
	}
}
