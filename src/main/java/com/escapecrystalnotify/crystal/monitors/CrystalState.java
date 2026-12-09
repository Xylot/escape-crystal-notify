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
	/** The inactivity countdown, but no less than {@link #teleportHoldTicks}. */
	int expectedTicksUntilTeleport;

	/** True when carrying the crystal with its inactivity teleport switched on. */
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
}
