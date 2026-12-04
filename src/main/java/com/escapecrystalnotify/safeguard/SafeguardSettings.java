package com.escapecrystalnotify.safeguard;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.google.common.primitives.Primitives;
import java.awt.Color;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigManager;

/**
 * Each safeguarded boss's settings, read through the config interface method declared with the key its
 * {@link Setting} template gives for that boss: Doom's {@code {name}SixHourMode} is {@code doomSixHourMode}, read
 * with {@code doomSixHourMode()}. The config interface declares every key, as RuneLite builds the settings screen from
 * it, so the methods are found by their keys once. Reading through them means RuneLite keeps each value between
 * reads and clears it when the settings change, like every other setting, though the panel, entrance highlight and
 * logout menu read these every frame. A key never saved reads as the method's default.
 */
@Singleton
public class SafeguardSettings
{
	/** Each boss's settings: the key template, filled in by {@link SafeguardDefinition#fill}, and its type. */
	@RequiredArgsConstructor
	public enum Setting
	{
		LOGOUT_MODE("{name}LogoutSafeguardMode", SafeguardAccountType.class),
		DISPLAY_BUG_INFO("display{Name}BugInfo", Boolean.class),
		DISPLAY_FIX_INFO("display{Name}FixInfo", Boolean.class),
		DISPLAY_LOGOUT_SETTING("display{Name}LogoutSetting", Boolean.class),
		SIX_HOUR_MODE("{name}SixHourMode", SafeguardAccountType.class),
		HIGHLIGHT_COLOR("{name}LogoutBugHighlightColor", Color.class),
		MESSAGE("{name}LogoutBugMessage", String.class),
		SIX_HOUR_WARNING_TICKS("{name}SixHourWarningTicks", Integer.class);

		private final String keyTemplate;
		@Getter
		private final Class<?> type;

		public String key(SafeguardDefinition boss) { return boss.fill(keyTemplate); }
	}

	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private ConfigManager configManager;

	/** Each boss's config method for each setting, found by key the first time a setting is read. */
	private Map<SafeguardDefinition, Map<Setting, Method>> methods;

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
		if (methods == null) methods = findMethods();
		try
		{
			return (T) methods.get(boss).get(setting).invoke(config);
		}
		catch (IllegalAccessException e)
		{
			throw new IllegalStateException(e);
		}
		catch (InvocationTargetException e)
		{
			throw new IllegalStateException(e.getCause());
		}
	}

	/**
	 * Finds each boss's config method for each setting by its key. Fails when one is missing or of another type,
	 * which the config generator's test also catches before release.
	 */
	static Map<SafeguardDefinition, Map<Setting, Method>> findMethods()
	{
		Map<String, Method> declared = new HashMap<>();
		for (Method method : EscapeCrystalNotifyConfig.class.getDeclaredMethods())
		{
			ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item != null) declared.put(item.keyName(), method);
		}
		Map<SafeguardDefinition, Map<Setting, Method>> methods = new HashMap<>();
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			Map<Setting, Method> settings = new EnumMap<>(Setting.class);
			for (Setting setting : Setting.values())
			{
				String key = setting.key(boss);
				Method method = declared.get(key);
				if (method == null || Primitives.wrap(method.getReturnType()) != setting.type)
				{
					throw new IllegalStateException("No " + setting.type.getSimpleName() + " setting has the key " + key);
				}
				settings.put(setting, method);
			}
			methods.put(boss, settings);
		}
		return methods;
	}
}
