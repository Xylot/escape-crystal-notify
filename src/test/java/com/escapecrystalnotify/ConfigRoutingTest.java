package com.escapecrystalnotify;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.events.ConfigChanged;
import org.junit.Test;
import static org.junit.Assert.*;

public class ConfigRoutingTest
{
	/**
	 * Every setting of this plugin rebuilds everything worked out from the settings, so no setting can be left
	 * out of the refresh, including ones added later.
	 */
	@Test
	public void everyDeclaredSettingRefreshesEverything() throws Exception
	{
		int checked = 0;
		for (Method method : EscapeCrystalNotifyConfig.class.getDeclaredMethods())
		{
			ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item == null) continue;
			Fixture f = new Fixture();
			f.change(item.keyName());
			assertTrue(item.keyName(), f.settings.regionReads > 0);
			assertTrue(item.keyName(), f.settings.notificationReads > 0);
			checked++;
		}
		assertTrue("Every setting was checked", checked > 100);
	}

	@Test
	public void aChangedSettingIsUsedStraightAway() throws Exception
	{
		Fixture f = new Fixture();
		f.change("includeRegionIds");
		assertTrue(((java.util.Set<?>) get(f.plugin, "targetRegionIds")).contains(12345));
		assertEquals("Your escape crystal will teleport you in 42 ticks!",
			get(f.plugin, "notifyTimeRemainingThresholdMessage"));
	}

	/**
	 * Settings change on the thread that changed them, but the region and notification settings are read on the
	 * client thread, so they are rebuilt there, not straight away.
	 */
	@Test
	public void theRegionAndNotificationRefreshWaitsForTheClientThread() throws Exception
	{
		Fixture f = new Fixture();
		java.util.List<Runnable> queued = new java.util.ArrayList<>();
		net.runelite.client.callback.ClientThread thread = org.mockito.Mockito.mock(net.runelite.client.callback.ClientThread.class);
		org.mockito.Mockito.doAnswer(call -> queued.add(call.getArgument(0))).when(thread)
			.invoke(org.mockito.ArgumentMatchers.any(Runnable.class));
		set(f.plugin, "clientThread", thread);

		f.change("includeRegionIds");
		assertEquals("Not on the settings thread", 0, f.settings.regionReads);
		assertEquals(0, f.settings.notificationReads);
		assertEquals(1, queued.size());

		queued.get(0).run();
		assertTrue(f.settings.regionReads > 0);
		assertTrue(f.settings.notificationReads > 0);
		assertTrue(((java.util.Set<?>) get(f.plugin, "targetRegionIds")).contains(12345));
	}

	/** A maximum crystal setting changes with every spinner step; only the side panel needs it. */
	@Test
	public void aMaximumCrystalSettingOnlyRefreshesTheSidePanel() throws Exception
	{
		Fixture f = new Fixture();
		f.change(com.escapecrystalnotify.location.entrances.thresholds.WarningThresholds.PREFIX + "BOSS_ZULRAH");
		assertEquals(0, f.settings.regionReads);
		assertEquals(0, f.settings.notificationReads);
	}

	@Test
	public void aProfileSwitchRefreshesEverything() throws Exception
	{
		Fixture f = new Fixture();
		// The crystal monitor hands its own profile reset to the client thread.
		CrystalTestSupport.install(f.plugin, new com.escapecrystalnotify.crystal.monitors.CrystalMonitor(null,
			org.mockito.Mockito.mock(net.runelite.client.callback.ClientThread.class), null, (group, key) -> null));
		f.plugin.onProfileChanged(new net.runelite.client.events.ProfileChanged());
		assertTrue(f.settings.regionReads > 0);
		assertTrue(f.settings.notificationReads > 0);
	}

	@Test
	public void fullRefreshStillUpdatesAllCachesAndOtherGroupsAreIgnored() throws Exception
	{
		Fixture f = new Fixture();
		ConfigChanged event = new ConfigChanged();
		event.setGroup("anotherPlugin");
		event.setKey("includeRegionIds");
		f.plugin.onConfigChanged(event);
		assertEquals(0, f.settings.regionReads);
		assertEquals(0, f.settings.notificationReads);
		f.plugin.onConfigChanged(null);
		assertTrue(f.settings.regionReads > 0);
		assertTrue(f.settings.notificationReads > 0);
	}

	private static class Settings implements EscapeCrystalNotifyConfig
	{
		int regionReads, notificationReads;
		@Override public boolean displayBosses() { regionReads++; return true; }
		@Override public String includeRegionIds() { return "12345"; }
		@Override public int notifyTimeUntilTeleportThreshold() { notificationReads++; return 42; }
		@Override public InactivityTimeFormat notificationInactivityTimeFormat() { return InactivityTimeFormat.GAME_TICKS; }
	}

	private static class Fixture
	{
		final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		final Settings settings = new Settings();
		Fixture() throws Exception
		{
			set(plugin, "config", settings);
		}
		void change(String key)
		{
			ConfigChanged event = new ConfigChanged();
			event.setGroup(EscapeCrystalNotifyConfig.GROUP);
			event.setKey(key);
			plugin.onConfigChanged(event);
		}
	}

	private static Object get(Object target, String name) throws Exception
	{
		if (target instanceof EscapeCrystalNotifyPlugin) return PluginTestSupport.get((EscapeCrystalNotifyPlugin) target, name);
		Field field = target.getClass().getDeclaredField(name);
		field.setAccessible(true);
		return field.get(target);
	}

	private static void set(Object target, String name, Object value) throws Exception
	{
		if (target instanceof EscapeCrystalNotifyPlugin) { PluginTestSupport.set((EscapeCrystalNotifyPlugin) target, name, value); return; }
		Field field = target.getClass().getDeclaredField(name);
		field.setAccessible(true);
		field.set(target, value);
	}
}
