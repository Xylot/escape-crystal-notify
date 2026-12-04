package com.escapecrystalnotify.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Settings read by key from {@code ConfigManager}, kept until {@link #clear()}. RuneLite's config interface keeps
 * its own values, but a read by key parses the saved text again each time, and some of these are read every frame.
 *
 * <p>Clear it whenever the settings may have changed: on every settings change of the plugin's group, on a profile
 * switch, and after writing one itself. Settings change on another thread than the one reading them. Clearing swaps
 * in a new map, so a value read before a change and stored after it lands in the old map and is never seen.
 */
public final class SettingsCache<K, V>
{
	private volatile Map<K, V> values = new ConcurrentHashMap<>();

	/** The kept value for this key, read with {@code read} the first time it is asked for since the last clear. */
	public V get(K key, Function<K, V> read)
	{
		Map<K, V> current = values;
		V value = current.get(key);
		if (value == null)
		{
			value = read.apply(key);
			if (value != null) current.put(key, value);
		}
		return value;
	}

	public void clear()
	{
		values = new ConcurrentHashMap<>();
	}
}
