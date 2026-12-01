package com.escapecrystalnotify.safeguard.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.safeguard.SafeguardBoss;
import com.escapecrystalnotify.util.Ticks;
import java.time.Duration;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;

/**
 * Leviathan and Doom of Mokhaiotl safeguards: blocking logout during the encounter, and warning
 * before the six-hour logout. Both bosses once had a bug that killed players who logged out mid-fight.
 */
@Singleton
public class SafeguardMonitor
{
	private static final Set<Integer> DOOM_BURROW_HOLE_IDS = Set.of(ObjectID.DOM_DESCEND_HOLE, ObjectID.DOM_DESCEND_HOLE_UNIQUE);
	private static final Set<Integer> DOOM_NPC_IDS = Set.of(NpcID.DOM_BOSS, NpcID.DOM_BOSS_SHIELDED, NpcID.DOM_BOSS_BURROWED);

	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private DebugMode debugMode;
	@Inject
	private AccountMonitor account;
	@Inject
	private SessionMonitor session;
	@Inject
	private LocationMonitor location;

	/** True once the current Doom floor has no boss left, so logging out is safe again. */
	@Getter
	private boolean doomFloorCleared = false;

	public void onGameObjectSpawned(GameObject spawnedObject)
	{
		if (!SafeguardBoss.DOOM.isAtRegion(location)) return;

		if (DOOM_BURROW_HOLE_IDS.contains(spawnedObject.getId())) this.doomFloorCleared = true;
	}

	public void onNpcSpawned(NPC spawnedNpc)
	{
		if (!SafeguardBoss.DOOM.isAtRegion(location))
		{
			this.doomFloorCleared = true;
			return;
		}
		if (DOOM_NPC_IDS.contains(spawnedNpc.getId())) this.doomFloorCleared = false;
	}

	/** True while a logout or world hop could hit the logout bug. */
	public boolean isLogoutBlocked()
	{
		for (SafeguardBoss boss : SafeguardBoss.values())
		{
			// Doom unblocks logout between floors, once the current floor has no boss left.
			boolean between = boss == SafeguardBoss.DOOM && this.doomFloorCleared;
			if (isSafeguardEnabled(boss) && boss.isAtRegion(location) && !boss.isAtLobby(location) && !between) return true;
		}
		return false;
	}

	/** The boss whose lobby panel should show, or null when no panel applies. */
	public SafeguardBoss getPanelBoss()
	{
		SafeguardBoss boss = SafeguardBoss.atLobby(location);
		if (boss == null) return null;
		boolean shown = boss.displayFixInfo(config) || isSixHourWarningShown(boss)
			|| (boss.isLogoutModeSelected(config) && (boss.displayBugInfo(config) || boss.displayLogoutSetting(config)));
		return shown ? boss : null;
	}

	/** The boss whose lobby the player is in when its six-hour warning applies, or null. */
	public SafeguardBoss getLobbySixHourWarning()
	{
		SafeguardBoss boss = SafeguardBoss.atLobby(location);
		return boss != null && isSixHourWarningShown(boss) ? boss : null;
	}

	/**
	 * The boss whose six-hour warning applies at this entrance, or null. Only an entrance where logging out could
	 * hit the logout bug, and where the crystal works, is warned about.
	 */
	public SafeguardBoss getLogoutBugWarning(LocatedEntrance entrance)
	{
		return entrance.shouldDeprioritizeForLogoutBug() ? getLobbySixHourWarning() : null;
	}

	/** True when this boss's six-hour warning is switched on for this account and the login is long enough. */
	public boolean isSixHourWarningShown(SafeguardBoss boss)
	{
		return isSixHourWarningEnabled(boss) && isCloseToSixHourLogout(boss);
	}

	/**
	 * True once this login has lasted the boss's warning time, counted from the plugin's start when it started
	 * part way through the login.
	 */
	public boolean isCloseToSixHourLogout(SafeguardBoss boss)
	{
		Duration override = debugMode.timeSinceLoginOverride();
		Duration loggedIn = override != null ? override : session.getTimeSinceLogin();
		return loggedIn != null && loggedIn.compareTo(Ticks.toDuration(boss.sixHourWarningTicks(config))) >= 0;
	}

	public boolean isSafeguardEnabled(SafeguardBoss boss)
	{
		return account.isModeEnabled(boss.logoutMode(config));
	}

	public boolean isSixHourWarningEnabled(SafeguardBoss boss)
	{
		return account.isModeEnabled(boss.sixHourMode(config));
	}
}
