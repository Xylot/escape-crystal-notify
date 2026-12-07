package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.scenario.simulation.FakeGame;
import com.escapecrystalnotify.scenario.simulation.MenuSpec;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.areas.AreaType;
import com.escapecrystalnotify.location.entrances.EntranceDirection;
import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.runelite.api.WorldType;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * Entrance warnings, played through the plugin at a made-up area's entrance, so every kind of entrance can be
 * crossed with everything its warnings read: the overlay, the warning put above "Enter", and "Set crystal limit".
 * Each output has its own on/off setting and reads no other's, so the three are switched on and off together.
 */
public class EntrancesTest
{
	static final Color FILL = new Color(0x40, 0x50, 0x60);
	static final Color PRIORITIZED_FILL = new Color(0x41, 0x51, 0x61);
	static final Color HIGH_FILL = new Color(0x42, 0x52, 0x62);
	static final Color DOES_NOT_WORK_TEXT = new Color(0x43, 0x53, 0x63);
	static final Color HIGH_TEXT = new Color(0x44, 0x54, 0x64);
	static final Color MENU_TEXT = new Color(0x45, 0x55, 0x65);
	static final int ENTRANCE_ID = 61000;
	/** Every made-up encounter starts at the plugin's default limit. */
	static final int LIMIT_SECONDS = AreaDefinition.DEFAULT_LIMIT_SECONDS;
	/** Below the limit: 3 seconds. */
	static final Crystal UNDER_LIMIT = Crystal.ACTIVE.delay(5);
	/** Above it: 60 seconds. */
	static final Crystal OVER_LIMIT = Crystal.ACTIVE.delay(100);

	static final class Case
	{
		final Rules.EntranceKind kind;
		/** The entrance is marked {@code overlayText()}. */
		final boolean overlayText;
		final Place.Area area;
		final Place place;
		final boolean past;
		final Player player;
		final Config config;
		final boolean pvp;

		Case(Rules.EntranceKind kind, boolean overlayText, Place.Area area, Place place, boolean past, Player player, Config config,
			boolean pvp)
		{
			this.kind = kind;
			this.overlayText = overlayText;
			this.area = area;
			this.place = place;
			this.past = past;
			this.player = player;
			this.config = config;
			this.pvp = pvp;
		}

		@Override
		public String toString()
		{
			return kind.name().toLowerCase() + (overlayText ? " overlay-text" : "") + " entrance of " + area + (past ? ", player past it" : "") + (pvp ? ", PvP world" : "")
				+ " | " + player + " | " + config;
		}
	}

	static Config switches(Config config, boolean on)
	{
		return config.with("entrance warnings " + (on ? "on" : "off"), c ->
		{
			for (String key : List.of("displayEntranceOverlay", "deprioritizeEntranceEnterOption", "showSetCrystalMaximumOption"))
			{
				c.others.put(key, String.valueOf(on));
			}
			c.others.put("entranceOverlayFillColor", Config.saved(FILL));
			c.others.put("prioritizedEntranceOverlayFillColor", Config.saved(PRIORITIZED_FILL));
			c.others.put("highSettingOverlayFillColor", Config.saved(HIGH_FILL));
			c.others.put("escapeCrystalDisabledTextColor", Config.saved(DOES_NOT_WORK_TEXT));
			c.others.put("highSettingOverlayTextColor", Config.saved(HIGH_TEXT));
			c.others.put("deprioritizedMenuTextColor", Config.saved(MENU_TEXT));
		});
	}

	static List<Case> cases()
	{
		List<Case> cases = new ArrayList<>();
		Object[][] accounts = {{Account.HARDCORE, true}, {Account.GROUP_HARDCORE, true}, {Account.REGULAR, true}, {Account.REGULAR, false}};
		for (AreaType type : List.of(AreaType.BOSS, AreaType.DUNGEON))
		for (Rules.EntranceKind kind : Rules.EntranceKind.values())
		for (boolean overlayText : new boolean[]{false, true})
		for (boolean groupHardcoreOnly : new boolean[]{false, true})
		for (boolean onlyEntranceWarns : new boolean[]{true, false})
		{
			Place.Area area = new Place.Area("made-up " + type.name().toLowerCase() + (groupHardcoreOnly ? ", group hardcore only" : "")
				+ (onlyEntranceWarns ? ", only its entrance warns" : ""), type);
			area.groupHardcoreOnly = groupHardcoreOnly;
			area.hasEntrance = true;
			area.onlyEntranceWarns = onlyEntranceWarns;
			Place place = SyntheticAreas.place(area, true, false);
			for (boolean past : new boolean[]{false, true})
			for (boolean excluded : new boolean[]{false, true})
			for (boolean everyType : new boolean[]{true, false})
			for (Object[] account : accounts)
			for (Crystal crystal : List.of(Crystal.MISSING, Crystal.INACTIVE, UNDER_LIMIT, OVER_LIMIT))
			for (int settings = 0; settings < 3; settings++)
			{
				boolean on = settings > 0;
				boolean pvp = settings == 2;
				Config config = (Boolean) account[1] ? Config.DEFAULTS : Config.DEFAULTS.allowNonHardcore();
				if (excluded) config = config.exclude(place);
				if (!everyType) config = config.withoutAnyType().withoutTeleportDisabled();
				config = switches(config, on);
				cases.add(new Case(kind, overlayText, area, place, past, Player.of((Account) account[0]).with(crystal), config, pvp));
			}
		}
		return cases;
	}

	/** The area table: the made-up area, its entrance an object given the case's kind and rules, inside to its east. */
	static AreaTable table(Case each)
	{
		return new AreaTable(List.of(SyntheticAreas.build(each.area, SyntheticAreas.OWN_REGION, SyntheticAreas.ENTRANCE_REGION,
			ENTRANCE_ID, e ->
			{
				if (each.kind == Rules.EntranceKind.PRIORITIZED) e.prioritized();
				if (each.kind == Rules.EntranceKind.CRYSTAL_DOES_NOT_WORK) e.crystalDisabled();
				if (each.overlayText) e.overlayText();
				return e.insideWhen(EntranceDirection.EASTWARD);
			})));
	}

	/** What the overlay drew, told apart by the colours {@link #switches} gives each warning. */
	static Rules.EntranceWarning overlay(String colours)
	{
		if (colours == null) return null;
		if (colours.contains(DisplaysTest.hex(HIGH_FILL))) return Rules.EntranceWarning.SETTING_TOO_HIGH;
		if (colours.contains(DisplaysTest.hex(DOES_NOT_WORK_TEXT))) return Rules.EntranceWarning.CRYSTAL_DOES_NOT_WORK;
		if (colours.contains(DisplaysTest.hex(FILL)) || colours.contains(DisplaysTest.hex(PRIORITIZED_FILL))) return Rules.EntranceWarning.CRYSTAL_INACTIVE;
		return null;
	}

	/** True when the overlay wrote the menu's text, told apart by the colour {@link #switches} gives it. */
	static boolean overlayText(String colours)
	{
		return colours != null && colours.contains(DisplaysTest.hex(MENU_TEXT));
	}

	static String plain(String text)
	{
		return text.replaceAll("<[^>]*>", "");
	}

	@Test
	public void eachEntranceShowsWhatItsKindTheCrystalAndTheSettingsSay() throws Exception
	{
		List<String> failures = Parallel.run(cases(), each ->
		{
			try (Game game = Game.start(each.player, each.config, table(each)))
			{
				game.loginAt(each.place.shifted(each.place.name, each.past ? 2 : -2, 0));
				if (each.pvp) game.world(EnumSet.of(WorldType.MEMBERS, WorldType.PVP));
				game.spawn("entrance", FakeGame.Kind.GAME_OBJECT, ENTRANCE_ID, each.place.point).ticks(2);
				Map<String, String> frame = game.displays();
				Rules.EntranceWarning overlay = overlay(frame.get("EntranceOverlay"));
				boolean overlayText = overlayText(frame.get("EntranceOverlay"));
				List<String> hovered = game.hover(MenuSpec.cancel(), MenuSpec.walkHere(), MenuSpec.object("Enter", ENTRANCE_ID));
				String top = plain(hovered.get(0));
				String menu = top.startsWith("Enter") ? null : top;
				List<String> rightClicked = game.rightClick(MenuSpec.cancel(), MenuSpec.walkHere(), MenuSpec.object("Enter", ENTRANCE_ID));
				boolean setLimit = rightClicked.stream().anyMatch(e -> e.startsWith("Set crystal limit"));
				Rules.EntranceShows actual = new Rules.EntranceShows(overlay, overlayText, menu, setLimit);
				Rules.EntranceShows expected = Rules.entrance(each.kind, each.overlayText, each.place, each.past, each.player, each.config, each.pvp, LIMIT_SECONDS);
				return actual.equals(expected) ? List.of() : List.of(each + ": expected " + expected + "; got " + actual);
			}
		});
		assertTrue(failures.size() + " differ:\n" + String.join("\n", failures.subList(0, Math.min(40, failures.size()))),
			failures.isEmpty());
	}
}
