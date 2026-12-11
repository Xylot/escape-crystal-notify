package com.escapecrystalnotify.notification;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.util.Ticks;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.gameval.AnimationID;
import net.runelite.client.Notifier;

/**
 * Decides when to send the missing, inactive, time-remaining and left-click notifications.
 * {@link #update()} runs each game tick after the crystal and location are updated.
 */
@Singleton
public class NotificationMonitor
{
	/** Treated as "no combat yet": longer than any grace period. */
	public static final int NO_COMBAT_SECONDS = 100000;

	@Inject
	private Client client;
	@Inject
	private Notifier notifier;
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private AccountMonitor account;
	@Inject
	private LocationMonitor location;
	@Inject
	private CrystalMonitor crystal;
	/** The system clock, unless something binds another, such as a test. Optional so RuneLite needs no binding. */
	@com.google.inject.Inject(optional = true)
	private Clock clock = Clock.systemUTC();

	@Getter
	private boolean notifyMissing = false;
	@Getter
	private boolean notifyInactive = false;
	@Getter
	private boolean notifyTimeRemainingThreshold = false;
	@Getter
	private boolean notifyNonLeftClickTeleport = false;
	private String notifyTimeRemainingThresholdMessage;
	@Getter
	private int timeRemainingThresholdTicks;
	@Getter
	private boolean inTimeRemainingThreshold = false;
	private Instant lastCombatTime;
	/**
	 * True when the previous tick was in a warning region for an enabled account. The missing, inactive and
	 * left-click notifications are raised when this starts, which is entering a region, logging in inside one, or
	 * the account type becoming enabled there, such as when it is first read after login.
	 */
	private boolean watching = false;
	private boolean wasWithPlayer = false;
	private boolean wasActive = false;
	private boolean wasLeftClickTeleportEnabled = false;

	/**
	 * Forgets everything raised and where the player was, as the plugin starts. It heard nothing while it was
	 * switched off, so wherever the player is now counts as just entered.
	 */
	public void reset()
	{
		resetNotificationFlags();
		this.watching = false;
		this.lastCombatTime = null;
	}

	public void refreshNotificationSettings()
	{
		// The threshold is entered in the notification section's own time format.
		boolean inTicks = config.notificationInactivityTimeFormat() == EscapeCrystalNotifyConfig.InactivityTimeFormat.GAME_TICKS;
		int threshold = config.notifyTimeUntilTeleportThreshold();
		this.notifyTimeRemainingThresholdMessage = String.format("Your escape crystal will teleport you in %s %s!",
			threshold, inTicks ? "ticks" : "seconds");
		this.timeRemainingThresholdTicks = inTicks ? threshold : Ticks.toTicks(threshold);
	}

	/**
	 * A new login or world hop starts the combat grace period again. Logging in, possibly as another account, also
	 * counts as entering wherever the player is. A world hop does not: it is the same account, with the same crystal.
	 */
	public void onGameStateChanged(GameState state, boolean newSession)
	{
		if (newSession || state == GameState.LOGGING_IN || state == GameState.HOPPING) resetCombatTime();
		if (state == GameState.LOGIN_SCREEN || state == GameState.LOGGING_IN)
		{
			resetNotificationFlags();
			this.watching = false;
		}
	}

	public void resetCombatTime()
	{
		this.lastCombatTime = null;
	}

	/** Runs each tick after the crystal and location monitors have updated. */
	public void update()
	{
		// Input since the last tick restarts the countdown, so a time-remaining warning not yet sent is dropped.
		if (crystal.getState().getExpectedServerInactivityTicks() == 0)
		{
			this.notifyTimeRemainingThreshold = false;
		}

		if (!location.getState().isInWarningRegion() || !account.isAccountTypeEnabled())
		{
			resetNotificationFlags();
			this.watching = false;
			return;
		}
		boolean entered = !this.watching;
		this.watching = true;

		Player localPlayer = client.getLocalPlayer();
		if (localPlayer != null && localPlayer.getHealthScale() != -1)
		{
			this.lastCombatTime = clock.instant();
		}

		boolean teleporting = localPlayer != null && localPlayer.getAnimation() == AnimationID.HUMAN_CASTTELEPORT;
		CrystalState state = crystal.getState();
		boolean withPlayer = state.isWithPlayer();
		boolean active = state.isActive();
		boolean leftClick = state.isLeftClickTeleportEnabled();
		if (entered)
		{
			// Raised on entering; each stays raised until it is sent, the crystal is fixed or the player leaves.
			if (!withPlayer) this.notifyMissing = true;
			if (!active) this.notifyInactive = true;
			if (!leftClick && withPlayer) this.notifyNonLeftClickTeleport = true;
		}
		else if (!teleporting)
		{
			// Also edge-trigger when the crystal becomes missing, inactive, or non-left-click while staying,
			// except during a teleport animation so using the crystal to escape does not trigger a missing alert.
			if (!withPlayer && this.wasWithPlayer) this.notifyMissing = true;
			if (!active && this.wasActive) this.notifyInactive = true;
			if (!leftClick && withPlayer && (this.wasLeftClickTeleportEnabled || !this.wasWithPlayer))
			{
				this.notifyNonLeftClickTeleport = true;
			}
		}
		this.wasWithPlayer = withPlayer;
		this.wasActive = active;
		this.wasLeftClickTeleportEnabled = leftClick;

		// One still waiting, such as for combat, is dropped once the crystal no longer needs it.
		if (withPlayer) this.notifyMissing = false;
		if (active) this.notifyInactive = false;
		if (leftClick || !withPlayer) this.notifyNonLeftClickTeleport = false;

		// Raised on crossing into the threshold while active, so coming back in after input warns again.
		boolean wasInTimeRemainingThreshold = this.inTimeRemainingThreshold;
		this.inTimeRemainingThreshold = this.timeRemainingThresholdTicks > 0 && state.isInactivityTeleportActive()
			&& state.getExpectedTicksUntilTeleport() <= this.timeRemainingThresholdTicks;
		if (this.inTimeRemainingThreshold && !wasInTimeRemainingThreshold)
		{
			this.notifyTimeRemainingThreshold = true;
		}
	}

	/**
	 * Clears everything raised but not sent, on leaving a warning region. Being inside the time-remaining
	 * threshold is cleared too, so coming back while still inside it warns again.
	 */
	private void resetNotificationFlags()
	{
		this.notifyMissing = false;
		this.notifyInactive = false;
		this.notifyTimeRemainingThreshold = false;
		this.notifyNonLeftClickTeleport = false;
		this.inTimeRemainingThreshold = false;
	}

	public void sendRequestedNotifications()
	{
		if (config.requireCombatForNotifications() && getSecondsSinceLastCombat() > config.combatGracePeriodSeconds())
		{
			return;
		}

		if (config.notifyMissing() && this.notifyMissing)
		{
			notifier.notify("You are missing an escape crystal!");
			this.notifyMissing = false;
		}
		else if (config.notifyInactive() && this.notifyInactive)
		{
			notifier.notify("Your escape crystal is inactive!");
			this.notifyInactive = false;
		}
		else if (config.notifyTimeUntilTeleportThreshold() > 0 && this.notifyTimeRemainingThreshold)
		{
			notifier.notify(this.notifyTimeRemainingThresholdMessage);
			this.notifyTimeRemainingThreshold = false;
		}

		if (config.notifyNonLeftClickTeleport() && this.notifyNonLeftClickTeleport)
		{
			notifier.notify("Your escape crystal is not set to left click teleport!");
			this.notifyNonLeftClickTeleport = false;
		}
	}

	/** Seconds since the player was last in combat, or {@link #NO_COMBAT_SECONDS} when not yet this session. */
	public int getSecondsSinceLastCombat()
	{
		if (this.lastCombatTime == null)
		{
			return NO_COMBAT_SECONDS;
		}

		long timeSinceCombat = Duration.between(this.lastCombatTime, clock.instant()).toMillis();
		return (int) Math.round(timeSinceCombat / 1000.0);
	}
}
