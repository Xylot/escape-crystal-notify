package com.escapecrystalnotify.safeguard;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import java.awt.Color;

/**
 * The defaults every boss's safeguard settings share, used both by the config interface's sections and by
 * {@link SafeguardSettings} for a setting that has never been saved.
 */
public final class SafeguardDefaults
{
	private SafeguardDefaults() {}

	public static final SafeguardAccountType LOGOUT_MODE = SafeguardAccountType.DISABLED;
	public static final SafeguardAccountType SIX_HOUR_MODE = SafeguardAccountType.HC_ONLY;
	public static final Color HIGHLIGHT_COLOR = new Color(0, 142, 80, 75);
	public static final String MESSAGE = "Relog - Close to 6 hour logout";
	/** 5 hours 15 minutes. */
	public static final int WARNING_TICKS = 31500;
	public static final int MAX_WARNING_TICKS = 36000;
}
