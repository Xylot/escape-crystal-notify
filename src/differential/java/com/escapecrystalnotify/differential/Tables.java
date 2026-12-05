package com.escapecrystalnotify.differential;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

/**
 * Checks that read a version's fixed data instead of playing events: its settings, which players have saved
 * under these keys, and the bosses the side panel lists, whose saved crystal limits are keyed by name.
 */
final class Tables
{
	private Tables()
	{
	}

	static List<Scenario> all()
	{
		return List.of(
			Scenario.reading("table settings", Tables::settings),
			Scenario.reading("table encounters", Tables::encounters));
	}

	/** Every setting: its type, default, name, description and where it sits in the settings panel. */
	static Map<String, String> settings(PluginVersion version)
	{
		try
		{
			Class<?> configType = version.load(PluginVersion.CONFIG);
			Object config = new Settings().configProxy(configType);
			Map<String, String> values = new TreeMap<>();
			values.put("group", Settings.group(configType));
			for (Map.Entry<String, Method> item : Settings.items(configType).entrySet())
			{
				Method method = item.getValue();
				ConfigItem annotation = method.getAnnotation(ConfigItem.class);
				String defaultValue;
				try
				{
					defaultValue = Snapshots.describe(method.invoke(config));
				}
				catch (ReflectiveOperationException e)
				{
					defaultValue = "<threw " + Session.describe(e.getCause() != null ? e.getCause() : e) + ">";
				}
				String key = "setting." + item.getKey();
				// Enums are saved by constant name, so their constants matter and their class name does not.
				Class<?> type = method.getReturnType();
				values.put(key + ".type", type.isEnum()
					? "enum " + java.util.Arrays.stream(type.getEnumConstants()).map(c -> ((Enum<?>) c).name()).collect(java.util.stream.Collectors.joining(", ", "[", "]"))
					: method.getGenericReturnType().getTypeName().replaceAll("^.*[.$]", ""));
				values.put(key + ".default", defaultValue);
				values.put(key + ".name", annotation.name());
				values.put(key + ".description", annotation.description());
				values.put(key + ".section", annotation.section());
				values.put(key + ".position", String.valueOf(annotation.position()));
				values.put(key + ".hidden", String.valueOf(annotation.hidden()));
				values.put(key + ".warning", annotation.warning());
			}
			for (java.lang.reflect.Field field : configType.getFields())
			{
				ConfigSection section = field.getAnnotation(ConfigSection.class);
				if (section == null) continue;
				values.put("section." + field.get(null), section.name() + " | position " + section.position()
					+ " | closed " + section.closedByDefault());
			}
			return values;
		}
		catch (ReflectiveOperationException e)
		{
			throw new IllegalStateException(e);
		}
	}

	/** Each boss and raid the side panel lists: icon, default crystal limit, whether it has an entrance, and its saved key. */
	static Map<String, String> encounters(PluginVersion version)
	{
		Class<?> encounters = version.loadAny("com.escapecrystalnotify.location.regions.Encounters",
			"com.escapecrystalnotify.EscapeCrystalNotifyEncounters");
		Class<?> defaults = version.loadAny("com.escapecrystalnotify.location.regions.Encounters",
			"com.escapecrystalnotify.EscapeCrystalNotifyThresholdDefaults");
		Class<?> limits = version.loadAny("com.escapecrystalnotify.limits.CrystalLimits",
			"com.escapecrystalnotify.location.entrances.thresholds.WarningThresholds",
			"com.escapecrystalnotify.entrance.thresholds.WarningThresholds",
			"com.escapecrystalnotify.EscapeCrystalNotifyThresholds");
		// Later versions keep the list in the region index and ask each table entry the rest.
		Class<?> regionIndex = version.loadAny("com.escapecrystalnotify.location.areas.AreaIndex",
			"com.escapecrystalnotify.location.regions.RegionIndex");
		Map<String, String> values = new LinkedHashMap<>();
		Object all = encounters != null ? staticCall(encounters, "all") : staticField(regionIndex, "ENCOUNTERS");
		if (all == null) all = Snapshots.call(Catalog.supportedAreaIndex(version), "getEncounters");
		int index = 0;
		for (Object encounter : (List<?>) all)
		{
			String name = String.valueOf(Snapshots.callFirst(encounter, "getName", "getRegionName"));
			Object icon = encounters != null ? staticCall(encounters, "icon", encounter) : Snapshots.call(encounter, "getPanelIcon");
			Object seconds = firstNonNull(staticCall(defaults, "defaultSeconds", encounter), staticCall(defaults, "seconds", encounter));
			if (seconds == null) seconds = Snapshots.callFirst(encounter, "getDefaultLimitSeconds", "getDefaultMaximumSeconds");
			Object entrance = encounters != null ? staticCall(encounters, "hasEntrance", encounter) : Snapshots.callFirst(encounter, "hasCrystalLimit", "hasMaximumSetting");
			values.put("encounter." + name, "order " + index++ + " | icon " + icon + " | default " + seconds
				+ " | entrance " + entrance + " | key " + staticCall(limits, "key", encounter));
		}
		return values;
	}

	private static Object staticField(Class<?> type, String name)
	{
		if (type == null) return null;
		try
		{
			java.lang.reflect.Field field = type.getDeclaredField(name);
			field.setAccessible(true);
			return field.get(null);
		}
		catch (ReflectiveOperationException e)
		{
			return null;
		}
	}

	private static Object firstNonNull(Object a, Object b)
	{
		return a != null ? a : b;
	}

	private static Object staticCall(Class<?> type, String name, Object... args)
	{
		if (type == null) return null;
		for (Method method : type.getDeclaredMethods())
		{
			if (!method.getName().equals(name) || method.getParameterCount() != args.length || !Modifier.isStatic(method.getModifiers())) continue;
			try
			{
				method.setAccessible(true);
				return method.invoke(null, args);
			}
			catch (ReflectiveOperationException | IllegalArgumentException e)
			{
				// Try the next overload.
			}
		}
		return null;
	}
}
