package com.escapecrystalnotify.safeguard;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.util.SettingsCache;
import java.awt.Color;
import java.util.EnumMap;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.ConfigManager;

/**
 * Each safeguarded boss's settings, read from {@link ConfigManager} under the key its {@link Setting} template
 * gives for that boss: Doom's {@code {name}SixHourMode} is {@code doomSixHourMode}. The config interface still
 * declares every key, since RuneLite builds the settings screen from it, and a test checks the two agree.
 * A key that has never been saved reads as its default, as the config interface would.
 *
 * <p>The panel, entrance overlay and logout menu read these every frame, so each value is kept until
 * {@link #refresh()}, which the plugin calls on every change to its settings and on a profile switch.
 */
@Singleton
public class SafeguardSettings
{
	/** Each boss's settings: the key template, filled in by {@link SafeguardDefinition#fill}, its type and its default. */
	@RequiredArgsConstructor
	public enum Setting
	{
		LOGOUT_MODE("{name}LogoutSafeguardMode", SafeguardAccountType.class, SafeguardDefaults.LOGOUT_MODE),
		DISPLAY_BUG_INFO("display{Name}BugInfo", Boolean.class, true),
		DISPLAY_FIX_INFO("display{Name}FixInfo", Boolean.class, true),
		DISPLAY_LOGOUT_SETTING("display{Name}LogoutSetting", Boolean.class, true),
		SIX_HOUR_MODE("{name}SixHourMode", SafeguardAccountType.class, SafeguardDefaults.SIX_HOUR_MODE),
		HIGHLIGHT_COLOR("{name}LogoutBugHighlightColor", Color.class, SafeguardDefaults.HIGHLIGHT_COLOR),
		MESSAGE("{name}LogoutBugMessage", String.class, SafeguardDefaults.MESSAGE),
		SIX_HOUR_WARNING_TICKS("{name}SixHourWarningTicks", Integer.class, SafeguardDefaults.WARNING_TICKS);

		private final String keyTemplate;
		@Getter
		private final Class<?> type;
		@Getter
		private final Object defaultValue;

		public String key(SafeguardDefinition boss) { return boss.fill(keyTemplate); }
	}

	@Inject
	private ConfigManager configManager;

	private final Map<Setting, SettingsCache<SafeguardDefinition, Object>> cache = caches();

	private static Map<Setting, SettingsCache<SafeguardDefinition, Object>> caches()
	{
		Map<Setting, SettingsCache<SafeguardDefinition, Object>> caches = new EnumMap<>(Setting.class);
		for (Setting setting : Setting.values()) caches.put(setting, new SettingsCache<>());
		return caches;
	}

	/** Forgets every kept value, so the next read of each goes to the saved settings. Safe on any thread. */
	public void refresh()
	{
		cache.values().forEach(SettingsCache::clear);
	}

	public SafeguardAccountType logoutMode(SafeguardDefinition boss) { return read(boss, Setting.LOGOUT_MODE); }
	public SafeguardAccountType sixHourMode(SafeguardDefinition boss) { return read(boss, Setting.SIX_HOUR_MODE); }
	public int sixHourWarningTicks(SafeguardDefinition boss) { return read(boss, Setting.SIX_HOUR_WARNING_TICKS); }
	public boolean displayBugInfo(SafeguardDefinition boss) { return read(boss, Setting.DISPLAY_BUG_INFO); }
	public boolean displayFixInfo(SafeguardDefinition boss) { return read(boss, Setting.DISPLAY_FIX_INFO); }
	public boolean displayLogoutSetting(SafeguardDefinition boss) { return read(boss, Setting.DISPLAY_LOGOUT_SETTING); }
	public Color highlightColor(SafeguardDefinition boss) { return read(boss, Setting.HIGHLIGHT_COLOR); }
	public String logoutBugMessage(SafeguardDefinition boss) { return read(boss, Setting.MESSAGE); }

	/** True when the logout safeguard is set to anything but disabled, whatever the account type. */
	public boolean isLogoutModeSelected(SafeguardDefinition boss)
	{
		return logoutMode(boss) != SafeguardAccountType.DISABLED;
	}

	/** Hides the boss's "has been fixed" notice, as unticking 'Display Fix Info' does. */
	public void hideFixInfo(SafeguardDefinition boss)
	{
		configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, Setting.DISPLAY_FIX_INFO.key(boss), false);
		cache.get(Setting.DISPLAY_FIX_INFO).clear();
	}

	@SuppressWarnings("unchecked")
	private <T> T read(SafeguardDefinition boss, Setting setting)
	{
		return (T) cache.get(setting).get(boss, b -> readSaved(b, setting));
	}

	private Object readSaved(SafeguardDefinition boss, Setting setting)
	{
		Object saved = configManager.getConfiguration(EscapeCrystalNotifyConfig.GROUP, setting.key(boss), setting.type);
		return saved != null ? saved : setting.defaultValue;
	}
}
