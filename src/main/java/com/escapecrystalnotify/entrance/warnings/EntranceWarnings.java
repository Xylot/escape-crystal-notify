package com.escapecrystalnotify.entrance.warnings;

import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.entrance.thresholds.WarningThresholds;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.regions.RegionIndex;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;

/**
 * What the crystal means at each valid entrance. The entrance overlay and the "Enter" menu warning both draw
 * from here, so they always agree; each only adds its own on/off setting and its own wording. The six-hour
 * logout warning is the safeguards' and comes from {@code SafeguardMonitor#getLogoutBugWarning}.
 */
@Singleton
public class EntranceWarnings
{
	public enum Kind
	{
		/** The crystal cannot teleport from past this entrance, whatever its state. */
		CRYSTAL_DOES_NOT_WORK,
		/** The crystal is missing or its inactivity teleport is switched off. */
		CRYSTAL_INACTIVE,
		/** The crystal's inactivity setting is above the maximum chosen for this encounter. */
		SETTING_TOO_HIGH
	}

	/** A warning, with the crystal's setting and the encounter's maximum in seconds when the setting is too high. */
	@Value
	public static class Warning
	{
		Kind kind;
		int currentSeconds;
		int maximumSeconds;
	}

	@Inject
	private AccountMonitor account;
	@Inject
	private LocationMonitor location;
	@Inject
	private CrystalMonitor crystal;
	@Inject
	private WarningThresholds thresholds;

	/** True where entrance warnings apply: an enabled account at an entrance's location. */
	public boolean applyHere()
	{
		return account.isAccountTypeEnabled() && location.isAtEntranceLocation();
	}

	/** The warning for this entrance, or null when the crystal is ready for it. */
	public Warning warningFor(LocatedEntrance located)
	{
		if (located.getDefinition().isEscapeCrystalDisabled()) return new Warning(Kind.CRYSTAL_DOES_NOT_WORK, 0, 0);
		CrystalState state = crystal.getState();
		if (!state.isInactivityTeleportActive()) return new Warning(Kind.CRYSTAL_INACTIVE, 0, 0);
		int maximum = getExceededMaximumSeconds(located);
		return maximum > 0 ? new Warning(Kind.SETTING_TOO_HIGH, state.getInactivitySeconds(), maximum) : null;
	}

	/**
	 * The encounter's maximum when the crystal's setting is above it, otherwise zero. Only an active crystal at
	 * a boss or raid's entrance where it works can be set too high.
	 */
	public int getExceededMaximumSeconds(LocatedEntrance located)
	{
		CrystalState state = crystal.getState();
		if (!state.isInactivityTeleportActive() || located.getDefinition().isEscapeCrystalDisabled()) return 0;
		RegionDefinition encounter = RegionIndex.encounterOf(located.getDefinition());
		if (encounter == null) return 0;
		int maximum = thresholds.get(encounter);
		return state.getInactivitySeconds() > maximum ? maximum : 0;
	}
}
