package com.escapecrystalnotify;

import com.escapecrystalnotify.crystal.EscapeCrystalNotifyCrystalMonitor;
import com.escapecrystalnotify.crystal.EscapeCrystalNotifyCrystalState;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.function.UnaryOperator;
import net.runelite.api.Client;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.input.KeyManager;

final class EscapeCrystalNotifyCrystalTestSupport
{
	private EscapeCrystalNotifyCrystalTestSupport()
	{
	}

	/**
	 * Installs a monitor with no client, for tests that only read or set the published crystal state.
	 */
	static EscapeCrystalNotifyCrystalMonitor installDefault(EscapeCrystalNotifyPlugin plugin) throws ReflectiveOperationException
	{
		EscapeCrystalNotifyCrystalMonitor crystal = new EscapeCrystalNotifyCrystalMonitor(null, null, null, null, (group, key) -> null);
		install(plugin, crystal);
		return crystal;
	}

	static EscapeCrystalNotifyCrystalMonitor ensureInstalled(EscapeCrystalNotifyPlugin plugin) throws ReflectiveOperationException
	{
		EscapeCrystalNotifyCrystalMonitor crystal = (EscapeCrystalNotifyCrystalMonitor) field(EscapeCrystalNotifyPlugin.class, "crystal").get(plugin);
		return crystal != null ? crystal : installDefault(plugin);
	}

	static void install(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyCrystalMonitor crystal) throws ReflectiveOperationException
	{
		field(EscapeCrystalNotifyPlugin.class, "crystal").set(plugin, crystal);
	}

	/**
	 * Replaces the plugin's published crystal state, installing a default monitor first when needed.
	 */
	static void updateState(EscapeCrystalNotifyPlugin plugin,
		UnaryOperator<EscapeCrystalNotifyCrystalState.EscapeCrystalNotifyCrystalStateBuilder> change) throws ReflectiveOperationException
	{
		EscapeCrystalNotifyCrystalMonitor crystal = ensureInstalled(plugin);
		field(EscapeCrystalNotifyCrystalMonitor.class, "state").set(crystal, change.apply(crystal.getState().toBuilder()).build());
	}

	/**
	 * Sets a crystal state value by the plugin getter's property name, or any other plugin field by name.
	 */
	static void set(EscapeCrystalNotifyPlugin plugin, String name, Object value) throws ReflectiveOperationException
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
			default: field(EscapeCrystalNotifyPlugin.class, name).set(plugin, value);
		}
	}

	/**
	 * Builds RuneLite's real key dispatcher, whose constructor is not public.
	 */
	static KeyManager createKeyManager(Client client, EventBus eventBus) throws ReflectiveOperationException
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
