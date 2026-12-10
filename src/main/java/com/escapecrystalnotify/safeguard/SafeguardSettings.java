package com.escapecrystalnotify.safeguard;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import java.awt.Color;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.ConfigManager;

/**
 * Each safeguarded boss's settings, read from RuneLite's saved settings under the key its {@link Setting} template
 * gives for that boss: Doom's {@code {name}SixHourMode} is {@code doomSixHourMode}. The config interface declares
 * every key, as RuneLite builds the settings screen from it; SafeguardRulesTest checks that each key here is one of
 * them, with the same type. A key never saved, or saved as something that no longer reads as its type, reads as the
 * setting's default, which is the config interface's default too. Reads are not kept between calls: each is a map
 * lookup and a parse, and RuneLite already holds the saved values in memory.
 */
@Singleton
public class SafeguardSettings
{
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
		private final Map<SafeguardDefinition, String> keys = new ConcurrentHashMap<>();

		public String key(SafeguardDefinition boss)
		{
			return keys.computeIfAbsent(boss, b -> b.fill(keyTemplate));
		}
	}

	@Inject
	private ConfigManager configManager;

	public SafeguardAccountType logoutMode(SafeguardDefinition boss) { return read(boss, Setting.LOGOUT_MODE); }
	public SafeguardAccountType sixHourMode(SafeguardDefinition boss) { return read(boss, Setting.SIX_HOUR_MODE); }
	public int sixHourWarningTicks(SafeguardDefinition boss) { return read(boss, Setting.SIX_HOUR_WARNING_TICKS); }
	public boolean displayBugInfo(SafeguardDefinition boss) { return read(boss, Setting.DISPLAY_BUG_INFO); }
	public boolean displayFixInfo(SafeguardDefinition boss) { return read(boss, Setting.DISPLAY_FIX_INFO); }
	public boolean displayLogoutSetting(SafeguardDefinition boss) { return read(boss, Setting.DISPLAY_LOGOUT_SETTING); }
	public Color highlightColor(SafeguardDefinition boss) { return read(boss, Setting.HIGHLIGHT_COLOR); }
	public String logoutBugMessage(SafeguardDefinition boss) { return read(boss, Setting.MESSAGE); }

	/** Hides the boss's "has been fixed" notice, as unticking 'Display Fix Info' does. */
	public void hideFixInfo(SafeguardDefinition boss)
	{
		configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, Setting.DISPLAY_FIX_INFO.key(boss), false);
	}

	@SuppressWarnings("unchecked")
	private <T> T read(SafeguardDefinition boss, Setting setting)
	{
		String key = setting.key(boss);
		// Text is read as saved: the typed read treats an emptied text box as never saved, where the config
		// interface, and so the settings screen, keeps it empty.
		Object saved = setting.type == String.class
			? configManager.getConfiguration(EscapeCrystalNotifyConfig.GROUP, key)
			: configManager.getConfiguration(EscapeCrystalNotifyConfig.GROUP, key, setting.type);
		return (T) (setting.type.isInstance(saved) ? saved : setting.defaultValue);
	}
}
