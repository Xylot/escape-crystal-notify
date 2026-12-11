package com.escapecrystalnotify.limits;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.util.SettingsCache;
import java.math.BigInteger;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.ConfigProfile;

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
			(key, value) -> configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, key, value),
			() ->
			{
				ConfigProfile current = configManager.getProfile();
				return current == null ? null : current.getId();
			});
	}

	public CrystalLimits(Function<String, String> read, BiConsumer<String, Integer> write, Supplier<Object> profile)
	{
		this.read = read;
		this.write = write;
		this.profile = profile;
	}

	public Object profile() { return profile.get(); }

	public static boolean sameProfile(Object a, Object b)
	{
		if (a == b) return true;
		return a instanceof Long && b instanceof Long && a.equals(b);
	}

	public int get(AreaDefinition encounter)
	{
		return cache.get(encounter, this::readSaved);
	}

	/** Forgets every kept limit, so the next read of each goes to the saved settings. Safe on any thread. */
	public void refresh()
	{
		cache.clear();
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
		if (seconds >= MIN_SECONDS && sameProfile(editedProfile, profile()))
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
		if (text == null || !text.trim().matches("[0-9]+")) throw new NumberFormatException();
		BigInteger seconds = new BigInteger(text.trim());
		if (seconds.compareTo(BigInteger.valueOf(MIN_SECONDS)) < 0) throw new NumberFormatException();
		return seconds.min(BigInteger.valueOf(MAX_SECONDS)).intValue();
	}

	public static String key(AreaDefinition encounter)
	{
		return PREFIX + encounter.getKey();
	}
}
