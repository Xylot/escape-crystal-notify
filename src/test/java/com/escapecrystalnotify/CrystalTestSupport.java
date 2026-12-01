package com.escapecrystalnotify;

import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.function.UnaryOperator;
import net.runelite.api.Client;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.input.KeyManager;

public final class CrystalTestSupport
{
	private CrystalTestSupport()
	{
	}

	/**
	 * Installs a monitor with no client, for tests that only read or set the published crystal state.
	 */
	public static CrystalMonitor installDefault(EscapeCrystalNotifyPlugin plugin) throws ReflectiveOperationException
	{
		CrystalMonitor crystal = new CrystalMonitor(null, null, null, (group, key) -> null);
		install(plugin, crystal);
		return crystal;
	}

	public static CrystalMonitor ensureInstalled(EscapeCrystalNotifyPlugin plugin) throws ReflectiveOperationException
	{
		CrystalMonitor crystal = (CrystalMonitor) field(EscapeCrystalNotifyPlugin.class, "crystal").get(plugin);
		return crystal != null ? crystal : installDefault(plugin);
	}

	public static void install(EscapeCrystalNotifyPlugin plugin, CrystalMonitor crystal) throws ReflectiveOperationException
	{
		field(EscapeCrystalNotifyPlugin.class, "crystal").set(plugin, crystal);
		PluginTestSupport.set(plugin, "crystal", crystal);
	}

	/** A visibility check reading these monitors, wired as Guice would. */
	public static com.escapecrystalnotify.crystal.overlays.CrystalVisibility visibility(
		com.escapecrystalnotify.account.monitors.AccountMonitor account,
		com.escapecrystalnotify.location.monitors.LocationMonitor location)
	{
		try
		{
			com.escapecrystalnotify.crystal.overlays.CrystalVisibility visibility = new com.escapecrystalnotify.crystal.overlays.CrystalVisibility();
			field(com.escapecrystalnotify.crystal.overlays.CrystalVisibility.class, "account").set(visibility, account);
			field(com.escapecrystalnotify.crystal.overlays.CrystalVisibility.class, "location").set(visibility, location);
			return visibility;
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
	}

	/**
	 * Replaces the plugin's published crystal state, installing a default monitor first when needed.
	 */
	public static void updateState(EscapeCrystalNotifyPlugin plugin,
		UnaryOperator<CrystalState.CrystalStateBuilder> change) throws ReflectiveOperationException
	{
		CrystalMonitor crystal = ensureInstalled(plugin);
		field(CrystalMonitor.class, "state").set(crystal, change.apply(crystal.getState().toBuilder()).build());
	}

	/**
	 * Sets a crystal state value by the plugin getter's property name, or any plugin or monitor field by name.
	 */
	public static void set(EscapeCrystalNotifyPlugin plugin, String name, Object value) throws ReflectiveOperationException
	{
		switch (name)
		{
			case "escapeCrystalWithPlayer": updateState(plugin, s -> s.withPlayer((Boolean) value)); return;
			case "escapeCrystalActive": updateState(plugin, s -> s.active((Boolean) value)); return;
			case "escapeCrystalRingOfLifeActive": updateState(plugin, s -> s.ringOfLifeActive((Boolean) value)); return;
			case "escapeCrystalLeftClickTeleportEnabled": updateState(plugin, s -> s.leftClickTeleportEnabled((Boolean) value)); return;
			case "escapeCrystalInactivityTicks": updateState(plugin, s -> s.inactivityTicks((Integer) value)); return;
			case "expectedServerInactivityTicks": updateState(plugin, s -> s.expectedServerInactivityTicks((Integer) value)); return;
			case "expectedTicksUntilTeleport": updateState(plugin, s -> s.expectedTicksUntilTeleport((Integer) value)); return;
			default: PluginTestSupport.set(plugin, name, value);
		}
	}

	/**
	 * Builds RuneLite's real key dispatcher, whose constructor is not public.
	 */
	public static KeyManager createKeyManager(Client client, EventBus eventBus) throws ReflectiveOperationException
	{
		Constructor<KeyManager> constructor = KeyManager.class.getDeclaredConstructor(Client.class, EventBus.class);
		constructor.setAccessible(true);
		return constructor.newInstance(client, eventBus);
	}

	private static Field field(Class<?> type, String name) throws ReflectiveOperationException
	{
		Field field = type.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}
}
