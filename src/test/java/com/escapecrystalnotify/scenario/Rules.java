package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.location.areas.AreaResult;
import com.escapecrystalnotify.scenario.Place.Area;
import java.util.ArrayList;
import java.util.List;

/**
 * What the plugin should do, written out from the spec rather than taken from the plugin, in the three steps the
 * plugin decides in (see docs/scenario-tests.md):
 * <ol>
 * <li>{@link #area}, {@link #strongest} and {@link #warns}: does being at this place warn?</li>
 * <li>{@link #accountEnabled}: is the plugin switched on for this account?</li>
 * <li>{@link #sent}: what gets sent, given only whether steps 1 and 2 both said yes.</li>
 * </ol>
 * Each step reads only its own inputs, which is what lets the tests cross each step's inputs fully on their own.
 */
public final class Rules
{
	/**
	 * Ticks the server takes to start the inactivity teleport after its idle count reaches the crystal's delay. The
	 * time left before the teleport is the delay plus these, less the idle ticks.
	 */
	public static final int SERVER_TELEPORT_LEAD_TICKS = 2;

	private Rules()
	{
	}

	// ---- Step 1: does being here warn? ----

	/**
	 * What one area says about a place in it. Its rules are checked in this order, and the first that applies
	 * decides: its quest done, its safe rule, group hardcore only (safe only in its own part), its type switched
	 * off, only its entrance warning, only dangerous in an instance. {@code everyType} works out where its entrances
	 * warn, which the area type settings do not change.
	 */
	public static AreaResult area(Area area, boolean entrancePart, boolean instanced, Player player, Config config,
		boolean everyType)
	{
		if (area.quest != null && player.quests.done(area.quest)) return AreaResult.NONE;
		if (safeRuleHolds(area.safe, player, config)) return AreaResult.SAFE;
		if (area.groupHardcoreOnly && !player.account.atRiskInGroupHardcoreAreas())
		{
			return config.groupHardcoreRegionsSafe && !entrancePart ? AreaResult.SAFE : AreaResult.NONE;
		}
		boolean selected = everyType || config.types.contains(area.type) || config.teleportDisabled && area.teleportDisabled;
		if (!selected) return AreaResult.NONE;
		if (entrancePart && area.onlyEntranceWarns) return AreaResult.ENTRANCE;
		if (area.onlyInInstance && !instanced) return area.hasEntrance ? AreaResult.ENTRANCE : AreaResult.NONE;
		return AreaResult.DANGEROUS;
	}

	public static boolean safeRuleHolds(Place.SafeRule rule, Player player, Config config)
	{
		switch (rule)
		{
			case ALWAYS: return true;
			case WHILE_REVIVE_UNUSED: return player.diary.reviveAvailable();
			case WHILE_REVIVE_UNUSED_WITH_SETTING: return config.excludeZulrahWithDiary && player.diary.reviveAvailable();
			default: return false;
		}
	}

	/** Where several areas apply, the strongest result: dangerous, then safe, then entrance, then none. */
	public static AreaResult strongest(AreaResult... results)
	{
		List<AreaResult> order = List.of(AreaResult.DANGEROUS, AreaResult.SAFE, AreaResult.ENTRANCE);
		for (AreaResult each : order)
		{
			for (AreaResult result : results) if (result == each) return each;
		}
		return AreaResult.NONE;
	}

	/** True when a teleport-disabled area still considered (its quest not done) applies at the place. */
	public static boolean teleportDisabledHere(Area area, Player player)
	{
		return area.teleportDisabled && !(area.quest != null && player.quests.done(area.quest));
	}

	/**
	 * The player's own settings over the table: an excluded region never warns, an included one always does,
	 * then dangerous warns, safe does not, and anything else warns only with Display Everywhere on.
	 */
	public static boolean warns(AreaResult table, int regionId, Config config)
	{
		if (config.excluded.contains(regionId)) return false;
		if (config.included.contains(regionId)) return true;
		if (table == AreaResult.DANGEROUS) return true;
		if (table == AreaResult.SAFE) return false;
		return config.everywhere;
	}

	/** What the area at a described place says, or NONE where there is none. */
	public static AreaResult table(Place place, Player player, Config config)
	{
		return place.area == null ? AreaResult.NONE : area(place.area, place.entrancePart, place.instanced, player, config, false);
	}

	public static boolean warns(Place place, Player player, Config config)
	{
		return warns(table(place, player, config), place.regionId(), config);
	}

	/**
	 * True where the player's settings make this place safe: an excluded region, or one the table makes safe and
	 * the include list does not override.
	 */
	public static boolean safe(Place place, Player player, Config config)
	{
		if (config.excluded.contains(place.regionId())) return true;
		return !config.included.contains(place.regionId()) && table(place, player, config) == AreaResult.SAFE;
	}

	/** True where the crystal cannot teleport the player out, whatever the settings. */
	public static boolean teleportDisabledHere(Place place, Player player)
	{
		return place.area != null && teleportDisabledHere(place.area, player);
	}

	// ---- Step 2: is the plugin on for this account? ----

	public static boolean accountEnabled(Account account, Config config)
	{
		return !config.requireHardcore || account.isHardcore();
	}

	// ---- Step 3: what gets sent ----

	/**
	 * The notifications in the first {@code ticks} ticks after arriving, each as "notice@tick", counting the
	 * arrival tick as 1. {@code watching} is steps 1 and 2 together: the place warns and the account is on.
	 * <ul>
	 * <li>Nothing while combat is required and the player has not fought this session.</li>
	 * <li>Missing, inactive and time remaining share one slot a tick, in that order: each tick sends the first
	 * one raised and switched on. A raised one switched off stays raised and is never sent.</li>
	 * <li>Left click has its own slot, after the shared one.</li>
	 * </ul>
	 */
	public static List<String> sent(boolean watching, Player player, Config config, int ticks)
	{
		List<String> sent = new ArrayList<>();
		if (!watching) return sent;
		if (config.requireCombat && player.combat == Player.Combat.OUT_OF_COMBAT) return sent;
		Crystal crystal = player.crystal;
		boolean missing = !crystal.withPlayer();
		boolean inactive = !crystal.active;
		boolean leftClick = crystal.withPlayer() && !crystal.leftClickTeleport;
		int crossing = timeRemainingTick(crystal, config);
		boolean timeRemaining = false;
		for (int tick = 1; tick <= ticks; tick++)
		{
			if (tick == crossing) timeRemaining = true;
			if (missing && config.notifyMissing)
			{
				sent.add(Notice.MISSING + "@" + tick);
				missing = false;
			}
			else if (inactive && config.notifyInactive)
			{
				sent.add(Notice.INACTIVE + "@" + tick);
				inactive = false;
			}
			else if (timeRemaining && config.threshold != 0)
			{
				sent.add(Notice.TIME_REMAINING + "@" + tick);
				timeRemaining = false;
			}
			if (leftClick && config.notifyLeftClick)
			{
				sent.add(Notice.LEFT_CLICK + "@" + tick);
				leftClick = false;
			}
		}
		return sent;
	}

	// ---- What is displayed ----

	/** Each crystal display, as {@link #displays} names what it shows. */
	public static final String INFO_BOX = "info box";
	public static final String ACTIVE_WIDGET = "active widget";
	public static final String INACTIVE_WIDGET = "inactive widget";
	public static final String INVENTORY_ACTIVE = "inventory active";
	public static final String INVENTORY_INACTIVE = "inventory inactive";
	public static final String HIGHLIGHT_ACTIVE = "non-hardcore highlight active";
	public static final String HIGHLIGHT_INACTIVE = "non-hardcore highlight inactive";
	public static final String OUTLINE_ACTIVE = "outline active";
	public static final String OUTLINE_INACTIVE = "outline inactive";
	public static final String CIRCLE_ACTIVE = "circle active";
	public static final String CIRCLE_INACTIVE = "circle inactive";
	public static final String CRYSTAL_3D = "3d crystal";
	public static final String TELEPORT_DISABLED_PANEL = "teleport-disabled panel";

	/**
	 * Where a crystal display draws, from steps 1 and 2: with its own setting on and the account on, in a warning
	 * region, or anywhere it is set to show everywhere except a region the settings make safe. The inventory's
	 * "everywhere" includes safe regions too, so the crystal item always shows its state.
	 */
	public static boolean shown(boolean enabled, boolean everywhere, boolean includesSafe, boolean warns, boolean safe,
		boolean accountEnabled)
	{
		return enabled && accountEnabled && (warns || everywhere && (includesSafe || !safe));
	}

	/**
	 * Everything the crystal displays show at this place, for a profile that sets each display's switches and gives
	 * the inventory and outline settings visible colours and fills:
	 * <ul>
	 * <li>The info box, 3D crystal, outline and circle: where {@link #shown}. The outline and circle are drawn in
	 * their active colour while the crystal's inactivity teleport is running (it is carried and switched on), and in
	 * their inactive colour otherwise.</li>
	 * <li>The on-screen widget: where shown, the active one while the teleport is running, unless set to show only
	 * the inactive one; otherwise the inactive one.</li>
	 * <li>The inventory: over a carried crystal (in the inventory or worn), in its active or inactive colour by the
	 * crystal's own switch. Where its display is off or the account is off but a non-hardcore account allows the
	 * highlight, the highlight instead, over the same regions.</li>
	 * <li>The teleport-disabled panel: where the crystal cannot teleport, with its setting on, for an account the
	 * plugin is on for.</li>
	 * </ul>
	 */
	public static java.util.SortedSet<String> displays(Place place, Player player, Config config)
	{
		java.util.SortedSet<String> shown = new java.util.TreeSet<>();
		boolean warns = warns(place, player, config);
		boolean safe = safe(place, player, config);
		boolean on = accountEnabled(player.account, config);
		Crystal crystal = player.crystal;
		boolean running = crystal.withPlayer() && crystal.active;

		if (shown(config.flag("enableInfoBox"), config.flag("alwaysDisplayInfoBox"), false, warns, safe, on)) shown.add(INFO_BOX);
		if (shown(config.flag("enableCrystal3d"), config.flag("crystal3dDisplayEverywhere"), false, warns, safe, on)) shown.add(CRYSTAL_3D);
		if (shown(config.flag("enablePlayerOutline"), config.flag("alwaysDisplayPlayerOutline"), false, warns, safe, on))
		{
			shown.add(running ? OUTLINE_ACTIVE : OUTLINE_INACTIVE);
		}
		if (shown(config.flag("enablePlayerCircle"), config.flag("alwaysDisplayPlayerCircle"), false, warns, safe, on))
		{
			shown.add(running ? CIRCLE_ACTIVE : CIRCLE_INACTIVE);
		}
		if (shown(config.flag("enableOnScreenWidget"), config.flag("alwaysDisplayOnScreenWidget"), false, warns, safe, on))
		{
			if (!running) shown.add(INACTIVE_WIDGET);
			else if (!config.flag("onlyDisplayInactiveOnScreenWidget")) shown.add(ACTIVE_WIDGET);
		}
		boolean carried = crystal.location == Crystal.Location.INVENTORY || crystal.location == Crystal.Location.WORN;
		boolean inventoryRegion = warns || config.flag("alwaysDisplayInventory");
		if (carried && inventoryRegion)
		{
			if (config.flag("enableInventoryDisplay") && on) shown.add(crystal.active ? INVENTORY_ACTIVE : INVENTORY_INACTIVE);
			else if (!on && config.flag("enableNonHardcoreInventoryHighlight") && !player.account.isHardcore())
			{
				shown.add(crystal.active ? HIGHLIGHT_ACTIVE : HIGHLIGHT_INACTIVE);
			}
		}
		if (teleportDisabledHere(place, player) && config.teleportDisabled && on) shown.add(TELEPORT_DISABLED_PANEL);
		return shown;
	}

	// ---- Entrances ----

	/** What an entrance is, as far as its warnings go. */
	public enum EntranceKind
	{
		/** Warned about, its "Enter" option moved down. */
		ORDINARY,
		/** Warned about, its "Enter" option left first. */
		PRIORITIZED,
		/** The crystal cannot teleport from past it, whatever its state. */
		CRYSTAL_DOES_NOT_WORK
	}

	/** The crystal warning an entrance shows, strongest first. */
	public enum EntranceWarning
	{
		CRYSTAL_DOES_NOT_WORK,
		CRYSTAL_INACTIVE,
		SETTING_TOO_HIGH
	}

	/**
	 * True where entrances are warned about: in a warning region, or in a region an area of any type makes dangerous
	 * or only warns about its entrance, unless the player excluded it. The area type settings never hide an entrance.
	 */
	public static boolean atEntranceLocation(Place place, Player player, Config config)
	{
		if (warns(place, player, config)) return true;
		if (place.area == null || config.excluded.contains(place.regionId())) return false;
		AreaResult everyType = area(place.area, place.entrancePart, place.instanced, player, config, true);
		return everyType == AreaResult.DANGEROUS || everyType == AreaResult.ENTRANCE;
	}

	/** True when deaths in the area cost this account its status, so its entrance counts. */
	public static boolean countsFor(Area area, Account account)
	{
		return !area.groupHardcoreOnly || account.atRiskInGroupHardcoreAreas();
	}

	/**
	 * The crystal warning for an entrance, or null when the crystal is ready for it: it does not work past the
	 * entrance; or it is missing or switched off; or, at a boss or raid's entrance, its delay is above the limit.
	 */
	public static EntranceWarning entranceWarning(EntranceKind kind, boolean encounter, Crystal crystal, int limitSeconds)
	{
		if (kind == EntranceKind.CRYSTAL_DOES_NOT_WORK) return EntranceWarning.CRYSTAL_DOES_NOT_WORK;
		if (!(crystal.withPlayer() && crystal.active)) return EntranceWarning.CRYSTAL_INACTIVE;
		return encounter && seconds(crystal.delayTicks) > limitSeconds ? EntranceWarning.SETTING_TOO_HIGH : null;
	}

	/** Ticks as whole seconds, as the crystal's setting is shown. */
	public static int seconds(int ticks)
	{
		return (int) Math.round(ticks * 0.6);
	}

	/**
	 * What an entrance the player stands by shows: the overlay's warning, the warning put above its "Enter"
	 * option, and whether right-clicking it offers to set the limit. An entrance counts at the entrance location,
	 * for an account its area's deaths cost, while the player is not already past it.
	 * <ul>
	 * <li>The overlay shows the crystal warning with its setting on, for an account the plugin is on for. At an
	 * entrance marked to show it, a missing or inactive crystal's warning also writes the menu's text.</li>
	 * <li>The menu puts a missing or inactive crystal's warning, or a setting above the limit, above "Enter", with its
	 * setting on, for an account the plugin is on for, off PvP worlds, unless the entrance is prioritized or the
	 * crystal does not work past it.</li>
	 * <li>"Set crystal limit" is offered at a boss or raid's entrance where the crystal works, with its setting on,
	 * for an account the plugin is on for.</li>
	 * </ul>
	 */
	public static EntranceShows entrance(EntranceKind kind, boolean overlayText, Place place, boolean past, Player player,
		Config config, boolean pvp, int limitSeconds)
	{
		boolean encounter = place.area.type == com.escapecrystalnotify.location.areas.AreaType.BOSS
			|| place.area.type == com.escapecrystalnotify.location.areas.AreaType.RAID;
		boolean valid = atEntranceLocation(place, player, config) && countsFor(place.area, player.account) && !past;
		boolean on = accountEnabled(player.account, config);
		EntranceWarning warning = valid && on ? entranceWarning(kind, encounter, player.crystal, limitSeconds) : null;
		EntranceWarning overlay = config.flag("displayEntranceOverlay") ? warning : null;
		boolean text = overlayText && overlay == EntranceWarning.CRYSTAL_INACTIVE;
		String menu = null;
		if (warning != null && kind == EntranceKind.ORDINARY && config.flag("deprioritizeEntranceEnterOption") && !pvp)
		{
			menu = warning == EntranceWarning.SETTING_TOO_HIGH
				? "Crystal setting too high (" + seconds(player.crystal.delayTicks) + "s > " + limitSeconds + "s)"
				: "Where's Your Crystal?";
		}
		boolean setLimit = valid && on && encounter && kind != EntranceKind.CRYSTAL_DOES_NOT_WORK && config.flag("showSetCrystalMaximumOption");
		return new EntranceShows(overlay, text, menu, setLimit);
	}

	/** What an entrance shows: see {@link #entrance}. */
	public static final class EntranceShows
	{
		public final EntranceWarning overlay;
		/** The overlay wrote the menu's warning text. */
		public final boolean overlayText;
		public final String menu;
		public final boolean setLimit;

		public EntranceShows(EntranceWarning overlay, boolean overlayText, String menu, boolean setLimit)
		{
			this.overlay = overlay;
			this.overlayText = overlayText;
			this.menu = menu;
			this.setLimit = setLimit;
		}

		@Override
		public boolean equals(Object other)
		{
			return other instanceof EntranceShows && toString().equals(other.toString());
		}

		@Override
		public int hashCode()
		{
			return toString().hashCode();
		}

		@Override
		public String toString()
		{
			return "overlay " + (overlay == null ? "none" : overlay.name().toLowerCase()) + (overlayText ? " with the menu's text" : "") + ", menu " + (menu == null ? "unchanged" : "\"" + menu + "\"")
				+ (setLimit ? ", set limit offered" : "");
		}
	}

	// ---- Safeguards ----

	/** Where the player stands at a safeguarded boss. */
	public enum BossSpot
	{
		/** In the lobby, beside the entrance. */
		LOBBY,
		/** In the encounter, outside the lobby. */
		FIGHT,
		/** In the encounter, with a floor's boss up (bosses with floors only). */
		FLOOR_BOSS_UP,
		/** In the encounter, between floors, once a floor is cleared (bosses with floors only). */
		BETWEEN_FLOORS
	}

	/** A safeguard's "account types" setting: all, hardcore only, or disabled. */
	public static boolean modeOn(com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType mode, Account account)
	{
		switch (mode)
		{
			case ALWAYS: return true;
			case HC_ONLY: return account.isHardcore();
			default: return false;
		}
	}

	/**
	 * True when logging out or hopping needs a right-click: in the encounter outside its lobby, with the logout
	 * safeguard on for this account, except between floors of a boss with floors. The plugin's "hardcore only"
	 * setting does not change it.
	 */
	public static boolean logoutBlocked(BossSpot spot, com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType logoutMode,
		Account account)
	{
		return spot != BossSpot.LOBBY && spot != BossSpot.BETWEEN_FLOORS && modeOn(logoutMode, account);
	}

	/** The six-hour warning, in the lobby: on for this account, once the login has lasted its warning time. */
	public static boolean sixHourWarning(com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType sixHourMode,
		Account account, boolean due)
	{
		return modeOn(sixHourMode, account) && due;
	}

	/** The parts of the lobby panel, each shown or not; see {@link #safeguardPanel}. */
	public enum PanelPart
	{
		BUG_HEADER, FIXED_HEADER, BUG_INFO, FIX_INFO, PROTECTED, SIX_HOUR_WARNING, BUG_INSTRUCTION, FIX_INSTRUCTION
	}

	/**
	 * The lobby panel's parts. With the logout safeguard on for this account: the bug notice and how to change the
	 * setting, with its "display bug info"; and the logout setting, always protected, with its "display logout
	 * setting". With "display fix info", on a hardcore account: the fix notice and how to hide it, which replaces
	 * the instruction, under the fixed header unless the bug header shows. The six-hour warning when it is due. No
	 * panel without any part.
	 */
	public static java.util.SortedSet<PanelPart> safeguardPanel(com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType logoutMode,
		boolean bugInfo, boolean fixInfo, boolean logoutSetting, boolean sixHourWarning, Account account)
	{
		java.util.SortedSet<PanelPart> parts = new java.util.TreeSet<>();
		boolean selected = modeOn(logoutMode, account);
		if (selected && bugInfo)
		{
			parts.add(PanelPart.BUG_HEADER);
			parts.add(PanelPart.BUG_INFO);
		}
		if (fixInfo && account.isHardcore())
		{
			parts.add(PanelPart.FIX_INFO);
			if (!parts.contains(PanelPart.BUG_HEADER)) parts.add(PanelPart.FIXED_HEADER);
			parts.add(PanelPart.FIX_INSTRUCTION);
		}
		else if (selected && bugInfo) parts.add(PanelPart.BUG_INSTRUCTION);
		if (selected && logoutSetting) parts.add(PanelPart.PROTECTED);
		if (sixHourWarning) parts.add(PanelPart.SIX_HOUR_WARNING);
		return parts;
	}

	// ---- Changes while playing ----

	/** Who the player is, their settings and where they stand, at one moment. */
	public static final class Moment
	{
		public final Player player;
		public final Config config;
		public final Place place;

		public Moment(Player player, Config config, Place place)
		{
			this.player = player;
			this.config = config;
			this.place = place;
		}
	}

	/** Something that happens between two ticks: a change to the moment, or the player's input. */
	public interface Change
	{
		Moment apply(Moment moment);

		/** True when this is the player moving the mouse or pressing a key. */
		default boolean input()
		{
			return false;
		}
	}

	/**
	 * What is sent over the first {@code ticks} ticks after logging in, as "notice@tick", with {@code changes}
	 * happening before the tick they are keyed by. Each tick, in order:
	 * <ol>
	 * <li>Idle time: the ticks since the last input, counting the login tick as 1 and an input's tick as 0. Input
	 * drops a time-remaining warning not yet sent.</li>
	 * <li>Outside a warning region, or for an account the plugin is off for, everything raised is dropped and the
	 * player counts as outside.</li>
	 * <li>Inside, combat is noted. On entering (logging in inside, arriving, the region starting to warn, or the
	 * account being switched on), missing, inactive and left-click are raised from the crystal as it is then: they
	 * are not raised again while the player stays, and stay raised until sent, the player leaves, or the crystal is
	 * fixed: carried for missing, switched on for inactive, left-click teleporting (or no longer carried) for left
	 * click.</li>
	 * <li>Time remaining is raised when the time left first falls to the threshold, while the crystal's inactivity
	 * teleport runs.</li>
	 * <li>Sending, as in {@link #sent}, when combat is not required or was within the grace period.</li>
	 * </ol>
	 */
	public static List<String> timeline(Moment start, java.util.Map<Integer, List<Change>> changes, int ticks)
	{
		List<String> sent = new ArrayList<>();
		Moment now = start;
		boolean watching = false;
		boolean wasWithPlayer = false, wasActive = false, wasLeftClick = false;
		boolean missing = false, inactive = false, leftClick = false, timeRemaining = false, inThreshold = false;
		int idle = 0;
		Integer lastCombat = null;
		for (int tick = 1; tick <= ticks; tick++)
		{
			boolean input = false;
			for (Change change : changes.getOrDefault(tick, List.of()))
			{
				now = change.apply(now);
				input |= change.input();
			}
			idle = input ? 0 : idle + 1;
			if (idle == 0) timeRemaining = false;

			Player player = now.player;
			Config config = now.config;
			Crystal crystal = player.crystal;
			if (!warns(now.place, player, config) || !accountEnabled(player.account, config))
			{
				missing = inactive = leftClick = timeRemaining = inThreshold = false;
				watching = false;
			}
			else
			{
				boolean entered = !watching;
				watching = true;
				if (player.combat == Player.Combat.IN_COMBAT) lastCombat = tick;
				boolean withPlayer = crystal.withPlayer();
				boolean active = crystal.active;
				boolean lc = crystal.leftClickTeleport;
				if (entered)
				{
					missing = !withPlayer;
					inactive = !active;
					leftClick = !lc && withPlayer;
				}
				else
				{
					if (!withPlayer && wasWithPlayer) missing = true;
					if (!active && wasActive) inactive = true;
					if (!lc && withPlayer && (wasLeftClick || !wasWithPlayer)) leftClick = true;
				}
				wasWithPlayer = withPlayer;
				wasActive = active;
				wasLeftClick = lc;
				// One still waiting is dropped once the crystal is fixed.
				if (withPlayer) missing = false;
				if (active) inactive = false;
				if (lc || !withPlayer) leftClick = false;
				boolean wasInThreshold = inThreshold;
				int threshold = thresholdTicks(config);
				inThreshold = threshold > 0 && withPlayer && active
					&& Math.max(0, crystal.delayTicks + SERVER_TELEPORT_LEAD_TICKS - idle) <= threshold;
				if (inThreshold && !wasInThreshold) timeRemaining = true;
			}

			boolean combatOpen = !config.requireCombat
				|| lastCombat != null && Math.round((tick - lastCombat) * 0.6) <= config.graceSeconds;
			if (!combatOpen) continue;
			if (missing && config.notifyMissing)
			{
				sent.add(Notice.MISSING + "@" + tick);
				missing = false;
			}
			else if (inactive && config.notifyInactive)
			{
				sent.add(Notice.INACTIVE + "@" + tick);
				inactive = false;
			}
			else if (timeRemaining && config.threshold != 0)
			{
				sent.add(Notice.TIME_REMAINING + "@" + tick);
				timeRemaining = false;
			}
			if (leftClick && config.notifyLeftClick)
			{
				sent.add(Notice.LEFT_CLICK + "@" + tick);
				leftClick = false;
			}
		}
		return sent;
	}

	/** Steps 1, 2 and 3 together, for a described place. */
	public static List<String> onArrival(Player player, Config config, Place place, int ticks)
	{
		return sent(accountEnabled(player.account, config) && warns(place, player, config), player, config, ticks);
	}

	/**
	 * The tick after arriving, counting the arrival as 1, on which the time left before the crystal teleports
	 * first falls to the threshold, with no input since logging in; or -1 when its inactivity teleport is not
	 * running. The server counts one idle tick per tick and starts the teleport {@link #SERVER_TELEPORT_LEAD_TICKS}
	 * after the count reaches the delay, so on tick k the time left is the delay plus the lead, less k.
	 */
	public static int timeRemainingTick(Crystal crystal, Config config)
	{
		if (!crystal.withPlayer() || !crystal.active) return -1;
		return Math.max(1, crystal.delayTicks + SERVER_TELEPORT_LEAD_TICKS - thresholdTicks(config));
	}

	/** The threshold in ticks: as entered for the ticks format, otherwise seconds rounded to the nearest tick. */
	public static int thresholdTicks(Config config)
	{
		return config.timeFormat == InactivityTimeFormat.GAME_TICKS ? config.threshold : (int) Math.round(config.threshold / 0.6);
	}

	/** The time-remaining notification's text: the threshold as entered, in ticks or seconds. */
	public static String timeRemainingMessage(Config config)
	{
		String unit = config.timeFormat == InactivityTimeFormat.GAME_TICKS ? "ticks" : "seconds";
		return "Your escape crystal will teleport you in " + config.threshold + " " + unit + "!";
	}
}
