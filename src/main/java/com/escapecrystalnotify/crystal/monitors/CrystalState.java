package com.escapecrystalnotify.crystal.monitors;

import com.escapecrystalnotify.util.Ticks;
import lombok.Builder;
import lombok.Value;

/**
 * Snapshot of the Escape Crystal's status, published once per game tick by {@link CrystalMonitor}.
 */
@Value
@Builder(toBuilder = true)
public class CrystalState
{
	public static final CrystalState INITIAL = CrystalState.builder()
		.withPlayer(true)
		.active(true)
		.ringOfLifeActive(true)
		.leftClickTeleportEnabled(true)
		.build();

	boolean withPlayer;
	boolean active;
	boolean ringOfLifeActive;
	boolean leftClickTeleportEnabled;
	/** True while the game holds the player's items (e.g. death storage). */
	boolean itemsStored;
	boolean crystalStored;
	int inactivityTicks;
	int clientIdleCycles;
	int expectedServerInactivityTicks;
	boolean moving;
	/** Game ticks a due teleport is still held for after the player's last step. */
	int teleportHoldTicks;
	int teleportLeadTicks;
	/**
	 * Ticks until the teleport: the inactivity countdown plus the lead ticks, and no less than
	 * {@link #teleportHoldTicks}. "Tele" shows when it reaches 0.
	 */
	int expectedTicksUntilTeleport;

	public boolean isInactivityTeleportActive()
	{
		return withPlayer && active;
	}

	public boolean isTimeExpired()
	{
		return expectedTicksUntilTeleport == 0;
	}

	public int getInactivitySeconds()
	{
		return Ticks.toSeconds(inactivityTicks);
	}

	public int getExpectedServerInactivitySeconds()
	{
		return Ticks.toSeconds(expectedServerInactivityTicks);
	}

	public int getExpectedSecondsUntilTeleport()
	{
		return Ticks.toSeconds(expectedTicksUntilTeleport);
	}

	/**
	 * The number the overlays show: the ticks left less those shown as 0, between 0 and the setting; see
	 * {@link CrystalMonitor#SHOWN_ZERO_TICKS}.
	 */
	public int getDisplayedTicksUntilTeleport()
	{
		int shownZero = Math.min(teleportLeadTicks, CrystalMonitor.SHOWN_ZERO_TICKS);
		return Math.max(0, Math.min(inactivityTicks, expectedTicksUntilTeleport - shownZero));
	}
}
