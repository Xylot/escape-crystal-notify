package com.escapecrystalnotify.safeguard;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.location.regions.SafeguardDefinition;
import java.awt.Color;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;

/**
 * Each safeguarded boss's settings, read from {@link ConfigManager} under the key its {@link Setting} template
 * gives for that boss: Doom's {@code {name}SixHourMode} is {@code doomSixHourMode}. The config interface still
 * declares every key, since RuneLite builds the settings screen from it, and a test checks the two agree.
 * A key that has never been saved reads as its default, as the config interface would.
 */
@Singleton
public class SafeguardSettings
{
	/** Each boss's settings: the key template, filled in by {@link SafeguardDefinition#fill}, its type and its default. */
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
		private final Class<?> type;
		private final Object defaultValue;

		Setting(String keyTemplate, Class<?> type, Object defaultValue)
		{
			this.keyTemplate = keyTemplate;
			this.type = type;
			this.defaultValue = defaultValue;
		}

		public String key(SafeguardDefinition boss) { return boss.fill(keyTemplate); }
		public Class<?> getType() { return type; }
		public Object getDefaultValue() { return defaultValue; }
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

	/** True when the logout safeguard is set to anything but disabled, whatever the account type. */
	public boolean isLogoutModeSelected(SafeguardDefinition boss)
	{
		return logoutMode(boss) != SafeguardAccountType.DISABLED;
	}

	/** Hides the boss's "has been fixed" notice, as unticking 'Display Fix Info' does. */
	public void hideFixInfo(SafeguardDefinition boss)
	{
		configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, Setting.DISPLAY_FIX_INFO.key(boss), false);
	}

	@SuppressWarnings("unchecked")
	private <T> T read(SafeguardDefinition boss, Setting setting)
	{
		Object saved = configManager.getConfiguration(EscapeCrystalNotifyConfig.GROUP, setting.key(boss), setting.type);
		return (T) (saved != null ? saved : setting.defaultValue);
	}
}
