package com.escapecrystalnotify.location.entrances.warnings;

import com.escapecrystalnotify.location.entrances.EntranceIndex;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.entrances.thresholds.WarningThresholds;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.SafeguardDefinition;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;

/**
 * What each valid entrance warns about. The entrance overlay and the "Enter" menu warning both draw from here,
 * so they always agree; each only adds its own on/off setting and its own wording.
 *
 * <p>There are two independent warnings. The crystal warning ({@link #warningFor}) follows the crystal and the
 * encounter's maximum, and only applies where {@link #applyHere()}. The six-hour warning
 * ({@link #logoutBugWarningFor}) is a safeguarded boss's: it applies in its lobby whatever the crystal, the
 * hardcore-only setting or the entrance settings, and in the menu it takes the crystal warning's place.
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
		SETTING_TOO_HIGH,
		/** Close to the six-hour logout at a safeguarded boss, whose logout bug a relog avoids. */
		LOGOUT_BUG
	}

	/**
	 * A warning, with the crystal's setting and the encounter's maximum in seconds when the setting is too high,
	 * or the boss for a logout bug warning.
	 */
	@Value
	public static class Warning
	{
		Kind kind;
		int currentSeconds;
		int maximumSeconds;
		SafeguardDefinition boss;

		static Warning of(Kind kind)
		{
			return new Warning(kind, 0, 0, null);
		}
	}

	@Inject
	private AccountMonitor account;
	@Inject
	private LocationMonitor location;
	@Inject
	private CrystalMonitor crystal;
	@Inject
	private WarningThresholds thresholds;
	@Inject
	private SafeguardMonitor safeguard;

	/** True where entrance warnings apply: an enabled account at an entrance's location. */
	public boolean applyHere()
	{
		return account.isAccountTypeEnabled() && location.isAtEntranceLocation();
	}

	/** The warning for this entrance, or null when the crystal is ready for it. */
	public Warning warningFor(LocatedEntrance located)
	{
		if (located.getDefinition().isEscapeCrystalDisabled()) return Warning.of(Kind.CRYSTAL_DOES_NOT_WORK);
		CrystalState state = crystal.getState();
		if (!state.isInactivityTeleportActive()) return Warning.of(Kind.CRYSTAL_INACTIVE);
		int maximum = getExceededMaximumSeconds(located);
		return maximum > 0 ? new Warning(Kind.SETTING_TOO_HIGH, state.getInactivitySeconds(), maximum, null) : null;
	}

	/**
	 * The six-hour warning at this entrance, or null: only at an entrance where logging out could hit the logout
	 * bug and the crystal works, while the player is in its boss's lobby and the warning is due.
	 */
	public Warning logoutBugWarningFor(LocatedEntrance located)
	{
		if (!located.getDefinition().shouldDeprioritizeForLogoutBug()) return null;
		SafeguardDefinition boss = safeguard.getLobbySixHourWarning();
		return boss == null ? null : new Warning(Kind.LOGOUT_BUG, 0, 0, boss);
	}

	/**
	 * The encounter's maximum when the crystal's setting is above it, otherwise zero. Only an active crystal at
	 * a boss or raid's entrance where it works can be set too high.
	 */
	public int getExceededMaximumSeconds(LocatedEntrance located)
	{
		CrystalState state = crystal.getState();
		if (!state.isInactivityTeleportActive() || located.getDefinition().isEscapeCrystalDisabled()) return 0;
		RegionDefinition encounter = EntranceIndex.encounterOf(located.getDefinition());
		if (encounter == null) return 0;
		int maximum = thresholds.get(encounter);
		return state.getInactivitySeconds() > maximum ? maximum : 0;
	}
}
