package com.escapecrystalnotify;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.safeguard.SafeguardBoss;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import java.lang.reflect.Proxy;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * The safeguard rules on their own: when a Doom floor counts as cleared, when each boss's lobby panel shows,
 * and when the six-hour warning applies, including the developer override of the login time.
 */
public class SafeguardRulesTest
{
	private static final int DOOM_REGION = 5269;
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final Settings settings = new Settings();

	private static final class Settings implements EscapeCrystalNotifyConfig
	{
		SafeguardAccountType logout = SafeguardAccountType.DISABLED;
		SafeguardAccountType sixHour = SafeguardAccountType.DISABLED;
		boolean bugInfo;
		boolean fixInfo;
		boolean logoutSetting;
		int loginOverride = -1;

		@Override public SafeguardAccountType leviathanLogoutSafeguardMode() { return logout; }
		@Override public SafeguardAccountType leviathanSixHourMode() { return sixHour; }
		@Override public boolean displayLeviathanBugInfo() { return bugInfo; }
		@Override public boolean displayLeviathanFixInfo() { return fixInfo; }
		@Override public boolean displayLeviathanLogoutSetting() { return logoutSetting; }
		@Override public int leviathanSixHourWarningTicks() { return 100; }
		@Override public int ticksSinceLoginOverride() { return loginOverride; }
	}

	public SafeguardRulesTest() throws Exception
	{
		CrystalTestSupport.installDefault(plugin);
		PluginTestSupport.set(plugin, "config", settings);
		PluginTestSupport.set(plugin, "developerMode", false);
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
	}

	@Test
	public void aDoomFloorIsClearedByItsBurrowHoleAndNotByOtherObjects() throws Exception
	{
		PluginTestSupport.set(plugin, "currentRegionId", DOOM_REGION);
		monitor().onGameObjectSpawned(object(ObjectID.DOM_DESCEND_HOLE + 1000));
		assertFalse(monitor().isDoomFloorCleared());
		monitor().onGameObjectSpawned(object(ObjectID.DOM_DESCEND_HOLE));
		assertTrue(monitor().isDoomFloorCleared());

		monitor().onNpcSpawned(npc(NpcID.DOM_BOSS + 1000));
		assertTrue("Another NPC on the floor", monitor().isDoomFloorCleared());
		monitor().onNpcSpawned(npc(NpcID.DOM_BOSS_SHIELDED));
		assertFalse("Doom is back on the next floor", monitor().isDoomFloorCleared());
		monitor().onGameObjectSpawned(object(ObjectID.DOM_DESCEND_HOLE_UNIQUE));
		assertTrue(monitor().isDoomFloorCleared());
	}

	/** Outside the Doom regions nothing about Doom is tracked, and any NPC spawn there counts as cleared. */
	@Test
	public void outsideDoomItsHoleAndNpcsDoNothing() throws Exception
	{
		PluginTestSupport.set(plugin, "currentRegionId", 1234);
		monitor().onNpcSpawned(npc(NpcID.DOM_BOSS));
		assertTrue(monitor().isDoomFloorCleared());
		PluginTestSupport.set(plugin, "doomFloorCleared", false);
		monitor().onGameObjectSpawned(object(ObjectID.DOM_DESCEND_HOLE));
		assertFalse(monitor().isDoomFloorCleared());
	}

	@Test
	public void theLobbyPanelShowsOnlyWhenOneOfItsPartsIsOn() throws Exception
	{
		PluginTestSupport.set(plugin, "currentChunkId", SafeguardBoss.LEVIATHAN.getLobbyChunkIds().iterator().next());
		assertNull("Nothing switched on", monitor().getPanelBoss());

		settings.fixInfo = true;
		assertEquals(SafeguardBoss.LEVIATHAN, monitor().getPanelBoss());
		settings.fixInfo = false;

		settings.bugInfo = true;
		assertNull("Bug info needs the safeguard selected", monitor().getPanelBoss());
		settings.logout = SafeguardAccountType.HC_ONLY;
		assertEquals(SafeguardBoss.LEVIATHAN, monitor().getPanelBoss());
		settings.bugInfo = false;
		assertNull(monitor().getPanelBoss());
		settings.logoutSetting = true;
		assertEquals(SafeguardBoss.LEVIATHAN, monitor().getPanelBoss());
		settings.logoutSetting = false;

		settings.sixHour = SafeguardAccountType.ALWAYS;
		PluginTestSupport.loggedInForTicks(plugin, 100);
		assertEquals("The six-hour warning alone", SafeguardBoss.LEVIATHAN, monitor().getPanelBoss());
		assertEquals(SafeguardBoss.LEVIATHAN, monitor().getLobbySixHourWarning());

		PluginTestSupport.set(plugin, "currentChunkId", 1);
		assertNull("Outside the lobby", monitor().getPanelBoss());
		assertNull(monitor().getLobbySixHourWarning());
	}

	@Test
	public void theSixHourWarningNeedsItsModeAndTheTime() throws Exception
	{
		PluginTestSupport.loggedInForTicks(plugin, 100);
		assertTrue(monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
		assertFalse("Mode off", monitor().isSixHourWarningShown(SafeguardBoss.LEVIATHAN));
		settings.sixHour = SafeguardAccountType.HC_ONLY;
		assertTrue(monitor().isSixHourWarningShown(SafeguardBoss.LEVIATHAN));
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.NON_HARDCORE);
		assertFalse("Hardcore only", monitor().isSixHourWarningShown(SafeguardBoss.LEVIATHAN));
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
		PluginTestSupport.loggedInForTicks(plugin, 99);
		assertFalse("Not yet", monitor().isSixHourWarningShown(SafeguardBoss.LEVIATHAN));
	}

	/**
	 * RuneLite gives no way to read the login time, so a plugin started part way through a login counts from its
	 * own start. Before it starts there is no session to count.
	 */
	@Test
	public void startedPartWayThroughALoginItCountsFromItsOwnStart() throws Exception
	{
		PluginTestSupport.set(plugin, "loginTime", null);
		assertFalse("Before the plugin starts", monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));

		TestClock clock = new TestClock();
		PluginTestSupport.set(plugin, "clock", clock);
		PluginTestSupport.component(plugin, com.escapecrystalnotify.account.monitors.SessionMonitor.class).startUp();
		assertFalse("Just started", monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
		clock.advance(java.time.Duration.ofMillis(100 * 600));
		assertTrue("The warning time after the plugin started", monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
	}

	/** The warning follows wall time, so it comes on time even when no ticks arrive, as while disconnected. */
	@Test
	public void theWarningFollowsTheClockNotTheTicks() throws Exception
	{
		TestClock clock = PluginTestSupport.loggedInForTicks(plugin, 0);
		assertFalse(monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
		clock.advance(java.time.Duration.ofMillis(100 * 600 - 1));
		assertFalse("One millisecond short", monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
		clock.advance(java.time.Duration.ofMillis(1));
		assertTrue(monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
	}

	/** The login time override is for testing: it only applies in a developer build, and -1 turns it off. */
	@Test
	public void theLoginOverrideOnlyAppliesInDeveloperMode() throws Exception
	{
		settings.loginOverride = 100;
		PluginTestSupport.loggedInForTicks(plugin, 0);
		assertFalse(monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
		PluginTestSupport.set(plugin, "developerMode", true);
		assertTrue(monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
		settings.loginOverride = 0;
		PluginTestSupport.loggedInForTicks(plugin, 100);
		assertFalse("An override of 0 is used too", monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
		settings.loginOverride = -1;
		assertTrue("Off at -1", monitor().isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
	}

	@Test
	public void eachBossNamesItselfInItsNotices()
	{
		assertEquals("WARNING: LEVIATHAN BUG", SafeguardBoss.LEVIATHAN.getBugHeader());
		assertEquals("DOOM BUG FIXED", SafeguardBoss.DOOM.getFixedHeader());
		assertTrue(SafeguardBoss.DOOM.getInstructionText().contains("'Doom Safeguards'"));
		assertTrue(SafeguardBoss.LEVIATHAN.getFixInfoText().startsWith("The Leviathan logout bug"));
		assertEquals("Doom logout bug", SafeguardBoss.DOOM.getFixTarget());
		assertNull(SafeguardBoss.LEVIATHAN.getProtectedNote());
		assertEquals("Left-Click enabled between floors", SafeguardBoss.DOOM.getProtectedNote());
		assertFalse(SafeguardBoss.LEVIATHAN.displayLogoutSetting(new EscapeCrystalNotifyConfig()
		{
			@Override public boolean displayLeviathanLogoutSetting() { return false; }
		}));
		assertTrue(SafeguardBoss.LEVIATHAN.displayLogoutSetting(new EscapeCrystalNotifyConfig()
		{
			@Override public boolean displayLeviathanLogoutSetting() { return true; }
		}));
	}

	private SafeguardMonitor monitor()
	{
		return PluginTestSupport.safeguard(plugin);
	}

	private static GameObject object(int id)
	{
		return (GameObject) Proxy.newProxyInstance(GameObject.class.getClassLoader(), new Class<?>[]{GameObject.class},
			(proxy, method, args) -> method.getName().equals("getId") ? id : null);
	}

	private static NPC npc(int id)
	{
		return (NPC) Proxy.newProxyInstance(NPC.class.getClassLoader(), new Class<?>[]{NPC.class},
			(proxy, method, args) -> method.getName().equals("getId") ? id : null);
	}
}
