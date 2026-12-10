package com.escapecrystalnotify.crystal.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.util.Ticks;
import java.awt.Color;
import java.util.Arrays;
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

	/** The state the kept time texts were formatted from, and the texts by time format. Client thread only. */
	private CrystalState formattedState;
	private final String[] remainingTexts = new String[EscapeCrystalNotifyConfig.InactivityTimeFormat.values().length];
	private final String[] settingTexts = new String[EscapeCrystalNotifyConfig.InactivityTimeFormat.values().length];
	private String tooltipText;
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
				return formatted(state, settingTexts, timeFormat);
			}
			if (state.isTimeExpired())
			{
				return timeExpiredText;
			}
			return formatted(state, remainingTexts, timeFormat);
		}
		if (displayFormat == EscapeCrystalNotifyConfig.OverlayDisplayType.CURRENT_SETTING)
		{
			return formatted(state, settingTexts, timeFormat);
		}
		return "";
	}

	/** The countdown text at its longest: the setting itself, in this format. The countdown never shows more. */
	public String getLongestRemainingText(EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat)
	{
		return remainingText(timeFormat, Math.max(0, crystal.getState().getInactivityTicks()));
	}

	public String getItemModelCurrentSettingDisplayText(EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat)
	{
		return formatted(crystal.getState(), settingTexts, timeFormat);
	}

	/**
	 * The time text for this state in this format, from the texts kept for the state. The overlays and info box ask
	 * for it every frame, but the state only changes once per tick, so each text is formatted once per tick.
	 */
	private String formatted(CrystalState state, String[] texts, EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat)
	{
		ensureFormattedState(state);
		String text = texts[timeFormat.ordinal()];
		if (text == null)
		{
			text = texts == remainingTexts ? remainingText(state, timeFormat) : settingText(state, timeFormat);
			texts[timeFormat.ordinal()] = text;
		}
		return text;
	}

	private void ensureFormattedState(CrystalState state)
	{
		if (state != formattedState)
		{
			Arrays.fill(remainingTexts, null);
			Arrays.fill(settingTexts, null);
			tooltipText = null;
			formattedState = state;
		}
	}

	private static String remainingText(CrystalState state, EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat)
	{
		return remainingText(timeFormat, state.getDisplayedTicksUntilTeleport());
	}

	private static String remainingText(EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat, int ticks)
	{
		switch (timeFormat)
		{
			case SECONDS: return Ticks.toSeconds(ticks) + "s";
			case SECONDS_MMSS: return formatMinutesSeconds(Ticks.toSeconds(ticks));
			default: return Integer.toString(ticks);
		}
	}

	private static String settingText(CrystalState state, EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat)
	{
		switch (timeFormat)
		{
			case GAME_TICKS: return state.getInactivityTicks() + "t";
			case SECONDS: return state.getInactivitySeconds() + "s";
			case SECONDS_MMSS:
				if (state.getInactivitySeconds() < 0) return "0:00";
				return formatMinutesSeconds(state.getInactivitySeconds());
			default: return "";
		}
	}

	public String getInfoBoxTooltip()
	{
		CrystalState state = crystal.getState();
		ensureFormattedState(state);
		if (tooltipText == null)
		{
			if (!state.isWithPlayer())
			{
				tooltipText = "Status: MISSING";
			}
			else
			{
				String setting = "(set to " + state.getInactivitySeconds() + " seconds / " + state.getInactivityTicks() + " ticks)";
				tooltipText = state.isActive() ? "Status: ACTIVE " + setting : "Status: DISABLED " + setting;
			}
		}
		return tooltipText;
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
		return String.format("%d:%02d", minutes, seconds);
	}
}
