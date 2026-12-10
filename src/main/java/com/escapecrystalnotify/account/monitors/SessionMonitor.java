package com.escapecrystalnotify.account.monitors;

import com.escapecrystalnotify.util.Ticks;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.GameState;

/**
 * Tracks how long the current login has lasted, for the six-hour logout warnings. Uses wall-clock time rather
 * than ticks because the server's six-hour timer keeps running during disconnects. RuneLite does not expose the
 * original login time, so starting the plugin mid-session counts from {@link #startUp()} until the next login or hop.
 */
@Singleton
public class SessionMonitor
{
	/** The system clock, unless something binds another, such as a test. Optional so RuneLite needs no binding. */
	@com.google.inject.Inject(optional = true)
	private Clock clock = Clock.systemUTC();
	@Getter
	private Instant loginTime;
	private boolean ready;

	public void startUp()
	{
		loginTime = clock.instant();
		ready = false;
	}

	/**
	 * Returns true when this state change starts a new login session. Logging out or hopping ends the session, and
	 * the next one is counted from when its login finishes.
	 */
	public boolean onGameStateChanged(GameState state)
	{
		switch (state)
		{
			case LOGIN_SCREEN:
				loginTime = null;
				return false;
			case LOGGING_IN:
			case HOPPING:
				if (state == GameState.HOPPING) loginTime = null;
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

	/** Duration since {@link #loginTime}, or null when no session is active. */
	public Duration getTimeSinceLogin()
	{
		return loginTime == null ? null : Duration.between(loginTime, clock.instant());
	}

	/** {@link #getTimeSinceLogin()} in whole game ticks, for the debug report, or -1 when there is no session. */
	public int getTicksSinceLogin()
	{
		Duration time = getTimeSinceLogin();
		return time == null ? -1 : Ticks.fromDuration(time);
	}
}
