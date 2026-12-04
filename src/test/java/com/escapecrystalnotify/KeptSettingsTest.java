package com.escapecrystalnotify;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.OverlayDisplayType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import com.escapecrystalnotify.safeguard.SafeguardSettings.Setting;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * The safeguard settings and crystal limits are read every frame, so each value is kept between reads. A change to
 * the plugin's settings, a profile switch, and the plugin's own writes clear them, so a change is never missed.
 */
public class KeptSettingsTest
{
	private static final SafeguardDefinition LEVIATHAN = SupportedAreas.BOSS_THE_LEVIATHAN.definition().getSafeguard();
	private static final AreaDefinition ARAXXOR = SupportedAreas.BOSS_ARAXXOR.definition();

	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final Map<String, Object> saved = new HashMap<>();
	private final AtomicInteger safeguardReads = new AtomicInteger();
	private final Map<String, String> limitsSaved = new HashMap<>();
	private final AtomicInteger limitReads = new AtomicInteger();

	@Before
	public void setUp() throws Exception
	{
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		ConfigManager manager = mock(ConfigManager.class);
		doAnswer(call ->
		{
			safeguardReads.incrementAndGet();
			return saved.get(call.<String>getArgument(1));
		}).when(manager).getConfiguration(eq(EscapeCrystalNotifyConfig.GROUP), anyString(), any(java.lang.reflect.Type.class));
		doAnswer(call -> saved.put(call.getArgument(1), call.getArgument(2)))
			.when(manager).setConfiguration(eq(EscapeCrystalNotifyConfig.GROUP), anyString(), any(Object.class));
		PluginTestSupport.set(plugin, "configManager", manager);
		PluginTestSupport.set(plugin, "limits", new CrystalLimits(key ->
		{
			limitReads.incrementAndGet();
			return limitsSaved.get(key);
		}, (key, value) -> limitsSaved.put(key, value.toString()), () -> limitsSaved));
	}

	@Test
	public void aSafeguardSettingIsReadOnceUntilTheSettingsChange()
	{
		saved.put(Setting.LOGOUT_MODE.key(LEVIATHAN), SafeguardAccountType.ALWAYS);
		assertEquals(SafeguardAccountType.ALWAYS, settings().logoutMode(LEVIATHAN));
		assertEquals(SafeguardAccountType.ALWAYS, settings().logoutMode(LEVIATHAN));
		assertEquals(1, safeguardReads.get());

		saved.put(Setting.LOGOUT_MODE.key(LEVIATHAN), SafeguardAccountType.DISABLED);
		change("anotherPlugin", "something");
		assertEquals("Another plugin's setting changes nothing here", SafeguardAccountType.ALWAYS, settings().logoutMode(LEVIATHAN));
		change(EscapeCrystalNotifyConfig.GROUP, Setting.LOGOUT_MODE.key(LEVIATHAN));
		assertEquals(SafeguardAccountType.DISABLED, settings().logoutMode(LEVIATHAN));
	}

	@Test
	public void aProfileSwitchClearsTheKeptSettings() throws Exception
	{
		// The crystal monitor hands its own profile reset to the client thread.
		CrystalTestSupport.install(plugin, new CrystalMonitor(null, mock(ClientThread.class), null, (group, key) -> null));
		limitsSaved.put(CrystalLimits.key(ARAXXOR), "9");
		assertEquals(defaultLogoutMode(), settings().logoutMode(LEVIATHAN));
		assertEquals(9, limits().get(ARAXXOR));

		saved.put(Setting.LOGOUT_MODE.key(LEVIATHAN), SafeguardAccountType.HC_ONLY);
		limitsSaved.put(CrystalLimits.key(ARAXXOR), "12");
		plugin.onProfileChanged(new ProfileChanged());
		assertEquals(SafeguardAccountType.HC_ONLY, settings().logoutMode(LEVIATHAN));
		assertEquals(12, limits().get(ARAXXOR));
	}

	@Test
	public void confirmingAFixHidesItsNoticeStraightAway()
	{
		assertTrue(settings().displayFixInfo(LEVIATHAN));
		settings().hideFixInfo(LEVIATHAN);
		assertFalse(settings().displayFixInfo(LEVIATHAN));
	}

	@Test
	public void aCrystalLimitIsReadOnceUntilItChanges()
	{
		limitsSaved.put(CrystalLimits.key(ARAXXOR), "9");
		assertEquals(9, limits().get(ARAXXOR));
		assertEquals(9, limits().get(ARAXXOR));
		assertEquals(1, limitReads.get());

		limitsSaved.put(CrystalLimits.key(ARAXXOR), "11");
		change(EscapeCrystalNotifyConfig.GROUP, CrystalLimits.key(ARAXXOR));
		assertEquals("A limit's own change clears the kept limits", 11, limits().get(ARAXXOR));

		limits().set(ARAXXOR, 14, limitsSaved);
		assertEquals("The side panel's write is used straight away", 14, limits().get(ARAXXOR));

		limitsSaved.put(CrystalLimits.key(ARAXXOR), "20");
		change(EscapeCrystalNotifyConfig.GROUP, "displayBosses");
		assertEquals("Any other setting of the plugin clears them too", 20, limits().get(ARAXXOR));
	}

	@Test
	public void theTimeTextIsFormattedOncePerCrystalState() throws Exception
	{
		CrystalTestSupport.updateState(plugin, s -> s.withPlayer(true).active(true).expectedTicksUntilTeleport(150));
		CrystalStatusText text = PluginTestSupport.statusText(plugin);
		String first = text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.SECONDS_MMSS, "");
		assertEquals("01:30", first);
		assertSame("Kept for the same state", first,
			text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.SECONDS_MMSS, ""));
		assertEquals("Each format is kept apart", "150",
			text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.GAME_TICKS, ""));

		CrystalTestSupport.updateState(plugin, s -> s.expectedTicksUntilTeleport(149));
		assertEquals("01:29", text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.SECONDS_MMSS, ""));
		assertEquals("149", text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.GAME_TICKS, ""));
	}

	private static SafeguardAccountType defaultLogoutMode()
	{
		return (SafeguardAccountType) Setting.LOGOUT_MODE.getDefaultValue();
	}

	private SafeguardSettings settings()
	{
		return PluginTestSupport.component(plugin, SafeguardSettings.class);
	}

	private CrystalLimits limits()
	{
		try
		{
			return (CrystalLimits) PluginTestSupport.get(plugin, "limits");
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
	}

	private void change(String group, String key)
	{
		ConfigChanged event = new ConfigChanged();
		event.setGroup(group);
		event.setKey(key);
		plugin.onConfigChanged(event);
	}
}
