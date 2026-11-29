package com.escapecrystalnotify.crystal;

import lombok.Builder;
import lombok.Value;

/**
 * Snapshot of the Escape Crystal's status, published once per game tick by {@link EscapeCrystalNotifyCrystalMonitor}.
 */
@Value
@Builder(toBuilder = true)
public class EscapeCrystalNotifyCrystalState
{
	public static final EscapeCrystalNotifyCrystalState INITIAL = EscapeCrystalNotifyCrystalState.builder()
		.withPlayer(true)
		.active(true)
		.ringOfLifeActive(true)
		.leftClickTeleportEnabled(true)
		.build();

	boolean withPlayer;
	boolean active;
	boolean ringOfLifeActive;
	boolean leftClickTeleportEnabled;
	/** Configured inactivity delay, in game ticks. */
	int inactivityTicks;
	/** Client cycles since the most recent keyboard or mouse input. */
	int clientInactivityTicks;
	/** Game ticks the server is expected to have counted as inactive. */
	int expectedServerInactivityTicks;
	int expectedTicksUntilTeleport;
}
