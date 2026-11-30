package com.escapecrystalnotify.safeguard;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import java.awt.Color;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A boss with a logout safeguard and six-hour warning: its settings, where its lobby and
 * encounter are, and the names used in its notices. Everything else about the two bosses is shared.
 * The lobby is where its notice panel and six-hour warning show; logout is blocked in its regions outside it.
 */
public enum SafeguardBoss
{
	LEVIATHAN("Leviathan", "Leviathan", null, "displayLeviathanFixInfo",
		RegionDefinition.BOSS_THE_LEVIATHAN, Set.of(525092, 525093, 527139, 527140, 527141, 529188),
		EscapeCrystalNotifyConfig::leviathanLogoutSafeguardMode, EscapeCrystalNotifyConfig::leviathanSixHourMode,
		EscapeCrystalNotifyConfig::leviathanSixHourWarningTicks, EscapeCrystalNotifyConfig::displayLeviathanBugInfo,
		EscapeCrystalNotifyConfig::displayLeviathanFixInfo, EscapeCrystalNotifyConfig::displayLeviathanLogoutSetting,
		EscapeCrystalNotifyConfig::leviathanLogoutBugHighlightColor, EscapeCrystalNotifyConfig::leviathanLogoutBugMessage),
	DOOM("Doom", "Doom of Mokhaiotl", "Left-Click enabled between floors", "displayDoomFixInfo",
		RegionDefinition.BOSS_DOOM_OF_MOKHAIOTL, Set.of(335016, 335017, 335018, 337064, 337065, 337066),
		EscapeCrystalNotifyConfig::doomLogoutSafeguardMode, EscapeCrystalNotifyConfig::doomSixHourMode,
		EscapeCrystalNotifyConfig::doomSixHourWarningTicks, EscapeCrystalNotifyConfig::displayDoomBugInfo,
		EscapeCrystalNotifyConfig::displayDoomFixInfo, EscapeCrystalNotifyConfig::displayDoomLogoutSetting,
		EscapeCrystalNotifyConfig::doomLogoutBugHighlightColor, EscapeCrystalNotifyConfig::doomLogoutBugMessage);

	/** The short name used in menus, headers and the settings section, such as "Doom". */
	private final String shortName;
	/** The full name used in the "has been fixed" notice. */
	private final String fullName;
	/** Extra protected-status line for bosses whose logout is unblocked between floors, or null. */
	private final String protectedNote;
	private final String fixInfoKey;
	/** The regions of the encounter itself. */
	private final Set<Integer> regionIds;
	private final Set<Integer> lobbyChunkIds;
	private final Function<EscapeCrystalNotifyConfig, SafeguardAccountType> logoutMode;
	private final Function<EscapeCrystalNotifyConfig, SafeguardAccountType> sixHourMode;
	private final Function<EscapeCrystalNotifyConfig, Integer> sixHourWarningTicks;
	private final Predicate<EscapeCrystalNotifyConfig> displayBugInfo;
	private final Predicate<EscapeCrystalNotifyConfig> displayFixInfo;
	private final Predicate<EscapeCrystalNotifyConfig> displayLogoutSetting;
	private final Function<EscapeCrystalNotifyConfig, Color> highlightColor;
	private final Function<EscapeCrystalNotifyConfig, String> logoutBugMessage;

	SafeguardBoss(String shortName, String fullName, String protectedNote, String fixInfoKey,
		RegionDefinition encounter, Set<Integer> lobbyChunkIds,
		Function<EscapeCrystalNotifyConfig, SafeguardAccountType> logoutMode,
		Function<EscapeCrystalNotifyConfig, SafeguardAccountType> sixHourMode,
		Function<EscapeCrystalNotifyConfig, Integer> sixHourWarningTicks,
		Predicate<EscapeCrystalNotifyConfig> displayBugInfo, Predicate<EscapeCrystalNotifyConfig> displayFixInfo,
		Predicate<EscapeCrystalNotifyConfig> displayLogoutSetting,
		Function<EscapeCrystalNotifyConfig, Color> highlightColor,
		Function<EscapeCrystalNotifyConfig, String> logoutBugMessage)
	{
		this.shortName = shortName;
		this.fullName = fullName;
		this.protectedNote = protectedNote;
		this.fixInfoKey = fixInfoKey;
		this.regionIds = encounter.getEncounterRegionIdSet();
		this.lobbyChunkIds = lobbyChunkIds;
		this.logoutMode = logoutMode;
		this.sixHourMode = sixHourMode;
		this.sixHourWarningTicks = sixHourWarningTicks;
		this.displayBugInfo = displayBugInfo;
		this.displayFixInfo = displayFixInfo;
		this.displayLogoutSetting = displayLogoutSetting;
		this.highlightColor = highlightColor;
		this.logoutBugMessage = logoutBugMessage;
	}

	/** The boss whose lobby the player is in, or null. The lobbies never overlap. */
	public static SafeguardBoss atLobby(LocationMonitor location)
	{
		for (SafeguardBoss boss : values())
		{
			if (boss.isAtLobby(location)) return boss;
		}
		return null;
	}

	public boolean isAtLobby(LocationMonitor location) { return lobbyChunkIds.contains(location.getCurrentChunkId()); }
	public boolean isAtRegion(LocationMonitor location) { return isRegion(location.getCurrentRegionId()); }
	public boolean isRegion(int regionId) { return regionIds.contains(regionId); }
	public Set<Integer> getLobbyChunkIds() { return lobbyChunkIds; }

	public SafeguardAccountType logoutMode(EscapeCrystalNotifyConfig config) { return logoutMode.apply(config); }
	/** True when the logout safeguard is set to anything but disabled, whatever the account type. */
	public boolean isLogoutModeSelected(EscapeCrystalNotifyConfig config) { return logoutMode(config) != SafeguardAccountType.DISABLED; }
	public SafeguardAccountType sixHourMode(EscapeCrystalNotifyConfig config) { return sixHourMode.apply(config); }
	public int sixHourWarningTicks(EscapeCrystalNotifyConfig config) { return sixHourWarningTicks.apply(config); }
	public boolean displayBugInfo(EscapeCrystalNotifyConfig config) { return displayBugInfo.test(config); }
	public boolean displayFixInfo(EscapeCrystalNotifyConfig config) { return displayFixInfo.test(config); }
	public boolean displayLogoutSetting(EscapeCrystalNotifyConfig config) { return displayLogoutSetting.test(config); }
	public Color highlightColor(EscapeCrystalNotifyConfig config) { return highlightColor.apply(config); }
	public String logoutBugMessage(EscapeCrystalNotifyConfig config) { return logoutBugMessage.apply(config); }

	/** The config key that hides the "has been fixed" notice. */
	public String getFixInfoKey() { return fixInfoKey; }
	/** The target of this boss's "Confirm fix" menu entry. */
	public String getFixTarget() { return shortName + " logout bug"; }
	public String getBugHeader() { return "WARNING: " + shortName.toUpperCase() + " BUG"; }
	public String getFixedHeader() { return shortName.toUpperCase() + " BUG FIXED"; }
	public String getFixInfoText()
	{
		return "The " + fullName + " logout bug has been fixed. Safeguards are now disabled by default and remain available as an optional setting.";
	}
	public String getInstructionText()
	{
		return "Navigate to the '" + shortName + " Safeguards' section in the 'Escape Crystal Notify' settings to enable left-click logout prevention and/or hide this panel";
	}
	public String getProtectedNote() { return protectedNote; }
}
