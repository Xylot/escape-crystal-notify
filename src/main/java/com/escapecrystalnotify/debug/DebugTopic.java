package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import java.util.function.Predicate;

/**
 * The sections of the debug report, in the order they are shown. Sections with an overlay setting can show on
 * the debug overlay as well as the debug panel; the rest are only on the panel.
 */
public enum DebugTopic
{
	PLAYER_LOCATION(EscapeCrystalNotifyConfig::showPlayerLocationSection),
	ESCAPE_CRYSTAL(EscapeCrystalNotifyConfig::showEscapeCrystalSection),
	ACCOUNT_INFO(EscapeCrystalNotifyConfig::showAccountInfoSection),
	POSSIBLE_ENTRANCES(EscapeCrystalNotifyConfig::showPossibleEntrancesSection),
	VALID_ENTRANCES(EscapeCrystalNotifyConfig::showValidEntrancesSection),
	SPECIAL_REGIONS(EscapeCrystalNotifyConfig::showSpecialRegionSection),
	NOTIFICATIONS(EscapeCrystalNotifyConfig::showNotificationSection),
	REGION_RULES(null),
	WARNING_THRESHOLDS(null),
	SAFEGUARDS(null),
	REGION_TARGETS(null),
	CLIENT(null);

	/** The setting that shows this section on the overlay, or null for a panel-only section. */
	private final Predicate<EscapeCrystalNotifyConfig> overlaySetting;

	DebugTopic(Predicate<EscapeCrystalNotifyConfig> overlaySetting)
	{
		this.overlaySetting = overlaySetting;
	}

	public boolean isShownOnOverlay(EscapeCrystalNotifyConfig config)
	{
		return overlaySetting != null && overlaySetting.test(config);
	}

	public boolean isPanelOnly()
	{
		return overlaySetting == null;
	}
}
