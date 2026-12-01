package com.escapecrystalnotify;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.TestingAccountType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.TestingZulrahDiary;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import java.lang.reflect.Proxy;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Quest;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * The account rules (hardcore type, the elite diary, the Zulrah revive and quests), when a login starts a new
 * session, and the teleport-disabled regions that a quest can lift.
 */
public class AccountAndLocationRulesTest
{
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final Map<Integer, Integer> varbits = new HashMap<>();
	private final EnumSet<WorldType> worldTypes = EnumSet.of(WorldType.MEMBERS);
	/** The state the quest script reports: 2 finished, 1 not started, anything else in progress. */
	private int questState = 1;
	private final Overrides config = new Overrides();

	private static final class Overrides implements EscapeCrystalNotifyConfig
	{
		TestingAccountType accountType = TestingAccountType.DEFAULT;
		TestingZulrahDiary diary = TestingZulrahDiary.DEFAULT;
		boolean displayTeleportDisabled = true;

		@Override public TestingAccountType testingAccountTypeOverride() { return accountType; }
		@Override public TestingZulrahDiary testingZulrahDiaryOverride() { return diary; }
		@Override public boolean displayTeleportDisabled() { return displayTeleportDisabled; }
	}

	public AccountAndLocationRulesTest() throws Exception
	{
		CrystalTestSupport.installDefault(plugin);
		PluginTestSupport.set(plugin, "config", config);
		PluginTestSupport.set(plugin, "developerMode", false);
		PluginTestSupport.set(plugin, "client", Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class},
			(proxy, method, args) ->
			{
				switch (method.getName())
				{
					case "getVarbitValue": return varbits.getOrDefault((Integer) args[0], 0);
					case "getWorldType": return EnumSet.copyOf(worldTypes);
					case "getIntStack": return new int[]{questState, 0, 0, 0};
					case "getStringStack": return new String[]{"", "", "", ""};
					// No local player, as while logging in.
					case "getLocalPlayer": return null;
					default: return null;
				}
			}));
	}

	@Test
	public void theAccountTypeComesFromTheWorldOrTheIronmanVarbit()
	{
		assertType(HardcoreType.NON_HARDCORE, false);
		varbits.put(VarbitID.IRONMAN, 3);
		assertType(HardcoreType.STANDARD_HARDCORE, true);
		varbits.put(VarbitID.IRONMAN, 5);
		assertType(HardcoreType.GROUP_HARDCORE, true);
		varbits.put(VarbitID.IRONMAN, 4);
		assertType(HardcoreType.NON_HARDCORE, false);
		worldTypes.add(WorldType.HARDCORE_MAIN);
		assertType(HardcoreType.HARDCORE_MAIN, true);
	}

	@Test
	public void onlyAChangeOfTypeIsReported()
	{
		assertFalse("Starts as non-hardcore", account().computeAccountTypeMetrics());
		varbits.put(VarbitID.IRONMAN, 3);
		assertTrue(account().computeAccountTypeMetrics());
		assertFalse("Unchanged", account().computeAccountTypeMetrics());
		varbits.put(VarbitID.IRONMAN, 0);
		assertTrue(account().computeAccountTypeMetrics());
	}

	@Test
	public void theDiaryAndReviveAreReadFromTheirVarbits()
	{
		account().computeAccountTypeMetrics();
		assertFalse(account().isCompletedWesternEliteDiary());
		assertFalse(account().hasDiedAtZulrah());
		varbits.put(VarbitID.WESTERN_DIARY_ELITE_COMPLETE, 1);
		varbits.put(VarbitID.ZULRAH_REVIVE, 1);
		account().computeAccountTypeMetrics();
		assertTrue(account().isCompletedWesternEliteDiary());
		assertTrue(account().hasDiedAtZulrah());
	}

	/** The testing overrides only apply in a developer build; elsewhere the real values are read. */
	@Test
	public void testingOverridesOnlyApplyInDeveloperMode() throws Exception
	{
		config.accountType = TestingAccountType.GROUP_HARDCORE;
		config.diary = TestingZulrahDiary.REVIVE_USED;
		account().computeAccountTypeMetrics();
		assertEquals(HardcoreType.NON_HARDCORE, account().getAccountType());
		assertFalse(account().isCompletedWesternEliteDiary());
		assertFalse(account().hasDiedAtZulrah());

		PluginTestSupport.set(plugin, "developerMode", true);
		account().computeAccountTypeMetrics();
		assertEquals(HardcoreType.GROUP_HARDCORE, account().getAccountType());
		assertTrue(account().isHardcoreAccountType());
		assertTrue(account().isCompletedWesternEliteDiary());
		assertTrue(account().hasDiedAtZulrah());

		config.diary = TestingZulrahDiary.REVIVE_UNUSED;
		varbits.put(VarbitID.ZULRAH_REVIVE, 1);
		account().computeAccountTypeMetrics();
		assertFalse("The override wins over the varbit", account().hasDiedAtZulrah());

		config.diary = TestingZulrahDiary.DEFAULT;
		config.accountType = TestingAccountType.DEFAULT;
		account().computeAccountTypeMetrics();
		assertTrue("Back to the real revive", account().hasDiedAtZulrah());
		assertEquals(HardcoreType.NON_HARDCORE, account().getAccountType());
	}

	@Test
	public void aQuestCountsOnlyOnceFinished()
	{
		assertFalse(account().isQuestCompleted(Quest.THE_FINAL_DAWN));
		questState = 0;
		assertFalse("In progress", account().isQuestCompleted(Quest.THE_FINAL_DAWN));
		questState = 2;
		assertTrue(account().isQuestCompleted(Quest.THE_FINAL_DAWN));
		assertFalse(account().isQuestCompleted(null));
	}

	/** Some regions only block the crystal until a quest is finished; others always do. */
	@Test
	public void aQuestCanLiftATeleportBlock()
	{
		LocationMonitor location = PluginTestSupport.location(plugin);
		assertTrue("Emissary Enforcer before The Final Dawn", location.isRegionTeleportDisabled(6807));
		assertTrue("Lunar Dreams", location.isRegionTeleportDisabled(7247));
		assertFalse("An ordinary region", location.isRegionTeleportDisabled(12850));
		questState = 2;
		assertFalse("Emissary Enforcer after The Final Dawn", location.isRegionTeleportDisabled(6807));
		assertTrue("Lunar Dreams has no quest", location.isRegionTeleportDisabled(7247));
	}

	@Test
	public void theTeleportDisabledPanelFollowsItsSetting() throws Exception
	{
		LocationMonitor location = PluginTestSupport.location(plugin);
		assertFalse(location.isTeleportDisabledPanelEnabled());
		PluginTestSupport.set(plugin, "atTeleportDisabledRegion", true);
		assertTrue(location.isAtTeleportDisabledRegion());
		assertTrue(location.isTeleportDisabledPanelEnabled());
		config.displayTeleportDisabled = false;
		assertFalse(location.isTeleportDisabledPanelEnabled());
	}

	@Test
	public void aTickWithNoPlayerChangesNothing() throws Exception
	{
		PluginTestSupport.set(plugin, "atNotifyRegionId", true);
		assertFalse(PluginTestSupport.location(plugin).computeLocationMetrics());
		assertTrue(PluginTestSupport.location(plugin).isAtNotifyRegionId());
	}

	/**
	 * A new session starts on the first login after logging in or hopping, and nowhere else. Its length is wall
	 * time, so time with no ticks, such as a lost connection, still counts.
	 */
	@Test
	public void aSessionStartsOnlyWhenALoginOrHopFinishes() throws Exception
	{
		TestClock clock = new TestClock();
		PluginTestSupport.set(plugin, "clock", clock);
		SessionMonitor session = PluginTestSupport.component(plugin, SessionMonitor.class);
		assertNull("Before the plugin starts", session.getLoginTime());
		assertNull(session.getTimeSinceLogin());
		assertEquals(-1, session.getTicksSinceLogin());

		// Started part way through a login: counted from the plugin's start, until the next login.
		session.startUp();
		assertEquals(clock.instant(), session.getLoginTime());
		assertFalse("A load while logged in", session.onGameStateChanged(GameState.LOGGED_IN));
		clock.advance(java.time.Duration.ofSeconds(30));
		session.startUp();
		assertEquals("Switched off and on again: the time already known is kept",
			java.time.Duration.ofSeconds(30), session.getTimeSinceLogin());

		assertFalse(session.onGameStateChanged(GameState.LOGGING_IN));
		assertFalse(session.onGameStateChanged(GameState.LOADING));
		assertTrue(session.onGameStateChanged(GameState.LOGGED_IN));
		assertEquals(clock.instant(), session.getLoginTime());
		assertEquals(0, session.getTicksSinceLogin());
		clock.advance(java.time.Duration.ofMillis(1300));
		assertEquals("Whole ticks, rounded down", 2, session.getTicksSinceLogin());

		assertFalse("A reload is not a login", session.onGameStateChanged(GameState.LOGGED_IN));
		assertFalse(session.onGameStateChanged(GameState.CONNECTION_LOST));
		clock.advance(java.time.Duration.ofMinutes(1));
		assertFalse("Reconnecting keeps the session", session.onGameStateChanged(GameState.LOGGED_IN));
		assertEquals("The time disconnected counts", java.time.Duration.ofMillis(61300), session.getTimeSinceLogin());

		assertFalse(session.onGameStateChanged(GameState.HOPPING));
		assertTrue("A hop is a new login", session.onGameStateChanged(GameState.LOGGED_IN));
		assertEquals(java.time.Duration.ZERO, session.getTimeSinceLogin());
	}

	private AccountMonitor account()
	{
		return PluginTestSupport.account(plugin);
	}

	private void assertType(HardcoreType expected, boolean hardcore)
	{
		account().computeAccountTypeMetrics();
		assertEquals(expected, account().getAccountType());
		assertEquals(hardcore, account().isHardcoreAccountType());
	}
}
