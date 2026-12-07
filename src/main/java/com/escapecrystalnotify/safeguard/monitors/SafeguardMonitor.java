package com.escapecrystalnotify.safeguard.monitors;

import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import com.escapecrystalnotify.util.Ticks;
import java.time.Duration;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;

/**
 * Logout safeguards for the bosses given a {@code safeguard(...)} in {@code SupportedAreas}: blocking logout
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
	@Inject
	private Client client;

	/**
	 * True once one of the encounter's {@code disableOnSpawn} spawns has turned its safeguard off, until one of its
	 * {@code enableOnSpawn} spawns. Only one boss's encounter can hold the player at a time, so one flag covers them all.
	 */
	@Getter
	private boolean disabledBySpawn = false;

	/** Forgets the spawn state, as the plugin starts: it may have changed while the plugin was switched off. */
	public void reset()
	{
		this.disabledBySpawn = false;
	}

	public void onGameObjectSpawned(GameObject spawnedObject)
	{
		SafeguardDefinition boss = getRegionBoss();
		if (boss == null || !boss.isDisabledBySpawns()) return;

		onSpawn(boss, spawnedObject.getId());
	}

	public void onNpcSpawned(NPC spawnedNpc)
	{
		SafeguardDefinition boss = getRegionBoss();
		if (boss == null || !boss.isDisabledBySpawns())
		{
			this.disabledBySpawn = true;
			return;
		}
		onSpawn(boss, spawnedNpc.getId());
	}

	private void onSpawn(SafeguardDefinition boss, int id)
	{
		if (boss.disablesOnSpawn(id)) this.disabledBySpawn = true;
		else if (boss.enablesOnSpawn(id)) this.disabledBySpawn = false;
	}

	/** True while a logout or world hop could hit the logout bug. */
	public boolean isLogoutBlocked()
	{
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			// Read every frame: the region lookups come first, so the settings are only read inside a boss's regions.
			boolean disabled = boss.isDisabledBySpawns() && this.disabledBySpawn;
			if (isAtRegion(boss) && !isAtLobby(boss) && !disabled && isSafeguardEnabled(boss)) return true;
		}
		return false;
	}

	/** The boss whose lobby the player is in, or null. The lobbies never overlap, as {@code AreaTableTest} checks. */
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

	/** True in the boss's lobby, with its area's chunk rules and conditions met. */
	public boolean isAtLobby(SafeguardDefinition boss)
	{
		return boss.getArea().isInLobbyAt(location.getState().getPlace(), id -> client.getVarbitValue(id));
	}

	/** True in the boss's own area, with its chunk rules and conditions met; its lobby too if it is there. */
	public boolean isAtRegion(SafeguardDefinition boss)
	{
		return boss.getArea().isInEncounterAt(location.getState().getPlace(), id -> client.getVarbitValue(id));
	}

	/** The boss whose lobby panel should show, or null when no panel applies. */
	public SafeguardDefinition getPanelBoss()
	{
		SafeguardDefinition boss = getLobbyBoss();
		if (boss == null) return null;
		boolean shown = isFixInfoShown(boss) || isSixHourWarningShown(boss)
			|| (isSafeguardEnabled(boss) && (settings.displayBugInfo(boss) || settings.displayLogoutSetting(boss)));
		return shown ? boss : null;
	}

	/**
	 * True while the "has been fixed" notice shows: on a hardcore account, until it is confirmed. The bug never
	 * cost a non-hardcore account its status.
	 */
	public boolean isFixInfoShown(SafeguardDefinition boss)
	{
		return account.isHardcoreAccountType() && settings.displayFixInfo(boss);
	}

	/** The boss whose lobby the player is in when its six-hour warning applies, or null. */
	public SafeguardDefinition getLobbySixHourWarning()
	{
		SafeguardDefinition boss = getLobbyBoss();
		return boss != null && isSixHourWarningShown(boss) ? boss : null;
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
