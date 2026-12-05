package com.escapecrystalnotify.testing;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Wall-clock time that only moves when a test moves it. It starts at a fixed instant, so timings are the same on
 * every run. The unit tests move it by hand; the fake game moves it 600 ms per game tick, and the whole gap while
 * the connection is lost. A plugin that injects a {@link Clock} reads this one.
 */
public final class TestClock extends Clock
{
	public static final Instant START = Instant.parse("2026-01-01T12:00:00Z");
	private Instant now = START;

	public void advance(Duration duration)
	{
		now = now.plus(duration);
	}

	@Override
	public ZoneId getZone()
	{
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone)
	{
		return this;
	}

	@Override
	public Instant instant()
	{
		return now;
	}
}
