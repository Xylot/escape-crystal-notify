package com.escapecrystalnotify;

import com.escapecrystalnotify.testing.Stubs;
import com.escapecrystalnotify.testing.Tiles;
import com.escapecrystalnotify.testing.Reflect;
import com.escapecrystalnotify.testing.TestClock;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import com.escapecrystalnotify.crystal.overlays.infobox.InfoBoxController;
import com.escapecrystalnotify.crystal.overlays.player.PlayerOutlineOverlay;
import com.escapecrystalnotify.crystal.teleport.TeleportNpcTrigger;
import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.debug.panel.DebugPanelController;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.limits.ui.CrystalLimitInput;
import com.escapecrystalnotify.limits.ui.CrystalLimitPanelController;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.entrances.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.entrances.overlays.EntranceOverlay;
import com.escapecrystalnotify.location.entrances.warnings.EntranceWarnings;
import com.escapecrystalnotify.location.monitors.GameReads;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.monitors.LocationState;
import com.escapecrystalnotify.location.monitors.SelectedRegions;
import com.escapecrystalnotify.menu.MenuController;
import com.escapecrystalnotify.notification.NotificationMonitor;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import com.escapecrystalnotify.safeguard.overlays.SafeguardPanel;
import com.escapecrystalnotify.util.ImageCache;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.UnaryOperator;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.PluginInstantiationException;

/**
 * Wires a bare {@code new EscapeCrystalNotifyPlugin()} with real monitors, the way Guice would, and reads or
 * writes their fields by name. Tests can then drive the plugin's event handlers and check any monitor's state.
 */
public final class PluginTestSupport
{
	/** Classes Guice would build with field injection. The crystal monitor is installed by its own test support. */
	private static final List<Class<?>> COMPONENTS = List.of(
		DebugMode.class,
		AccountMonitor.class,
		SessionMonitor.class,
		GameReads.class,
		SelectedRegions.class,
		LocationMonitor.class,
		EntranceMonitor.class,
		SafeguardMonitor.class,
		SafeguardSettings.class,
		NotificationMonitor.class,
		EntranceWarnings.class,
		CrystalLimitInput.class,
		CrystalLimitPanelController.class,
		MenuController.class,
		CrystalStatusText.class,
		CrystalVisibility.class,
		InfoBoxController.class,
		TeleportNpcTrigger.class,
		DebugPanelController.class,
		ImageCache.class);

	private static final Map<EscapeCrystalNotifyPlugin, Map<Class<?>, Object>> GRAPHS = new WeakHashMap<>();

	private PluginTestSupport() {}

	public static synchronized Map<Class<?>, Object> wire(EscapeCrystalNotifyPlugin plugin) throws ReflectiveOperationException
	{
		Map<Class<?>, Object> graph = GRAPHS.get(plugin);
		if (graph != null) return graph;

		graph = new LinkedHashMap<>();
		graph.put(EscapeCrystalNotifyPlugin.class, plugin);
		GRAPHS.put(plugin, graph);
		for (Class<?> type : COMPONENTS)
		{
			Constructor<?> constructor = type.getDeclaredConstructor();
			constructor.setAccessible(true);
			graph.put(type, constructor.newInstance());
		}
		// Built from functions, so not in COMPONENTS: every limit reads as its default until a test sets its own.
		graph.put(CrystalLimits.class, new CrystalLimits(key -> null, (key, value) -> {}, () -> null));
		// Immutable, so every plugin shares the supported table.
		graph.put(AreaTable.class, AreaTable.supported());
		for (Object owner : graph.values())
		{
			for (Field field : fields(owner.getClass()))
			{
				Object component = graph.get(field.getType());
				if (component != null && component != owner) field.set(owner, component);
			}
		}
		// Answers from whatever config the test has set, so a test overrides a safeguard setting as it does any other.
		// Writes, by "Confirm fix", go nowhere; a test that checks the write sets its own.
		component(graph, SafeguardSettings.class, "configManager", configBackedManager(plugin));
		if (get(plugin, "crystal") == null) CrystalTestSupport.installDefault(plugin);
		Field clientThread = EscapeCrystalNotifyPlugin.class.getDeclaredField("clientThread");
		clientThread.setAccessible(true);
		if (clientThread.get(plugin) == null) clientThread.set(plugin, immediateClientThread());
		return graph;
	}

	/**
	 * Has the plugin and every component run on this area table instead of the supported one. The caller then
	 * refreshes what is built from the table, such as by calling {@code onConfigChanged(null)}.
	 */
	public static void useTable(EscapeCrystalNotifyPlugin plugin, AreaTable table) throws ReflectiveOperationException
	{
		Map<Class<?>, Object> graph = wire(plugin);
		graph.put(AreaTable.class, table);
		for (Object owner : graph.values())
		{
			for (Field field : fields(owner.getClass()))
			{
				if (field.getType() == AreaTable.class) field.set(owner, table);
			}
		}
	}

	/**
	 * A ConfigManager whose typed reads of the plugin's group call the config method declared with that key on the
	 * plugin's current config, the way RuneLite's saved value and the config interface agree. Other reads give null.
	 */
	private static ConfigManager configBackedManager(EscapeCrystalNotifyPlugin plugin)
	{
		Map<String, Method> declared = new HashMap<>();
		for (Method method : EscapeCrystalNotifyConfig.class.getDeclaredMethods())
		{
			net.runelite.client.config.ConfigItem item = method.getAnnotation(net.runelite.client.config.ConfigItem.class);
			if (item != null) declared.put(item.keyName(), method);
		}
		ConfigManager manager = org.mockito.Mockito.mock(ConfigManager.class);
		org.mockito.Mockito.doAnswer(call ->
		{
			Method method = declared.get(call.<String>getArgument(1));
			if (!EscapeCrystalNotifyConfig.GROUP.equals(call.getArgument(0)) || method == null) return null;
			return method.invoke(get(plugin, "config"));
		}).when(manager).getConfiguration(org.mockito.ArgumentMatchers.anyString(),
			org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(java.lang.reflect.Type.class));
		// Untyped reads, used for text settings, give the text as saved.
		org.mockito.Mockito.doAnswer(call ->
		{
			Method method = declared.get(call.<String>getArgument(1));
			if (!EscapeCrystalNotifyConfig.GROUP.equals(call.getArgument(0)) || method == null
				|| method.getReturnType() != String.class) return null;
			return method.invoke(get(plugin, "config"));
		}).when(manager).getConfiguration(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
		return manager;
	}

	private static void component(Map<Class<?>, Object> graph, Class<?> owner, String name, Object value)
		throws ReflectiveOperationException
	{
		Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		field.set(graph.get(owner), value);
	}

	/** A client thread that runs each task at once, as the real one does when already on the client thread. */
	public static net.runelite.client.callback.ClientThread immediateClientThread()
	{
		net.runelite.client.callback.ClientThread thread = org.mockito.Mockito.mock(net.runelite.client.callback.ClientThread.class);
		org.mockito.Mockito.doAnswer(call ->
		{
			((Runnable) call.getArgument(0)).run();
			return null;
		}).when(thread).invoke(org.mockito.ArgumentMatchers.any(Runnable.class));
		return thread;
	}

	public static <T> T component(EscapeCrystalNotifyPlugin plugin, Class<T> type)
	{
		try
		{
			return type.cast(wire(plugin).get(type));
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
	}

	/**
	 * Sets every field with this name in the plugin and its monitors, such as the shared config or client. A
	 * {@link LocationState} property, such as "inWarningRegion", replaces the published location state instead.
	 * Setting "chunkId" also sets "regionId" to the region the chunk is in, as a real location always has them agree.
	 */
	public static void set(EscapeCrystalNotifyPlugin plugin, String name, Object value) throws ReflectiveOperationException
	{
		Method locationProperty = locationProperty(name);
		if (locationProperty != null)
		{
			LocationState.LocationStateBuilder builder = location(plugin).getState().toBuilder();
			locationProperty.invoke(builder, value);
			if (name.equals("chunkId"))
			{
				builder.regionId(Tiles.regionOfChunk((Integer) value));
			}
			setLocationState(plugin, builder.build());
			return;
		}
		boolean found = false;
		for (Object owner : wire(plugin).values())
		{
			for (Field field : fields(owner.getClass()))
			{
				if (!field.getName().equals(name) || !accepts(field, value)) continue;
				field.set(owner, value);
				found = true;
			}
		}
		if (!found) throw new NoSuchFieldException(name);
		// A new config is a settings change, which in RuneLite clears the limits kept from the old one.
		if (name.equals("config")) clearKeptSettings(plugin);
	}

	/**
	 * Sets a field by name: on the plugin and its monitors as {@link #set(EscapeCrystalNotifyPlugin, String, Object)}
	 * does when the target is the plugin, else on the target alone.
	 */
	public static void set(Object target, String name, Object value) throws ReflectiveOperationException
	{
		if (target instanceof EscapeCrystalNotifyPlugin) set((EscapeCrystalNotifyPlugin) target, name, value);
		else Reflect.set(target, name, value);
	}

	/** Reads a field by name: from the plugin and its monitors when the target is the plugin, else from the target. */
	public static Object get(Object target, String name) throws ReflectiveOperationException
	{
		if (target instanceof EscapeCrystalNotifyPlugin) return get((EscapeCrystalNotifyPlugin) target, name);
		return Reflect.get(target, name);
	}

	/** Clears the crystal limits kept between reads, as a settings change in RuneLite does. */
	public static void clearKeptSettings(EscapeCrystalNotifyPlugin plugin) throws ReflectiveOperationException
	{
		((CrystalLimits) get(plugin, "limits")).refresh();
	}

	private static Method locationProperty(String name) throws ReflectiveOperationException
	{
		for (Field field : LocationState.class.getDeclaredFields())
		{
			if (!Modifier.isStatic(field.getModifiers()) && field.getName().equals(name))
			{
				return LocationState.LocationStateBuilder.class.getMethod(name, field.getType());
			}
		}
		return null;
	}

	/** Replaces the plugin's published location state. */
	public static void setLocationState(EscapeCrystalNotifyPlugin plugin, LocationState state) throws ReflectiveOperationException
	{
		Field field = LocationMonitor.class.getDeclaredField("state");
		field.setAccessible(true);
		field.set(location(plugin), state);
	}

	/** Changes the plugin's published location state. */
	public static void updateLocation(EscapeCrystalNotifyPlugin plugin, UnaryOperator<LocationState.LocationStateBuilder> change)
		throws ReflectiveOperationException
	{
		setLocationState(plugin, change.apply(location(plugin).getState().toBuilder()).build());
	}

	/** Places the player on this tile, working out the region rules there as a game tick would. */
	public static void placePlayer(EscapeCrystalNotifyPlugin plugin, WorldPoint point) throws ReflectiveOperationException
	{
		setLocationState(plugin, location(plugin).stateAt(point, 0));
	}

	/** Reads the field with this name, from the plugin first and then its monitors. */
	public static Object get(EscapeCrystalNotifyPlugin plugin, String name) throws ReflectiveOperationException
	{
		for (Object owner : wire(plugin).values())
		{
			for (Field field : fields(owner.getClass()))
			{
				if (field.getName().equals(name)) return field.get(owner);
			}
		}
		throw new NoSuchFieldException(name);
	}

	/** Calls a no-argument method by name, on the plugin first and then its monitors. */
	public static Object invoke(EscapeCrystalNotifyPlugin plugin, String name) throws ReflectiveOperationException
	{
		for (Object owner : wire(plugin).values())
		{
			for (Class<?> type = owner.getClass(); type != null && type.getName().startsWith("com.escapecrystalnotify"); type = type.getSuperclass())
			{
				try
				{
					Method method = type.getDeclaredMethod(name);
					method.setAccessible(true);
					return method.invoke(owner);
				}
				catch (NoSuchMethodException ignored)
				{
					// Try the next class.
				}
			}
		}
		throw new NoSuchMethodException(name);
	}

	/**
	 * Logs the player in this many game ticks ago, on a clock that stands still until the test moves it. Every
	 * monitor that reads the time gets the same clock, which is returned.
	 */
	public static TestClock loggedInForTicks(EscapeCrystalNotifyPlugin plugin, int ticks)
	{
		try
		{
			TestClock clock = new TestClock();
			set(plugin, "clock", clock);
			set(plugin, "loginTime", clock.instant().minus(com.escapecrystalnotify.util.Ticks.toDuration(ticks)));
			return clock;
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
	}

	public static AccountMonitor account(EscapeCrystalNotifyPlugin plugin)
	{
		return component(plugin, AccountMonitor.class);
	}

	public static LocationMonitor location(EscapeCrystalNotifyPlugin plugin)
	{
		return component(plugin, LocationMonitor.class);
	}

	public static EntranceMonitor entrance(EscapeCrystalNotifyPlugin plugin)
	{
		return component(plugin, EntranceMonitor.class);
	}

	public static SafeguardMonitor safeguard(EscapeCrystalNotifyPlugin plugin)
	{
		return component(plugin, SafeguardMonitor.class);
	}

	public static MenuController menus(EscapeCrystalNotifyPlugin plugin)
	{
		return component(plugin, MenuController.class);
	}

	public static EntranceWarnings warnings(EscapeCrystalNotifyPlugin plugin)
	{
		return component(plugin, EntranceWarnings.class);
	}

	public static CrystalLimitInput limitInput(EscapeCrystalNotifyPlugin plugin)
	{
		return component(plugin, CrystalLimitInput.class);
	}

	public static CrystalStatusText statusText(EscapeCrystalNotifyPlugin plugin)
	{
		return component(plugin, CrystalStatusText.class);
	}

	public static CrystalVisibility visibility(EscapeCrystalNotifyPlugin plugin)
	{
		return component(plugin, CrystalVisibility.class);
	}

	public static ImageCache images(EscapeCrystalNotifyPlugin plugin)
	{
		return component(plugin, ImageCache.class);
	}

	public static CrystalMonitor crystal(EscapeCrystalNotifyPlugin plugin)
	{
		try
		{
			return (CrystalMonitor) get(plugin, "crystal");
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
	}

	public static CrystalState crystalState(EscapeCrystalNotifyPlugin plugin)
	{
		return crystal(plugin).getState();
	}

	public static EntranceOverlay entranceOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config)
		throws PluginInstantiationException
	{
		return new EntranceOverlay(plugin, config, images(plugin), entrance(plugin), warnings(plugin), component(plugin, SafeguardSettings.class));
	}

	public static SafeguardPanel safeguardPanel(EscapeCrystalNotifyPlugin plugin)
		throws PluginInstantiationException
	{
		return new SafeguardPanel(plugin, safeguard(plugin));
	}

	public static PlayerOutlineOverlay playerOutlineOverlay(Client client, EscapeCrystalNotifyPlugin plugin,
		EscapeCrystalNotifyConfig config)
	{
		return new PlayerOutlineOverlay(client, config, null, crystal(plugin), visibility(plugin));
	}

	private static boolean accepts(Field field, Object value)
	{
		if (value == null) return !field.getType().isPrimitive();
		Class<?> type = field.getType();
		if (type.isPrimitive())
		{
			return (type == boolean.class && value instanceof Boolean) || (type == int.class && value instanceof Integer)
				|| (type == long.class && value instanceof Long) || (type == double.class && value instanceof Double)
				|| (type == float.class && value instanceof Float);
		}
		return type.isInstance(value);
	}

	private static List<Field> fields(Class<?> type)
	{
		List<Field> fields = new ArrayList<>();
		for (Class<?> c = type; c != null && c.getName().startsWith("com.escapecrystalnotify"); c = c.getSuperclass())
		{
			for (Field field : c.getDeclaredFields())
			{
				if (Modifier.isStatic(field.getModifiers())) continue;
				field.setAccessible(true);
				fields.add(field);
			}
		}
		return fields;
	}

	/**
	 * A fake client answering through this handler. Where the handler gives null for a method returning a primitive,
	 * the client answers false or zero, as a real client would never give null there.
	 */
	public static Client fakeClient(InvocationHandler handler)
	{
		return Stubs.proxy(Client.class, "client", (proxy, method, args) ->
		{
			Object value = handler.invoke(proxy, method, args);
			if (value != null || !method.getReturnType().isPrimitive()) return value;
			return Stubs.zero(method.getReturnType());
		});
	}
}
