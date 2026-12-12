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
	/** True while the game holds the player's items. */
	boolean itemsStored;
	/** True while the game holds the player's items and a crystal is among them. */
	boolean crystalStored;
	/** Configured inactivity delay, in game ticks. */
	int inactivityTicks;
	/** Since the most recent keyboard or mouse input. */
	int clientIdleCycles;
	/** Game ticks the server is expected to have counted as inactive. */
	int expectedServerInactivityTicks;
	/** True when the player's tile changed since the previous game tick. */
	boolean moving;
	/** Game ticks a due teleport is still held for after the player's last step. */
	int teleportHoldTicks;
	/** The lead used for this snapshot; see {@link CrystalMonitor#TELEPORT_LEAD_TICKS}. */
	int teleportLeadTicks;
	/**
	 * Ticks until the teleport: the inactivity countdown plus the ticks the server takes to start the teleport, and
	 * no less than {@link #teleportHoldTicks}. "Tele" turns red when it reaches 0.
	 */
	int expectedTicksUntilTeleport;

	/** True when carrying the crystal with its inactivity teleport switched on. */
	public boolean isInactivityTeleportActive()
	{
		return withPlayer && active;
	}

	/** True after the countdown has shown 0 while the teleport lead or a movement hold is still running. */
	public boolean isTeleportPending()
	{
		return !isTimeExpired() && expectedTicksUntilTeleport < teleportLeadTicks;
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

	/** Ticks left before the teleport lead, between 0 and the setting; shows 0 for one tick before {@link #isTeleportPending()}. */
	public int getDisplayedTicksUntilTeleport()
	{
		return Math.max(0, Math.min(inactivityTicks, expectedTicksUntilTeleport - teleportLeadTicks));
	}
}
