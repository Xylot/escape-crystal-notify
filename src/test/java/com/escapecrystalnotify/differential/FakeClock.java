package com.escapecrystalnotify.differential;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Wall-clock time in the fake game. It starts at a fixed instant and only moves when the driver says time
 * passes: 600 ms per game tick, and the whole gap while the connection is lost. A version that injects a
 * {@link Clock} reads this one, so its timings are the same on every run.
 */
final class FakeClock extends Clock
{
	static final Instant START = Instant.parse("2026-01-01T12:00:00Z");
	private Instant now = START;

	void advance(Duration duration)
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
