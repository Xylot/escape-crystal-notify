package com.escapecrystalnotify.scenario.simulation;

import com.escapecrystalnotify.testing.Stubs;
import java.awt.Color;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Notification;

/**
 * Saved settings, keyed "group.key". The plugin's config interface and RuneLite's {@code ConfigManager} both
 * read from here, so a setting a scenario changes is seen the same way through either.
 */
public final class Settings
{
	private final Map<String, String> values = new LinkedHashMap<>();

	public Settings copy()
	{
		Settings copy = new Settings();
		copy.values.putAll(values);
		return copy;
	}

	public String get(String group, String key)
	{
		return values.get(group + "." + key);
	}

	public void put(String group, String key, String value)
	{
		if (value == null) values.remove(group + "." + key);
		else values.put(group + "." + key, value);
	}

	/** A proxy of the plugin's config interface that answers from these settings, or with each item's default. */
	<T> T configProxy(Class<T> configType)
	{
		ConfigGroup group = configType.getAnnotation(ConfigGroup.class);
		String groupName = group == null ? "escapecrystalnotify" : group.value();
		return Stubs.proxy(configType, "config", (proxy, method, args) ->
		{
			ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item == null || args.length != 0) return Stubs.UNHANDLED;
			String saved = get(groupName, item.keyName());
			if (saved == null) return Stubs.UNHANDLED;
			return convert(saved, method.getGenericReturnType());
		});
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	static Object convert(String value, Type type)
	{
		if (!(type instanceof Class)) return value;
		Class<?> target = (Class<?>) type;
		if (target == String.class) return value;
		if (target == boolean.class || target == Boolean.class) return Boolean.parseBoolean(value);
		if (target == int.class || target == Integer.class) return Integer.parseInt(value.trim());
		if (target == long.class || target == Long.class) return Long.parseLong(value.trim());
		if (target == double.class || target == Double.class) return Double.parseDouble(value.trim());
		if (target == Color.class) return new Color((int) Long.parseLong(value.replace("#", ""), 16), true);
		if (target == Notification.class) return Boolean.parseBoolean(value) ? Notification.ON : Notification.OFF;
		if (target.isEnum()) return Enum.valueOf((Class<? extends Enum>) target, value);
		return value;
	}

	/** The config group the plugin's settings live in. */
	static String group(Class<?> configType)
	{
		ConfigGroup group = configType.getAnnotation(ConfigGroup.class);
		return group == null ? "escapecrystalnotify" : group.value();
	}

	/** Every config item, by key, with the method that reads it. */
	static Map<String, Method> items(Class<?> configType)
	{
		Map<String, Method> items = new LinkedHashMap<>();
		for (Method method : configType.getMethods())
		{
			ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item != null && method.getParameterCount() == 0) items.put(item.keyName(), method);
		}
		return items;
	}
}
