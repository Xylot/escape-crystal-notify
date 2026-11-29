package com.escapecrystalnotify.account.monitors;

import java.time.Instant;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.GameState;

/** Tracks how long the current login has lasted, for the six-hour logout warnings. */
@Singleton
public class SessionMonitor
{
	@Getter
	private Instant loginTime;
	@Getter
	private int ticksSinceLogin;
	private boolean ready;

	public void onGameTick()
	{
		ticksSinceLogin++;
	}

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
				loginTime = Instant.now();
				ticksSinceLogin = 0;
				ready = false;
				return true;
			default:
				return false;
		}
	}
}
