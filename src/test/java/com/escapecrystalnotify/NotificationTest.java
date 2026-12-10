package com.escapecrystalnotify;

import com.escapecrystalnotify.testing.TestClock;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.notification.NotificationMonitor;
import java.util.function.UnaryOperator;
import net.runelite.api.Player;
import net.runelite.client.Notifier;
import org.junit.Test;
import org.mockito.InOrder;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * When each notification is raised and sent: on entering a warning region, on reaching the time-remaining
 * threshold, only for enabled accounts, only around combat when required, and each once.
 */
public class NotificationTest
{
	private static final String MISSING = "You are missing an escape crystal!";
	private static final String INACTIVE = "Your escape crystal is inactive!";
	private static final String NOT_LEFT_CLICK = "Your escape crystal is not set to left click teleport!";

	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final Notifier notifier = mock(Notifier.class);
	private final Settings settings = new Settings();
	private int healthScale = 30;

	/** The settings these tests change; everything else keeps its default. */
	private static final class Settings implements EscapeCrystalNotifyConfig
	{
		boolean requireCombat = true;
		boolean notifyMissing = true;
		boolean notifyInactive = true;
		boolean notifyNonLeftClick = true;
		int threshold = 0;
		InactivityTimeFormat format = InactivityTimeFormat.SECONDS;

		@Override public boolean requireCombatForNotifications() { return requireCombat; }
		@Override public boolean notifyMissing() { return notifyMissing; }
		@Override public boolean notifyInactive() { return notifyInactive; }
		@Override public boolean notifyNonLeftClickTeleport() { return notifyNonLeftClick; }
		@Override public int notifyTimeUntilTeleportThreshold() { return threshold; }
		@Override public InactivityTimeFormat notificationInactivityTimeFormat() { return format; }
	}

	public NotificationTest() throws Exception
	{
		CrystalTestSupport.installDefault(plugin);
		PluginTestSupport.set(plugin, "config", settings);
		PluginTestSupport.set(plugin, "developerMode", false);
		PluginTestSupport.set(plugin, "notifier", notifier);
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
		Player player = answering(Player.class, (name, args) -> name.equals("getHealthScale") ? healthScale
			: name.equals("getAnimation") ? -1 : null);
		PluginTestSupport.set(plugin, "client", PluginTestSupport.fakeClient((proxy, method, args) -> method.getName().equals("getLocalPlayer") ? player : null));
		crystal(s -> s.withPlayer(true).active(true).leftClickTeleportEnabled(true).inactivityTicks(100)
			.expectedTicksUntilTeleport(100));
		monitor().refreshNotificationSettings();
	}

	@Test
	public void enteringWithoutACrystalNotifiesOnce() throws Exception
	{
		crystal(s -> s.withPlayer(false));
		enter();
		assertTrue(monitor().isNotifyMissing());
		assertFalse("The crystal is switched on", monitor().isNotifyInactive());
		monitor().sendRequestedNotifications();
		verify(notifier).notify(MISSING);
		assertFalse("Sent once", monitor().isNotifyMissing());

		stay();
		monitor().sendRequestedNotifications();
		verify(notifier).notify(MISSING);
	}

	@Test
	public void enteringWithTheCrystalOffNotifiesInactive() throws Exception
	{
		crystal(s -> s.active(false));
		enter();
		assertTrue(monitor().isNotifyInactive());
		assertFalse(monitor().isNotifyMissing());
		monitor().sendRequestedNotifications();
		verify(notifier).notify(INACTIVE);
	}

	@Test
	public void leftClickIsOnlyCheckedWhenTheCrystalIsCarried() throws Exception
	{
		crystal(s -> s.leftClickTeleportEnabled(false));
		enter();
		assertTrue(monitor().isNotifyNonLeftClickTeleport());
		monitor().sendRequestedNotifications();
		verify(notifier).notify(NOT_LEFT_CLICK);

		leave();
		crystal(s -> s.withPlayer(false));
		enter();
		assertFalse(monitor().isNotifyNonLeftClickTeleport());
	}

	/** Missing comes before inactive, one per tick; the left-click warning goes out alongside either. */
	@Test
	public void oneCrystalNotificationGoesOutPerTickInOrder() throws Exception
	{
		crystal(s -> s.withPlayer(false).active(false).leftClickTeleportEnabled(false));
		enter();
		assertFalse("Not carried, so left-click is not checked", monitor().isNotifyNonLeftClickTeleport());
		monitor().sendRequestedNotifications();
		monitor().sendRequestedNotifications();
		InOrder order = inOrder(notifier);
		order.verify(notifier).notify(MISSING);
		order.verify(notifier).notify(INACTIVE);
	}

	@Test
	public void aSwitchedOffNotificationIsNotSent() throws Exception
	{
		settings.notifyMissing = false;
		settings.notifyInactive = false;
		crystal(s -> s.withPlayer(false).active(false));
		enter();
		monitor().sendRequestedNotifications();
		verifyNoInteractions(notifier);
	}

	@Test
	public void nothingIsRaisedOutsideAWarningRegionOrForAnAccountTypeThatIsOff() throws Exception
	{
		crystal(s -> s.withPlayer(false));
		leave();
		assertFalse(monitor().isNotifyMissing());

		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.NON_HARDCORE);
		enter();
		assertFalse(monitor().isNotifyMissing());
	}

	@Test
	public void leavingClearsWhatWasNotSent() throws Exception
	{
		settings.requireCombat = true;
		healthScale = -1;
		crystal(s -> s.withPlayer(false));
		enter();
		assertTrue(monitor().isNotifyMissing());
		leave();
		assertFalse(monitor().isNotifyMissing());
	}

	/** The grace period is counted on the clock: sent at its end, held one second after it. */
	@Test
	public void theGracePeriodEndsOnTheClock() throws Exception
	{
		TestClock clock = new TestClock();
		PluginTestSupport.set(plugin, "clock", clock);
		crystal(s -> s.withPlayer(false));
		enter();
		healthScale = -1;
		clock.advance(java.time.Duration.ofMillis(10_400));
		assertEquals("Rounded to the nearest second", 10, monitor().getSecondsSinceLastCombat());
		monitor().sendRequestedNotifications();
		verify(notifier).notify(MISSING);

		healthScale = 30;
		enter();
		healthScale = -1;
		clock.advance(java.time.Duration.ofMillis(10_600));
		assertEquals(11, monitor().getSecondsSinceLastCombat());
		monitor().sendRequestedNotifications();
		verify(notifier).notify(MISSING);
		assertTrue("Held past the grace period", monitor().isNotifyMissing());
	}

	/** With combat required, nothing is sent until the player has been in combat within the grace period. */
	@Test
	public void combatIsRequiredByDefault() throws Exception
	{
		healthScale = -1;
		crystal(s -> s.withPlayer(false));
		enter();
		assertEquals(NotificationMonitor.NO_COMBAT_SECONDS, monitor().getSecondsSinceLastCombat());
		monitor().sendRequestedNotifications();
		verify(notifier, never()).notify(anyString());
		assertTrue("Kept until it can be sent", monitor().isNotifyMissing());

		healthScale = 30;
		stay();
		assertEquals(0, monitor().getSecondsSinceLastCombat());
		monitor().sendRequestedNotifications();
		verify(notifier).notify(MISSING);

		monitor().resetCombatTime();
		assertEquals(NotificationMonitor.NO_COMBAT_SECONDS, monitor().getSecondsSinceLastCombat());
	}

	@Test
	public void withoutTheCombatRuleNotificationsGoOutAnyway() throws Exception
	{
		settings.requireCombat = false;
		healthScale = -1;
		crystal(s -> s.withPlayer(false));
		enter();
		monitor().sendRequestedNotifications();
		verify(notifier).notify(MISSING);
	}

	@Test
	public void theThresholdIsReadInTheChosenUnit()
	{
		settings.threshold = 6;
		monitor().refreshNotificationSettings();
		assertEquals("6 seconds", 10, monitor().getTimeRemainingThresholdTicks());

		settings.format = EscapeCrystalNotifyConfig.InactivityTimeFormat.GAME_TICKS;
		monitor().refreshNotificationSettings();
		assertEquals(6, monitor().getTimeRemainingThresholdTicks());
	}

	/** Reaching the threshold notifies once, only with the inactivity teleport on, and not again while still in it. */
	@Test
	public void reachingTheThresholdNotifiesOnce() throws Exception
	{
		settings.threshold = 5;
		settings.format = EscapeCrystalNotifyConfig.InactivityTimeFormat.GAME_TICKS;
		monitor().refreshNotificationSettings();
		enter();
		crystal(s -> s.expectedTicksUntilTeleport(6));
		stay();
		assertFalse(monitor().isInTimeRemainingThreshold());
		assertFalse(monitor().isNotifyTimeRemainingThreshold());

		crystal(s -> s.expectedTicksUntilTeleport(5));
		stay();
		assertTrue("At the threshold counts", monitor().isInTimeRemainingThreshold());
		assertTrue(monitor().isNotifyTimeRemainingThreshold());
		monitor().sendRequestedNotifications();
		verify(notifier).notify("Your escape crystal will teleport you in 5 ticks!");

		crystal(s -> s.expectedTicksUntilTeleport(4));
		stay();
		assertFalse("Still inside: not raised again", monitor().isNotifyTimeRemainingThreshold());
	}

	/** Leaving and coming back while still inside the threshold warns again, as entering it does. */
	@Test
	public void comingBackInsideTheThresholdWarnsAgain() throws Exception
	{
		settings.threshold = 5;
		settings.format = EscapeCrystalNotifyConfig.InactivityTimeFormat.GAME_TICKS;
		monitor().refreshNotificationSettings();
		crystal(s -> s.expectedTicksUntilTeleport(3));
		enter();
		assertTrue(monitor().isNotifyTimeRemainingThreshold());
		monitor().sendRequestedNotifications();

		leave();
		assertFalse("Outside a warning region, not inside the threshold", monitor().isInTimeRemainingThreshold());
		enter();
		assertTrue(monitor().isNotifyTimeRemainingThreshold());
		monitor().sendRequestedNotifications();
		verify(notifier, org.mockito.Mockito.times(2)).notify("Your escape crystal will teleport you in 5 ticks!");
	}

	@Test
	public void theThresholdIsIgnoredWhileTheTeleportIsOff() throws Exception
	{
		settings.threshold = 5;
		monitor().refreshNotificationSettings();
		crystal(s -> s.active(false).expectedTicksUntilTeleport(1));
		enter();
		assertFalse(monitor().isInTimeRemainingThreshold());
		assertFalse(monitor().isNotifyTimeRemainingThreshold());

		crystal(s -> s.active(true).expectedTicksUntilTeleport(1));
		stay();
		assertTrue(monitor().isInTimeRemainingThreshold());
		assertTrue(monitor().isNotifyTimeRemainingThreshold());
	}

	@Test
	public void inputClearsAThresholdNotificationNotYetSent() throws Exception
	{
		settings.threshold = 5;
		monitor().refreshNotificationSettings();
		PluginTestSupport.set(plugin, "notifyTimeRemainingThreshold", true);
		crystal(s -> s.expectedServerInactivityTicks(3).expectedTicksUntilTeleport(100));
		stay();
		assertTrue(monitor().isNotifyTimeRemainingThreshold());
		crystal(s -> s.expectedServerInactivityTicks(0));
		stay();
		assertFalse(monitor().isNotifyTimeRemainingThreshold());
	}

	/** Logging out inside a warning region and back in there, such as on another account with no crystal. */
	@Test
	public void loggingInInsideAWarningRegionCountsAsEnteringIt() throws Exception
	{
		settings.requireCombat = false;
		enter();
		stay();
		crystal(s -> s.withPlayer(false));
		plugin.onGameStateChanged(gameState(net.runelite.api.GameState.LOGIN_SCREEN));
		plugin.onGameStateChanged(gameState(net.runelite.api.GameState.LOGGING_IN));
		plugin.onGameStateChanged(gameState(net.runelite.api.GameState.LOGGED_IN));
		stay();
		assertTrue(monitor().isNotifyMissing());
	}

	/** A world hop keeps the account and its crystal, so staying in the region raises nothing new. */
	@Test
	public void hoppingInsideAWarningRegionIsNotEnteringIt() throws Exception
	{
		crystal(s -> s.withPlayer(false));
		enter();
		monitor().sendRequestedNotifications();
		verify(notifier).notify(MISSING);
		plugin.onGameStateChanged(gameState(net.runelite.api.GameState.HOPPING));
		plugin.onGameStateChanged(gameState(net.runelite.api.GameState.LOGGED_IN));
		stay();
		assertFalse(monitor().isNotifyMissing());
	}

	/** Dropping, deactivating, or un-swapping left-click while staying in a warning region notifies once. */
	@Test
	public void crystalBecomingInvalidWhileInsideAWarningRegionNotifies() throws Exception
	{
		enter();
		assertFalse(monitor().isNotifyMissing());
		assertFalse(monitor().isNotifyInactive());
		assertFalse(monitor().isNotifyNonLeftClickTeleport());

		crystal(s -> s.active(false));
		stay();
		assertTrue(monitor().isNotifyInactive());
		monitor().sendRequestedNotifications();
		verify(notifier).notify(INACTIVE);

		crystal(s -> s.leftClickTeleportEnabled(false));
		stay();
		assertTrue(monitor().isNotifyNonLeftClickTeleport());
		monitor().sendRequestedNotifications();
		verify(notifier).notify(NOT_LEFT_CLICK);

		crystal(s -> s.withPlayer(false));
		stay();
		assertTrue(monitor().isNotifyMissing());
		monitor().sendRequestedNotifications();
		verify(notifier).notify(MISSING);
	}

	/** The account type can read as not hardcore for a tick after login; the player is still entering. */
	@Test
	public void theAccountTypeTurningOnInsideAWarningRegionCountsAsEnteringIt() throws Exception
	{
		crystal(s -> s.withPlayer(false));
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.NON_HARDCORE);
		enter();
		assertFalse("Not yet a hardcore account", monitor().isNotifyMissing());
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
		stay();
		assertTrue(monitor().isNotifyMissing());
	}

	private net.runelite.api.events.GameStateChanged gameState(net.runelite.api.GameState state) throws ReflectiveOperationException
	{
		PluginTestSupport.set(plugin, "teleportNpc", mock(com.escapecrystalnotify.crystal.teleport.TeleportNpc.class));
		PluginTestSupport.set(plugin, "crystal3d", mock(com.escapecrystalnotify.crystal.overlays.model.Crystal3d.class));
		net.runelite.api.events.GameStateChanged event = new net.runelite.api.events.GameStateChanged();
		event.setGameState(state);
		return event;
	}

	@Test
	public void aZeroThresholdSendsNothing() throws Exception
	{
		PluginTestSupport.set(plugin, "notifyTimeRemainingThreshold", true);
		monitor().sendRequestedNotifications();
		verifyNoInteractions(notifier);
	}

	/**
	 * RuneLite keeps the plugin's parts while it is switched off. Switched on again inside the region it was in, the
	 * player counts as just entering, so a crystal banked meanwhile is still reported.
	 */
	@Test
	public void startingInsideAWarningRegionCountsAsEntering() throws Exception
	{
		stay();
		crystal(s -> s.withPlayer(false));
		monitor().reset();
		stay();
		assertTrue(monitor().isNotifyMissing());
	}

	/** Switched on again while still inside the time-remaining threshold, the player is warned again, as on entering. */
	@Test
	public void startingInsideTheThresholdWarnsAgain() throws Exception
	{
		settings.threshold = 5;
		settings.format = EscapeCrystalNotifyConfig.InactivityTimeFormat.GAME_TICKS;
		monitor().refreshNotificationSettings();
		crystal(s -> s.expectedTicksUntilTeleport(3));
		enter();
		assertTrue(monitor().isNotifyTimeRemainingThreshold());
		monitor().sendRequestedNotifications();

		monitor().reset();
		monitor().refreshNotificationSettings();
		stay();
		assertTrue(monitor().isNotifyTimeRemainingThreshold());
	}

	/** Combat before a login or world hop does not count towards the grace period after it; region loading keeps it. */
	@Test
	public void loggingInOrHoppingStartsTheGracePeriodAgain() throws Exception
	{
		for (net.runelite.api.GameState state : new net.runelite.api.GameState[]{
			net.runelite.api.GameState.LOGGING_IN, net.runelite.api.GameState.HOPPING})
		{
			enter();
			assertEquals(state.name(), 0, monitor().getSecondsSinceLastCombat());
			plugin.onGameStateChanged(gameState(state));
			assertEquals(state.name(), NotificationMonitor.NO_COMBAT_SECONDS, monitor().getSecondsSinceLastCombat());
		}

		enter();
		plugin.onGameStateChanged(gameState(net.runelite.api.GameState.LOADING));
		assertEquals(0, monitor().getSecondsSinceLastCombat());
	}

	private NotificationMonitor monitor()
	{
		return PluginTestSupport.component(plugin, NotificationMonitor.class);
	}

	private void crystal(UnaryOperator<CrystalState.CrystalStateBuilder> change) throws ReflectiveOperationException
	{
		CrystalTestSupport.updateState(plugin, change);
	}

	/** A tick outside a warning region, then one inside it. */
	private void enter() throws ReflectiveOperationException
	{
		leave();
		stay();
	}

	private void stay() throws ReflectiveOperationException
	{
		PluginTestSupport.set(plugin, "inWarningRegion", true);
		monitor().update();
	}

	private void leave() throws ReflectiveOperationException
	{
		PluginTestSupport.set(plugin, "inWarningRegion", false);
		monitor().update();
	}
}
