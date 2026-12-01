package com.escapecrystalnotify.account.monitors;

import com.escapecrystalnotify.util.Ticks;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.GameState;

/**
 * Tracks how long the current login has lasted, for the six-hour logout warnings. The time is read from the
 * clock rather than counted in ticks, because the server's six hours keep running while the client receives no
 * ticks, such as while the connection is lost.
 */
@Singleton
public class SessionMonitor
{
	/** The system clock, unless something binds another, such as a test. Optional so RuneLite needs no binding. */
	@com.google.inject.Inject(optional = true)
	private Clock clock = Clock.systemUTC();
	/**
	 * When this login started, or null when that is not known: before the first login, or for the rest of a
	 * login the plugin started part way through.
	 */
	@Getter
	private Instant loginTime;
	private boolean ready;

	/** Returns true when this state change starts a new login session. */
	public boolean onGameStateChanged(GameState state)
	{
		switch (state)
		{
			case LOGGING_IN:
			case HOPPING:
				ready = true;
				return false;
			case LOGGED_IN:
				if (!ready) return false;
				loginTime = clock.instant();
				ready = false;
				return true;
			default:
				return false;
		}
	}

	/** How long this login has lasted, or null when its start is not known. */
	public Duration getTimeSinceLogin()
	{
		return loginTime == null ? null : Duration.between(loginTime, clock.instant());
	}

	/** {@link #getTimeSinceLogin()} in whole game ticks, for the debug report, or -1 when it is not known. */
	public int getTicksSinceLogin()
	{
		Duration time = getTimeSinceLogin();
		return time == null ? -1 : Ticks.fromDuration(time);
	}
}
