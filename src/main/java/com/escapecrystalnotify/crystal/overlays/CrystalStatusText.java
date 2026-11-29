package com.escapecrystalnotify.crystal.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import java.awt.Color;
import javax.inject.Inject;
import javax.inject.Singleton;

/** The crystal status text and colours shared by the info box, inventory overlay and on-screen widget. */
@Singleton
public class CrystalStatusText
{
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private CrystalMonitor crystal;

	public String getItemModelDisplayText(EscapeCrystalNotifyConfig.OverlayDisplayType displayFormat,
		EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat, String timeExpiredText)
	{
		CrystalState state = crystal.getState();

		if (!state.isWithPlayer())
		{
			return this.config.infoBoxMissingCrystalText();
		}
		if (displayFormat == EscapeCrystalNotifyConfig.OverlayDisplayType.REMAINING_TIME)
		{
			if (!state.isActive())
			{
				return getItemModelCurrentSettingDisplayText(timeFormat);
			}
			if (state.isTimeExpired())
			{
				return timeExpiredText;
			}
			if (timeFormat == EscapeCrystalNotifyConfig.InactivityTimeFormat.SECONDS)
			{
				return state.getExpectedSecondsUntilTeleport() + "s";
			}
			if (timeFormat == EscapeCrystalNotifyConfig.InactivityTimeFormat.SECONDS_MMSS)
			{
				return formatMinutesSeconds(state.getExpectedSecondsUntilTeleport());
			}
			return Integer.toString(state.getExpectedTicksUntilTeleport());
		}
		if (displayFormat == EscapeCrystalNotifyConfig.OverlayDisplayType.CURRENT_SETTING)
		{
			return getItemModelCurrentSettingDisplayText(timeFormat);
		}
		return "";
	}

	public String getItemModelCurrentSettingDisplayText(EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat)
	{
		CrystalState state = crystal.getState();
		switch (timeFormat)
		{
			case GAME_TICKS: return state.getInactivityTicks() + "t";
			case SECONDS: return state.getInactivitySeconds() + "s";
			case SECONDS_MMSS:
				if (state.getInactivitySeconds() < 0) return "00:00";
				return formatMinutesSeconds(state.getInactivitySeconds());
		}

		return "";
	}

	public String getInfoBoxTooltip()
	{
		CrystalState state = crystal.getState();
		if (!state.isWithPlayer())
		{
			return "Status: MISSING";
		}
		String setting = "(set to " + state.getInactivitySeconds() + " seconds / " + state.getInactivityTicks() + " ticks)";
		return state.isActive() ? "Status: ACTIVE " + setting : "Status: DISABLED " + setting;
	}

	public Color getItemModelDisplayTextColor(EscapeCrystalNotifyConfig.OverlayDisplayType displayFormat)
	{
		CrystalState state = crystal.getState();
		if (!state.isWithPlayer())
		{
			return Color.RED;
		}
		if (displayFormat == EscapeCrystalNotifyConfig.OverlayDisplayType.REMAINING_TIME && state.isTimeExpired() && state.isActive())
		{
			return Color.RED;
		}

		return Color.WHITE;
	}

	private static String formatMinutesSeconds(int totalSeconds)
	{
		int minutes = (totalSeconds % 3600) / 60;
		int seconds = totalSeconds % 60;
		return String.format("%02d:%02d", minutes, seconds);
	}
}
