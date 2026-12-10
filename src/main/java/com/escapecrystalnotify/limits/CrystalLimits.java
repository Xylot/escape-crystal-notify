package com.escapecrystalnotify.limits;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.util.SettingsCache;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;

/**
 * Reads from RuneLite's active profile. The entrance overlay and menu read a limit every frame, so each is kept
 * until {@link #refresh()}, which the plugin calls on every change to its settings and on a profile switch.
 */
@Singleton
public final class CrystalLimits
{
	public static final String PREFIX = "maximumSeconds_";
	public static final int MIN_SECONDS = 2;
	/** Any higher limit, entered or saved, counts as this. */
	public static final int MAX_SECONDS = 300;
	private final Function<String, String> read;
	private final BiConsumer<String, Integer> write;
	private final Supplier<Object> profile;
	private final SettingsCache<AreaDefinition, Integer> cache = new SettingsCache<>();

	@Inject
	public CrystalLimits(ConfigManager configManager)
	{
		this(key -> configManager.getConfiguration(EscapeCrystalNotifyConfig.GROUP, key),
			(key, value) -> configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, key, value), configManager::getProfile);
	}

	public CrystalLimits(Function<String, String> read, BiConsumer<String, Integer> write, Supplier<Object> profile)
	{
		this.read = read;
		this.write = write;
		this.profile = profile;
	}

	public Object profile() { return profile.get(); }

	public int get(AreaDefinition encounter)
	{
		return cache.get(encounter, this::readSaved);
	}

	/** Forgets every kept limit, so the next read of each goes to the saved settings. Safe on any thread. */
	public void refresh()
	{
		cache.clear();
	}

	/** Forgets only the kept limit for this config key. Safe on any thread. */
	public void refreshKey(String configKey)
	{
		if (configKey == null)
		{
			refresh();
			return;
		}
		cache.removeIf(encounter -> key(encounter).equals(configKey));
	}

	private int readSaved(AreaDefinition encounter)
	{
		String saved = read.apply(key(encounter));
		if (saved == null || saved.trim().isEmpty()) return encounter.getDefaultLimitSeconds();
		try
		{
			return parseSeconds(saved);
		}
		catch (NumberFormatException e)
		{
			return encounter.getDefaultLimitSeconds();
		}
	}

	public void set(AreaDefinition encounter, int seconds, Object editedProfile)
	{
		if (seconds >= MIN_SECONDS && editedProfile == profile())
		{
			write.accept(key(encounter), Math.min(seconds, MAX_SECONDS));
			refresh();
		}
	}

	/**
	 * Whole seconds of at least {@link #MIN_SECONDS}, lowered to {@link #MAX_SECONDS} however many digits they have.
	 * Anything else throws NumberFormatException.
	 */
	public static int parseSeconds(String text)
	{
		if (text == null) throw new NumberFormatException();
		String trimmed = text.trim();
		if (trimmed.isEmpty()) throw new NumberFormatException();
		int value = 0;
		for (int i = 0; i < trimmed.length(); i++)
		{
			char c = trimmed.charAt(i);
			if (c < '0' || c > '9') throw new NumberFormatException();
			if (value < MAX_SECONDS) value = Math.min(MAX_SECONDS, value * 10 + (c - '0'));
		}
		if (value < MIN_SECONDS) throw new NumberFormatException();
		return value;
	}

	public static String key(AreaDefinition encounter)
	{
		return PREFIX + encounter.getKey();
	}
}
