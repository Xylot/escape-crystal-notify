package com.escapecrystalnotify.util;

import java.time.Duration;
import net.runelite.api.Constants;

/** Converts between game ticks (0.6 seconds each) and the whole seconds shown to players. */
public final class Ticks
{
	private static final double SECONDS_PER_TICK = Constants.GAME_TICK_LENGTH / 1000.0;

	private Ticks() {}

	public static int toSeconds(int ticks)
	{
		return (int) Math.round(ticks * SECONDS_PER_TICK);
	}

	public static int toTicks(int seconds)
	{
		return (int) Math.round(seconds / SECONDS_PER_TICK);
	}

	public static Duration toDuration(int ticks)
	{
		return Duration.ofMillis((long) ticks * Constants.GAME_TICK_LENGTH);
	}

	/** The whole game ticks in this much time, rounded down. */
	public static int fromDuration(Duration duration)
	{
		return (int) (duration.toMillis() / Constants.GAME_TICK_LENGTH);
	}
}
