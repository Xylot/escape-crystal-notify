package com.escapecrystalnotify.util;

/** Converts between game ticks (0.6 seconds each) and the whole seconds shown to players. */
public final class Ticks
{
	private Ticks() {}

	public static int toSeconds(int ticks)
	{
		return (int) Math.round(ticks * 0.6);
	}

	public static int toTicks(int seconds)
	{
		return (int) Math.round(seconds / 0.6);
	}
}
