package com.escapecrystalnotify.location.entrances.warnings;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import com.escapecrystalnotify.util.ImageCache;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.function.Function;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;

/**
 * What each valid entrance warns about. The entrance overlay and the "Enter" menu warning both draw from here,
 * so they never show different warnings for one entrance. Each adds its own on/off setting and wording, and the
 * menu also leaves out entrances whose "Enter" option keeps its place (prioritized ones, and those where the
 * crystal does not work) and the crystal warnings on PvP worlds, so the overlay can show a warning the menu does
 * not.
 *
 * <p>The crystal warning ({@link #warningFor}) only applies where {@link #applyHere()}; a safeguarded boss's
 * six-hour warning ({@link #logoutBugWarningFor}) applies whatever the hardcore-only or entrance settings.
 * {@link #topWarningFor} picks one per entrance.
 */
@Singleton
public class EntranceWarnings
{
	/**
	 * Declared in priority order: an entrance's overlay and menu show only the first that applies. Each kind
	 * also says how the overlay draws it: its fill, icon, and text and text colour.
	 */
	public enum Kind
	{
		/** The crystal cannot teleport from past this entrance, whatever its state. */
		CRYSTAL_DOES_NOT_WORK(
				Kind::entranceFill,
				ImageCache::getEntranceIcon,
				config(EscapeCrystalNotifyConfig::escapeCrystalDisabledTextColor),
				text("ESCAPE CRYSTAL", "DOES NOT WORK HERE")
		),
		/**
		 * The crystal is missing or its inactivity teleport is switched off. Only an entrance marked
		 * {@link EntranceDefinition#overlayText} has text: the menu's warning text, in its colour.
		 */
		CRYSTAL_INACTIVE(
				Kind::entranceFill,
				ImageCache::getEntranceIcon,
				config(EscapeCrystalNotifyConfig::deprioritizedMenuTextColor),
				Kind::menuText
		),
		/** The crystal's inactivity setting is above the limit chosen for this encounter. */
		SETTING_TOO_HIGH(
				config(EscapeCrystalNotifyConfig::highSettingOverlayFillColor),
				ImageCache::getEntranceIcon,
				config(EscapeCrystalNotifyConfig::highSettingOverlayTextColor),
				highlight -> new String[]{
					"ESCAPE CRYSTAL SETTING TOO HIGH", "Current: " + highlight.warning.getCurrentSeconds() + "s · Limit: " + highlight.warning.getLimitSeconds() + "s"
				}
		),
		/** Close to the six-hour logout at a safeguarded boss, whose logout bug a relog avoids. */
		LOGOUT_BUG(
				Kind::bossFill,
				ImageCache::getSixHourIcon,
				highlight -> bossFill(highlight).brighter(),
				highlight -> new String[]{highlight.safeguard.logoutBugMessage(highlight.warning.getBoss())}
		);

		/** An icon at a scale, from the image cache; null while it loads. */
		private interface Icon
		{
			BufferedImage get(ImageCache images, double scale);
		}

		private final Function<Highlight, Color> fill;
		private final Icon icon;
		private final Function<Highlight, Color> textColor;
		private final Function<Highlight, String[]> lines;

		Kind(Function<Highlight, Color> fill, Icon icon, Function<Highlight, Color> textColor,
			Function<Highlight, String[]> lines)
		{
			this.fill = fill;
			this.icon = icon;
			this.textColor = textColor;
			this.lines = lines;
		}

		public Color fill(Highlight highlight)
		{
			return fill.apply(highlight);
		}

		public BufferedImage icon(ImageCache images, double scale)
		{
			return icon.get(images, scale);
		}

		public Color textColor(Highlight highlight)
		{
			return textColor.apply(highlight);
		}

		public String[] lines(Highlight highlight)
		{
			return lines.apply(highlight);
		}

		private static Function<Highlight, Color> config(Function<EscapeCrystalNotifyConfig, Color> setting)
		{
			return highlight -> setting.apply(highlight.config);
		}

		private static Function<Highlight, String[]> text(String... lines)
		{
			return highlight -> lines;
		}

		/** The menu's warning text, for an entrance marked to show it; none when it is not, or the text is blank. */
		private static String[] menuText(Highlight highlight)
		{
			String text = highlight.config.deprioritizedMenuText();
			return highlight.entrance.getDefinition().isOverlayText() && text != null && !text.isBlank()
				? new String[]{text} : new String[0];
		}

		private static Color entranceFill(Highlight highlight)
		{
			return highlight.entrance.getDefinition().isPrioritized()
				? highlight.config.prioritizedEntranceOverlayFillColor() : highlight.config.entranceOverlayFillColor();
		}

		private static Color bossFill(Highlight highlight)
		{
			return highlight.safeguard.highlightColor(highlight.warning.getBoss());
		}
	}

	/** What a {@link Kind} needs to work out its colours and text for one entrance's warning. */
	@Value
	public static class Highlight
	{
		EscapeCrystalNotifyConfig config;
		SafeguardSettings safeguard;
		LocatedEntrance entrance;
		Warning warning;
	}

	/**
	 * A warning, with the crystal's setting and the encounter's limit in seconds when the setting is too high,
	 * or the boss for a logout bug warning.
	 */
	@Value
	public static class Warning
	{
		static final Warning CRYSTAL_DOES_NOT_WORK = new Warning(Kind.CRYSTAL_DOES_NOT_WORK, 0, 0, null);
		static final Warning CRYSTAL_INACTIVE = new Warning(Kind.CRYSTAL_INACTIVE, 0, 0, null);

		Kind kind;
		int currentSeconds;
		int limitSeconds;
		SafeguardDefinition boss;

		static Warning of(Kind kind)
		{
			if (kind == Kind.CRYSTAL_DOES_NOT_WORK) return CRYSTAL_DOES_NOT_WORK;
			if (kind == Kind.CRYSTAL_INACTIVE) return CRYSTAL_INACTIVE;
			return new Warning(kind, 0, 0, null);
		}
	}

	@Inject
	private AreaTable table;
	@Inject
	private AccountMonitor account;
	@Inject
	private LocationMonitor location;
	@Inject
	private CrystalMonitor crystal;
	@Inject
	private CrystalLimits limits;
	@Inject
	private SafeguardMonitor safeguard;

	/** True where entrance warnings apply: an enabled account at an entrance's location. */
	public boolean applyHere()
	{
		return account.isAccountTypeEnabled() && location.isAtEntranceLocation();
	}

	/**
	 * The one warning the entrance overlay or menu shows at this entrance, or null: the crystal warning where
	 * {@code crystalWarningsShown}, each under its own settings, and otherwise or without one the six-hour
	 * warning. Every crystal warning outranks the six-hour one, as {@link Kind}'s order says.
	 */
	public Warning topWarningFor(LocatedEntrance located, boolean crystalWarningsShown)
	{
		Warning warning = crystalWarningsShown ? warningFor(located) : null;
		return warning != null ? warning : logoutBugWarningFor(located);
	}

	/** The warning for this entrance, or null when the crystal is ready for it. */
	public Warning warningFor(LocatedEntrance located)
	{
		if (located.getDefinition().isEscapeCrystalDisabled()) return Warning.CRYSTAL_DOES_NOT_WORK;
		CrystalState state = crystal.getState();
		if (!state.isInactivityTeleportActive()) return Warning.CRYSTAL_INACTIVE;
		int limit = exceededLimitSeconds(located, state);
		return limit > 0 ? new Warning(Kind.SETTING_TOO_HIGH, state.getInactivitySeconds(), limit, null) : null;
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
	 * The encounter's limit when the crystal's setting is above it, otherwise zero. Only an active crystal at
	 * a boss or raid's entrance where it works can be set too high.
	 */
	public int getExceededLimitSeconds(LocatedEntrance located)
	{
		CrystalState state = crystal.getState();
		if (!state.isInactivityTeleportActive() || located.getDefinition().isEscapeCrystalDisabled()) return 0;
		return exceededLimitSeconds(located, state);
	}

	private int exceededLimitSeconds(LocatedEntrance located, CrystalState state)
	{
		AreaDefinition encounter = table.getEntrances().encounterOf(located.getDefinition());
		if (encounter == null) return 0;
		int limit = limits.get(encounter);
		return state.getInactivitySeconds() > limit ? limit : 0;
	}
}
