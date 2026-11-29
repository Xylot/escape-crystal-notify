package com.escapecrystalnotify.notification;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.util.Ticks;
import java.time.Instant;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.client.Notifier;

/**
 * Decides when to send the missing, inactive, time-remaining and left-click notifications.
 * {@link #computeNotificationMetrics()} runs each game tick after the crystal and location are updated.
 */
@Singleton
public class NotificationMonitor
{
	/** Treated as "no combat yet": longer than any grace period. */
	private static final int NO_COMBAT_SECONDS = 100000;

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

	private boolean notifyMissing = false;
	private boolean notifyInactive = false;
	private boolean notifyTimeRemainingThreshold = false;
	private boolean notifyNonLeftClickTeleport = false;
	private String notifyTimeRemainingThresholdMessage;
	@Getter
	private int timeRemainingThresholdTicks;
	@Getter
	private boolean inTimeRemainingThreshold = false;
	private boolean previouslyInTimeRemainingThreshold = false;
	private boolean enteredTimeRemainingThreshold = false;
	@Getter
	private Instant lastCombatTime;

	public void refreshNotificationSettings()
	{
		this.notifyTimeRemainingThresholdMessage = String.format("Your escape crystal will teleport you in %s %s!",
			config.notifyTimeUntilTeleportThreshold(), config.notificationInactivityTimeFormat().toString().toLowerCase());
		this.timeRemainingThresholdTicks = normalizeTimeRemainingThresholdValue();
	}

	private int normalizeTimeRemainingThresholdValue()
	{
		switch (config.onScreenWidgetInactivityTimeFormat())
		{
			case SECONDS:
				return Ticks.toTicks(config.notifyTimeUntilTeleportThreshold());
			default:
				return config.notifyTimeUntilTeleportThreshold();
		}
	}

	/** A new login or world hop starts the combat grace period again. */
	public void resetCombatTime()
	{
		this.lastCombatTime = null;
	}

	/** Runs right after the crystal monitor updates. */
	public void onCrystalUpdated()
	{
		if (crystal.getState().getExpectedServerInactivityTicks() == 0)
		{
			this.notifyTimeRemainingThreshold = false;
		}
	}

	public void computeNotificationMetrics()
	{
		if (!location.isAtNotifyRegionId() || account.isExcludedByHardcoreRequirement())
		{
			resetNotificationFlags();
			return;
		}

		if (client.getLocalPlayer().getHealthScale() != -1)
		{
			this.lastCombatTime = Instant.now();
		}

		CrystalState state = crystal.getState();
		boolean entered = location.isEnteredNotifyRegionId();

		if (!state.isWithPlayer() && entered)
		{
			this.notifyMissing = true;
		}

		if (!state.isActive() && entered)
		{
			this.notifyInactive = true;
		}

		this.previouslyInTimeRemainingThreshold = this.inTimeRemainingThreshold;
		this.inTimeRemainingThreshold = state.getExpectedTicksUntilTeleport() <= this.timeRemainingThresholdTicks;
		this.enteredTimeRemainingThreshold = !this.previouslyInTimeRemainingThreshold && this.inTimeRemainingThreshold;

		if (this.inTimeRemainingThreshold && this.enteredTimeRemainingThreshold && state.isInactivityTeleportActive())
		{
			this.notifyTimeRemainingThreshold = true;
		}

		if (!state.isLeftClickTeleportEnabled() && entered && state.isWithPlayer())
		{
			this.notifyNonLeftClickTeleport = true;
		}
	}

	private void resetNotificationFlags()
	{
		this.notifyMissing = false;
		this.notifyInactive = false;
		this.notifyTimeRemainingThreshold = false;
		this.notifyNonLeftClickTeleport = false;
	}

	public void sendRequestedNotifications()
	{
		if (config.requireCombatForNotifications() && getTimeSinceLastCombat() > config.combatGracePeriodSeconds())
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
		else if (config.notifyTimeUntilTeleportThreshold() != 0 && this.notifyTimeRemainingThreshold)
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

	private int getTimeSinceLastCombat()
	{
		if (this.lastCombatTime == null)
		{
			return NO_COMBAT_SECONDS;
		}

		long timeSinceCombat = System.currentTimeMillis() - this.lastCombatTime.toEpochMilli();
		return (int) Math.round(timeSinceCombat / 1000.0);
	}
}
