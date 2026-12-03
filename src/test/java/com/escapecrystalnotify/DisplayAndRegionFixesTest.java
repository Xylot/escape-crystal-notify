package com.escapecrystalnotify;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.OverlayDisplayType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.TestingZulrahDiary;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.crystal.overlays.infobox.CrystalInfoBox;
import com.escapecrystalnotify.location.areas.RegionTargets;
import com.escapecrystalnotify.notification.NotificationMonitor;
import com.escapecrystalnotify.util.Ticks;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static org.junit.Assert.*;

public class DisplayAndRegionFixesTest
{
	private static final int ZULRAH = 9007;
	private static final int ZULRAH_ENTRANCE = 8751;

	private final Map<Integer, Integer> varbits = new HashMap<>();
	private TestingZulrahDiary diaryOverride = TestingZulrahDiary.DEFAULT;
	private EscapeCrystalNotifyPlugin targetsPlugin;

	@Test
	public void minutesAndSecondsCountDownWhileActiveAndShowTheSettingWhileInactive() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		CrystalStatusText text = PluginTestSupport.statusText(plugin);
		// Set to 100 ticks (60s), with 50 ticks (30s) left.
		CrystalTestSupport.updateState(plugin, s -> s.withPlayer(true).active(true)
			.inactivityTicks(100).expectedTicksUntilTeleport(50));

		assertEquals("00:30", text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.SECONDS_MMSS, "Tele"));
		assertEquals("30s", text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.SECONDS, "Tele"));

		CrystalTestSupport.updateState(plugin, s -> s.active(false));
		assertEquals("01:00", text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.SECONDS_MMSS, "Tele"));
	}

	@Test
	public void notificationThresholdUsesTheNotificationTimeFormat() throws Exception
	{
		assertThreshold(InactivityTimeFormat.SECONDS, InactivityTimeFormat.GAME_TICKS, 17, "10 seconds");
		assertThreshold(InactivityTimeFormat.SECONDS_MMSS, InactivityTimeFormat.GAME_TICKS, 17, "10 seconds");
		assertThreshold(InactivityTimeFormat.GAME_TICKS, InactivityTimeFormat.SECONDS, 10, "10 ticks");
	}

	@Test
	public void secondsConvertToTheNearestTick()
	{
		assertEquals(17, Ticks.toTicks(10));
		assertEquals(100, Ticks.toTicks(60));
		assertEquals(60, Ticks.toSeconds(Ticks.toTicks(60)));
	}

	@Test
	public void infoBoxTooltipFollowsTheCurrentSetting() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		CrystalInfoBox box = new CrystalInfoBox(0, null, plugin, new EscapeCrystalNotifyConfig() {},
			PluginTestSupport.statusText(plugin), PluginTestSupport.visibility(plugin));
		CrystalTestSupport.updateState(plugin, s -> s.withPlayer(true).active(true).inactivityTicks(100));
		assertTrue(box.getTooltip(), box.getTooltip().contains("60 seconds / 100 ticks"));

		CrystalTestSupport.updateState(plugin, s -> s.inactivityTicks(50));
		assertTrue(box.getTooltip(), box.getTooltip().contains("30 seconds / 50 ticks"));
	}

	@Test
	public void zulrahWithTheDiaryIsSafeUntilTheFreeReviveIsUsed() throws Exception
	{
		RegionTargets targets = targets(true, true, "");
		for (int region : new int[]{ZULRAH, ZULRAH_ENTRANCE})
		{
			zulrah(true, false);
			assertFalse(targets.isTargetRegion(region));
			zulrah(true, true);
			assertTrue(targets.isTargetRegion(region));
			zulrah(false, false);
			assertTrue("Without the diary the region is dangerous", targets.isTargetRegion(region));
		}
		zulrah(true, false);
		assertTrue("With the setting off", targets(false, true, "").isTargetRegion(ZULRAH));
	}

	@Test
	public void usedZulrahReviveNeverOverridesTheRegionSettings() throws Exception
	{
		zulrah(true, true);
		assertFalse("Bosses switched off", targets(true, false, "").isTargetRegion(ZULRAH));
		RegionTargets excluded = targets(true, true, ZULRAH + "," + ZULRAH_ENTRANCE);
		assertFalse(excluded.isTargetRegion(ZULRAH));
		assertFalse(excluded.isTargetRegion(ZULRAH_ENTRANCE));
		// Checking the region must not change the settings-based targets.
		RegionTargets targets = targets(true, true, "");
		targets.isTargetRegion(ZULRAH);
		zulrah(true, false);
		targets.isTargetRegion(ZULRAH);
		assertTrue(targets.getTargetRegionIds().contains(ZULRAH));
	}

	/** The testing override stands in for the varbits, but only in a developer build. */
	@Test
	public void theZulrahTestingOverrideOnlyAppliesInDeveloperMode() throws Exception
	{
		zulrah(false, false);
		diaryOverride = TestingZulrahDiary.REVIVE_UNUSED;
		RegionTargets targets = targets(true, true, "");
		assertTrue("Not a developer build", targets.isTargetRegion(ZULRAH));
		PluginTestSupport.set(targetsPlugin, "developerMode", true);
		assertFalse(targets.isTargetRegion(ZULRAH));
		diaryOverride = TestingZulrahDiary.REVIVE_USED;
		zulrah(true, false);
		assertTrue("The override wins over the varbits", targets.isTargetRegion(ZULRAH));
		diaryOverride = TestingZulrahDiary.DEFAULT;
		assertFalse("Back to the varbits", targets.isTargetRegion(ZULRAH));
	}

	private void zulrah(boolean diary, boolean reviveUsed)
	{
		varbits.put(VarbitID.WESTERN_DIARY_ELITE_COMPLETE, diary ? 1 : 0);
		varbits.put(VarbitID.ZULRAH_REVIVE, reviveUsed ? 1 : 0);
	}

	private static void assertThreshold(InactivityTimeFormat notificationFormat, InactivityTimeFormat widgetFormat,
		int expectedTicks, String expectedText) throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public int notifyTimeUntilTeleportThreshold() { return 10; }
			@Override public InactivityTimeFormat notificationInactivityTimeFormat() { return notificationFormat; }
			@Override public InactivityTimeFormat onScreenWidgetInactivityTimeFormat() { return widgetFormat; }
		});
		NotificationMonitor notifications = PluginTestSupport.component(plugin, NotificationMonitor.class);
		notifications.refreshNotificationSettings();
		assertEquals(notificationFormat.name(), expectedTicks, notifications.getTimeRemainingThresholdTicks());
		assertEquals("Your escape crystal will teleport you in " + expectedText + "!",
			PluginTestSupport.get(plugin, "notifyTimeRemainingThresholdMessage"));
	}

	private RegionTargets targets(boolean diaryExclusion, boolean bosses, String excluded) throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean excludeZulrahWithEliteDiary() { return diaryExclusion; }
			@Override public boolean displayBosses() { return bosses; }
			@Override public String excludeRegionIds() { return excluded; }
			@Override public TestingZulrahDiary testingZulrahDiaryOverride() { return diaryOverride; }
		});
		PluginTestSupport.set(plugin, "developerMode", false);
		PluginTestSupport.set(plugin, "client", Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class},
			(proxy, method, args) -> method.getName().equals("getVarbitValue") ? varbits.getOrDefault((Integer) args[0], 0) : null));
		RegionTargets targets = PluginTestSupport.component(plugin, RegionTargets.class);
		targets.refresh(HardcoreType.STANDARD_HARDCORE, Set.of());
		this.targetsPlugin = plugin;
		return targets;
	}
}
