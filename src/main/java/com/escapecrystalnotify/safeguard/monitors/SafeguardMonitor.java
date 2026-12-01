package com.escapecrystalnotify.safeguard.monitors;

import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.regions.SafeguardDefinition;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import com.escapecrystalnotify.util.Ticks;
import java.time.Duration;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;

/**
 * Logout safeguards for the bosses marked with {@code .safeguard(...)} in the region table: blocking logout
 * during the encounter, and warning before the six-hour logout. Each once had a bug that killed players who
 * logged out mid-fight.
 */
@Singleton
public class SafeguardMonitor
{
	/** Each boss's settings, read by the keys its name gives. */
	@Inject
	@Getter
	private SafeguardSettings settings;
	@Inject
	private DebugMode debugMode;
	@Inject
	private AccountMonitor account;
	@Inject
	private SessionMonitor session;
	@Inject
	private LocationMonitor location;

	/**
	 * True once the current floor of a boss with floors has no boss left, so logging out is safe again.
	 * Only one boss's encounter can hold the player at a time, so one flag covers them all.
	 */
	@Getter
	private boolean floorCleared = false;

	public void onGameObjectSpawned(GameObject spawnedObject)
	{
		SafeguardDefinition boss = getRegionBoss();
		if (boss == null || !boss.hasFloors()) return;

		if (boss.clearsFloor(spawnedObject.getId())) this.floorCleared = true;
	}

	public void onNpcSpawned(NPC spawnedNpc)
	{
		SafeguardDefinition boss = getRegionBoss();
		if (boss == null || !boss.hasFloors())
		{
			this.floorCleared = true;
			return;
		}
		if (boss.isFloorBoss(spawnedNpc.getId())) this.floorCleared = false;
	}

	/** True while a logout or world hop could hit the logout bug. */
	public boolean isLogoutBlocked()
	{
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			// A boss with floors unblocks logout between them, once the current floor has no boss left.
			boolean between = boss.hasFloors() && this.floorCleared;
			if (isSafeguardEnabled(boss) && isAtRegion(boss) && !isAtLobby(boss) && !between) return true;
		}
		return false;
	}

	/** The boss whose lobby the player is in, or null. The lobbies never overlap. */
	public SafeguardDefinition getLobbyBoss()
	{
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			if (isAtLobby(boss)) return boss;
		}
		return null;
	}

	/** The boss whose encounter the player is in, lobby included, or null. */
	private SafeguardDefinition getRegionBoss()
	{
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			if (isAtRegion(boss)) return boss;
		}
		return null;
	}

	public boolean isAtLobby(SafeguardDefinition boss)
	{
		return boss.isLobbyChunk(location.getCurrentChunkId());
	}

	public boolean isAtRegion(SafeguardDefinition boss)
	{
		return boss.isRegion(location.getCurrentRegionId());
	}

	/** The boss whose lobby panel should show, or null when no panel applies. */
	public SafeguardDefinition getPanelBoss()
	{
		SafeguardDefinition boss = getLobbyBoss();
		if (boss == null) return null;
		boolean shown = settings.displayFixInfo(boss) || isSixHourWarningShown(boss)
			|| (settings.isLogoutModeSelected(boss) && (settings.displayBugInfo(boss) || settings.displayLogoutSetting(boss)));
		return shown ? boss : null;
	}

	/** The boss whose lobby the player is in when its six-hour warning applies, or null. */
	public SafeguardDefinition getLobbySixHourWarning()
	{
		SafeguardDefinition boss = getLobbyBoss();
		return boss != null && isSixHourWarningShown(boss) ? boss : null;
	}

	/**
	 * The boss whose six-hour warning applies at this entrance, or null. Only an entrance where logging out could
	 * hit the logout bug, and where the crystal works, is warned about.
	 */
	public SafeguardDefinition getLogoutBugWarning(LocatedEntrance entrance)
	{
		return entrance.shouldDeprioritizeForLogoutBug() ? getLobbySixHourWarning() : null;
	}

	/** True when this boss's six-hour warning is switched on for this account and the login is long enough. */
	public boolean isSixHourWarningShown(SafeguardDefinition boss)
	{
		return isSixHourWarningEnabled(boss) && isCloseToSixHourLogout(boss);
	}

	/**
	 * True once this login has lasted the boss's warning time, counted from the plugin's start when it started
	 * part way through the login.
	 */
	public boolean isCloseToSixHourLogout(SafeguardDefinition boss)
	{
		Duration override = debugMode.timeSinceLoginOverride();
		Duration loggedIn = override != null ? override : session.getTimeSinceLogin();
		return loggedIn != null && loggedIn.compareTo(Ticks.toDuration(settings.sixHourWarningTicks(boss))) >= 0;
	}

	public boolean isSafeguardEnabled(SafeguardDefinition boss)
	{
		return account.isModeEnabled(settings.logoutMode(boss));
	}

	public boolean isSixHourWarningEnabled(SafeguardDefinition boss)
	{
		return account.isModeEnabled(settings.sixHourMode(boss));
	}
}
