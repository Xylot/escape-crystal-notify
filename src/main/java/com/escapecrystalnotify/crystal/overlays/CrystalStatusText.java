package com.escapecrystalnotify.crystal.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.util.Ticks;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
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
	/** The longest delay the game allows, 300 seconds. */
	static final int MAX_DELAY_TICKS = Ticks.toTicks(CrystalLimits.MAX_SECONDS);

	/** The settings the kept possible texts were built from, and the texts. Client thread only. */
	private EscapeCrystalNotifyConfig.OverlayDisplayType possibleDisplayFormat;
	private EscapeCrystalNotifyConfig.InactivityTimeFormat possibleTimeFormat;
	private String possibleExpiredText;
	private String possibleMissingText;
	private List<String> possibleTexts;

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
			return formatted(state, remainingTexts, timeFormat);
		}
		if (displayFormat == EscapeCrystalNotifyConfig.OverlayDisplayType.CURRENT_SETTING)
		{
			return getItemModelCurrentSettingDisplayText(timeFormat);
		}
		return "";
	}

	/**
	 * Every text {@link #getItemModelDisplayText} can give with these settings for any delay the game allows, with
	 * digits as 0, such as "00s". Overlays size themselves to the widest so they never change size. Built again only
	 * when these settings change. Every length is kept, not only the longest, because shorter texts are drawn larger.
	 */
	public List<String> getPossibleDisplayTexts(EscapeCrystalNotifyConfig.OverlayDisplayType displayFormat,
		EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat, String timeExpiredText)
	{
		String missingText = config.infoBoxMissingCrystalText();
		if (possibleTexts != null && displayFormat == possibleDisplayFormat && timeFormat == possibleTimeFormat
			&& Objects.equals(timeExpiredText, possibleExpiredText) && Objects.equals(missingText, possibleMissingText))
		{
			return possibleTexts;
		}

		Set<String> texts = new LinkedHashSet<>();
		texts.add(missingText);
		if (displayFormat == EscapeCrystalNotifyConfig.OverlayDisplayType.REMAINING_TIME) texts.add(timeExpiredText);
		if (displayFormat != EscapeCrystalNotifyConfig.OverlayDisplayType.DISABLED)
		{
			for (int ticks = 0; ticks <= MAX_DELAY_TICKS; ticks++)
			{
				texts.add(zeroed(settingText(ticks, timeFormat)));
				if (displayFormat == EscapeCrystalNotifyConfig.OverlayDisplayType.REMAINING_TIME)
				{
					texts.add(zeroed(remainingText(timeFormat, ticks)));
				}
			}
		}
		possibleDisplayFormat = displayFormat;
		possibleTimeFormat = timeFormat;
		possibleExpiredText = timeExpiredText;
		possibleMissingText = missingText;
		possibleTexts = Collections.unmodifiableList(new ArrayList<>(texts));
		return possibleTexts;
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
		if (state != formattedState)
		{
			Arrays.fill(remainingTexts, null);
			Arrays.fill(settingTexts, null);
			formattedState = state;
		}
		String text = texts[timeFormat.ordinal()];
		if (text == null)
		{
			text = texts == remainingTexts ? remainingText(state, timeFormat) : settingText(state, timeFormat);
			texts[timeFormat.ordinal()] = text;
		}
		return text;
	}

	private static String remainingText(CrystalState state, EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat)
	{
		return remainingText(timeFormat, state.getDisplayedTicksUntilTeleport());
	}

	/** The countdown text for this many ticks shown. */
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
		return settingText(state.getInactivityTicks(), timeFormat);
	}

	private static String settingText(int ticks, EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat)
	{
		int seconds = Ticks.toSeconds(ticks);
		switch (timeFormat)
		{
			case GAME_TICKS: return ticks + "t";
			case SECONDS: return seconds + "s";
			case SECONDS_MMSS:
				if (seconds < 0) return "0:00";
				return formatMinutesSeconds(seconds);
			default: return "";
		}
	}

	/** The text with every digit as 0, which is as wide as any other digit in the widget's font. */
	private static String zeroed(String text)
	{
		return text.replaceAll("[0-9]", "0");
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
		return String.format("%d:%02d", minutes, seconds);
	}
}
