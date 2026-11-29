package com.escapecrystalnotify.entrance.thresholds;

import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.location.regions.Encounters;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import javax.inject.Inject;
import javax.inject.Singleton;

/** Compares the crystal's inactivity setting with the maximum the player chose for an encounter. */
@Singleton
public class WarningThresholdCheck
{
	@Inject
	private WarningThresholds thresholds;
	@Inject
	private CrystalMonitor crystal;

	/** Returns zero when no threshold warning applies; otherwise the maximum, for use in the warning text. */
	public int getExceededMaximumSeconds(LocatedEntrance entrance)
	{
		CrystalState state = crystal.getState();
		if (!state.isInactivityTeleportActive() || entrance.getDefinition().isEscapeCrystalDisabled()) return 0;
		RegionDefinition encounter = Encounters.forEntrance(entrance.getDefinition());
		if (encounter == null) return 0;
		int maximum = thresholds.get(encounter);
		return state.getInactivitySeconds() > maximum ? maximum : 0;
	}
}
