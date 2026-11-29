package com.escapecrystalnotify.safeguard.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.account.monitors.SessionMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Named;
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
	@Named("developerMode")
	private boolean developerMode;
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
		if (!location.isDoomRegion(location.getCurrentRegionId())) return;

		if (DOOM_BURROW_HOLE_IDS.contains(spawnedObject.getId())) this.doomFloorCleared = true;
	}

	public void onNpcSpawned(NPC spawnedNpc)
	{
		if (!location.isDoomRegion(location.getCurrentRegionId()))
		{
			this.doomFloorCleared = true;
			return;
		}
		if (DOOM_NPC_IDS.contains(spawnedNpc.getId())) this.doomFloorCleared = false;
	}

	/** True while a logout or world hop could hit the logout bug. */
	public boolean isLogoutBlocked()
	{
		boolean inLeviathanEncounter = isLeviathanSafeguardEnabled() && location.isAtLeviathanRegionId() && !location.isAtLeviathanLobby();
		boolean inDoomEncounter = isDoomSafeguardEnabled() && location.isAtDoomRegionId() && !location.isAtDoomLobby() && !this.doomFloorCleared;
		return inLeviathanEncounter || inDoomEncounter;
	}

	public boolean isLeviathanSafeguardPanelEnabled()
	{
		return location.isAtLeviathanLobby() && (config.displayLeviathanFixInfo()
			|| (isLeviathanSixHourWarningEnabled() && isCloseToLeviathanSixHourLogout())
			|| (config.leviathanLogoutSafeguardMode() != EscapeCrystalNotifyConfig.SafeguardAccountType.DISABLED
				&& (config.displayLeviathanBugInfo() || config.displayLeviathanLogoutSetting())));
	}

	public boolean isDoomSafeguardPanelEnabled()
	{
		return location.isAtDoomLobby() && (config.displayDoomFixInfo()
			|| (isDoomSixHourWarningEnabled() && isCloseToDoomSixHourLogout())
			|| (config.doomLogoutSafeguardMode() != EscapeCrystalNotifyConfig.SafeguardAccountType.DISABLED
				&& (config.displayDoomBugInfo() || config.displayDoomLogoutSetting())));
	}

	public boolean isCloseToLeviathanSixHourLogout()
	{
		return isCloseToSixHourLogout(config.leviathanSixHourWarningTicks());
	}

	public boolean isCloseToDoomSixHourLogout()
	{
		return isCloseToSixHourLogout(config.doomSixHourWarningTicks());
	}

	private boolean isCloseToSixHourLogout(int warningTicks)
	{
		int ticksToUse = developerMode && config.ticksSinceLoginOverride() >= 0 ? config.ticksSinceLoginOverride() : session.getTicksSinceLogin();
		return ticksToUse >= warningTicks;
	}

	public boolean isLeviathanSafeguardEnabled()
	{
		return account.isModeEnabled(config.leviathanLogoutSafeguardMode());
	}

	public boolean isDoomSafeguardEnabled()
	{
		return account.isModeEnabled(config.doomLogoutSafeguardMode());
	}

	public boolean isLeviathanSixHourWarningEnabled()
	{
		return account.isModeEnabled(config.leviathanSixHourMode());
	}

	public boolean isDoomSixHourWarningEnabled()
	{
		return account.isModeEnabled(config.doomSixHourMode());
	}
}
