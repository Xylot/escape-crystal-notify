package com.escapecrystalnotify;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.TestingAccountType;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.location.areas.AreaBuilder;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.monitors.SelectedRegions;
import java.lang.reflect.Proxy;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * The account rules (hardcore type and quests), when a login starts a new
 * session, and the teleport-disabled regions that a quest can lift.
 */
public class AccountAndLocationRulesTest
{
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final Map<Integer, Integer> varbits = new HashMap<>();
	private final EnumSet<WorldType> worldTypes = EnumSet.of(WorldType.MEMBERS);
	/** The state the quest script reports: 2 finished, 1 not started, anything else in progress. */
	private int questState = 1;
	private boolean localPlayer;
	private final Overrides config = new Overrides();

	private static final class Overrides implements EscapeCrystalNotifyConfig
	{
		TestingAccountType accountType = TestingAccountType.DEFAULT;
		boolean displayTeleportDisabled = true;

		@Override public TestingAccountType testingAccountTypeOverride() { return accountType; }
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
					// No local player, as while logging in, unless a test says otherwise.
					case "getLocalPlayer": return localPlayer
						? Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (p, m, a) -> null) : null;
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
		assertFalse("Starts as non-hardcore", account().update());
		varbits.put(VarbitID.IRONMAN, 3);
		assertTrue(account().update());
		assertFalse("Unchanged", account().update());
		varbits.put(VarbitID.IRONMAN, 0);
		assertTrue(account().update());
	}

	/** The testing overrides only apply in a developer build; elsewhere the real values are read. */
	@Test
	public void testingOverridesOnlyApplyInDeveloperMode() throws Exception
	{
		config.accountType = TestingAccountType.GROUP_HARDCORE;
		account().update();
		assertEquals(HardcoreType.NON_HARDCORE, account().getAccountType());

		PluginTestSupport.set(plugin, "developerMode", true);
		account().update();
		assertEquals(HardcoreType.GROUP_HARDCORE, account().getAccountType());
		assertTrue(account().isHardcoreAccountType());

		config.accountType = TestingAccountType.DEFAULT;
		account().update();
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

	/**
	 * An area marked untilQuestCompleted() is left out once its quest is done: its region stops blocking the
	 * crystal and stops being selected, while areas without a quest are unchanged. The account reads its watched
	 * quests only when told to, and only with a local player.
	 */
	@Test
	public void aCompletedQuestRemovesItsArea()
	{
		LocationMonitor location = PluginTestSupport.location(plugin);
		SelectedRegions selectedRegions = PluginTestSupport.component(plugin, SelectedRegions.class);
		account().watchQuests(Set.of(Quest.THE_FINAL_DAWN));
		questState = 2;
		assertFalse("No local player yet", account().update());
		assertTrue(account().getCompletedQuests().isEmpty());
		selectedRegions.refresh(HardcoreType.STANDARD_HARDCORE, account().getCompletedQuests());
		assertTrue("Emissary Enforcer before The Final Dawn", location.isRegionTeleportDisabled(6807));
		assertTrue(selectedRegions.getSelectedRegionIds().contains(6807));
		assertTrue("Lunar Dreams", location.isRegionTeleportDisabled(7247));
		assertFalse("An ordinary region", location.isRegionTeleportDisabled(12850));

		localPlayer = true;
		assertTrue("Read once there is a local player", account().update());
		assertEquals(Set.of(Quest.THE_FINAL_DAWN), account().getCompletedQuests());
		questState = 1;
		assertFalse("Not read again until told to", account().update());
		assertEquals(Set.of(Quest.THE_FINAL_DAWN), account().getCompletedQuests());
		questState = 2;
		selectedRegions.refresh(HardcoreType.STANDARD_HARDCORE, account().getCompletedQuests());
		assertFalse("Emissary Enforcer after The Final Dawn", location.isRegionTeleportDisabled(6807));
		assertFalse("No longer selected", selectedRegions.getSelectedRegionIds().contains(6807));
		assertTrue("Lunar Dreams has no quest", location.isRegionTeleportDisabled(7247));
		assertTrue(selectedRegions.getSelectedRegionIds().contains(7247));

		questState = 1;
		account().readQuestsSoon();
		assertTrue("Another account logged in", account().update());
		assertTrue(account().getCompletedQuests().isEmpty());
	}

	/** Only rules worked out from the areas still considered may be combined with a quest. */
	@Test
	public void aQuestAreaRejectsRulesThatCannotFollowIt()
	{
		AreaBuilder.dungeon("Quest only").untilQuestCompleted(Quest.THE_FINAL_DAWN).regions(1).build("QUEST_ONLY", null, null);
		try
		{
			AreaBuilder.dungeon("Quest and floor").untilQuestCompleted(Quest.THE_FINAL_DAWN).onPlane(1).regions(1)
				.build("QUEST_AND_FLOOR", null, null);
			fail("A plane rule is a fixed table");
		}
		catch (IllegalStateException expected)
		{
			assertTrue(expected.getMessage(), expected.getMessage().contains("a plane rule"));
		}
	}

	@Test
	public void aTickWithNoPlayerChangesNothing() throws Exception
	{
		PluginTestSupport.set(plugin, "inWarningRegion", true);
		assertFalse(PluginTestSupport.location(plugin).update());
		assertTrue(PluginTestSupport.location(plugin).getState().isInWarningRegion());
	}

	/**
	 * A session starts when the plugin starts and on the first login after logging in or hopping, and nowhere else.
	 * Logging out or hopping ends it. Its length is wall time, so time with no ticks, such as a lost connection,
	 * still counts.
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
		assertEquals("Switched off and on again: counted afresh, as the player may have logged out meanwhile",
			java.time.Duration.ZERO, session.getTimeSinceLogin());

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
		assertNull("Hopping ends the session", session.getTimeSinceLogin());
		clock.advance(java.time.Duration.ofSeconds(5));
		assertTrue("A hop is a new login", session.onGameStateChanged(GameState.LOGGED_IN));
		assertEquals(java.time.Duration.ZERO, session.getTimeSinceLogin());

		clock.advance(java.time.Duration.ofHours(1));
		assertFalse(session.onGameStateChanged(GameState.LOGIN_SCREEN));
		assertNull("Logging out ends the session", session.getTimeSinceLogin());
		assertEquals(-1, session.getTicksSinceLogin());
		assertFalse(session.onGameStateChanged(GameState.LOGGING_IN));
		clock.advance(java.time.Duration.ofSeconds(5));
		assertTrue(session.onGameStateChanged(GameState.LOGGED_IN));
		assertEquals("Counted from the new login", java.time.Duration.ZERO, session.getTimeSinceLogin());
	}

	/** The plugin hears nothing while switched off, so it forgets the player's location when it starts again. */
	@Test
	public void startingForgetsTheLocationFromBeforeTheStop() throws Exception
	{
		PluginTestSupport.set(plugin, "inWarningRegion", true);
		PluginTestSupport.location(plugin).reset();
		assertSame(com.escapecrystalnotify.location.monitors.LocationState.INITIAL, PluginTestSupport.location(plugin).getState());
		assertNull(PluginTestSupport.location(plugin).getCurrentPlayer());
	}

	private AccountMonitor account()
	{
		return PluginTestSupport.account(plugin);
	}

	private void assertType(HardcoreType expected, boolean hardcore)
	{
		account().update();
		assertEquals(expected, account().getAccountType());
		assertEquals(hardcore, account().isHardcoreAccountType());
	}
}
