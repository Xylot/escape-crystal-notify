package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.differential.Driver;
import com.escapecrystalnotify.differential.FakeGame;
import com.escapecrystalnotify.differential.PluginVersion;
import com.escapecrystalnotify.differential.Session;
import com.escapecrystalnotify.differential.Settings;
import com.escapecrystalnotify.location.AreaTable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import net.runelite.api.coords.WorldPoint;

/**
 * The plugin running in the differential suite's fake game, driven by high-level events: arriving somewhere,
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
		return start(PluginVersion.current(), player, config, table);
	}

	/**
	 * As above, on this build of the plugin, such as master's for {@code BaselineAuditTest}. A table can only be
	 * given to a build that has {@link AreaTable}.
	 */
	public static Game start(PluginVersion version, Player player, Config config, AreaTable table) throws Exception
	{
		FakeGame fake = new FakeGame();
		fake.movePlayer(Places.NOWHERE.point);
		fake.recentre();
		Settings settings = new Settings();
		player.applyTo(fake, settings);
		config.applyTo(settings);
		Session session = new Session(version, fake, settings, false,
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
		act("log in", driver::login);
		loggedIn = true;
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
