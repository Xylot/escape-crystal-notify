package com.escapecrystalnotify.crystal.monitors;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;

/**
 * Tracks whether the player is moving. The server keeps counting inactivity while the player moves, but holds the
 * inactivity teleport until {@link #TELEPORT_HOLD_TICKS} game ticks after the last step.
 */
@RequiredArgsConstructor
final class MovementMonitor
{
	static final int TELEPORT_HOLD_TICKS = 2;

	private final Client client;
	private WorldPoint previousLocation;
	@Getter
	private boolean moving;
	/** Capped at {@link #TELEPORT_HOLD_TICKS}. */
	private int ticksSinceMovement = TELEPORT_HOLD_TICKS;

	/** Samples the player's tile once per game tick. */
	void update()
	{
		Player player = client.getLocalPlayer();
		WorldPoint location = player == null ? null : player.getWorldLocation();
		moving = location != null && previousLocation != null && !location.equals(previousLocation);
		ticksSinceMovement = moving ? 0 : Math.min(TELEPORT_HOLD_TICKS, ticksSinceMovement + 1);
		previousLocation = location;
	}

	/** Game ticks a due teleport is still held for. Stays at the full hold while the player keeps moving. */
	int getTeleportHoldTicks()
	{
		return TELEPORT_HOLD_TICKS - ticksSinceMovement;
	}

	/** Forgets the player's tile. Called when leaving the game. */
	void reset()
	{
		previousLocation = null;
		moving = false;
		ticksSinceMovement = TELEPORT_HOLD_TICKS;
	}
}
