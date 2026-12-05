package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.differential.FakeGame;
import com.escapecrystalnotify.differential.Scenario.MenuSpec;
import com.escapecrystalnotify.safeguard.overlays.SafeguardPanel;
import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * Each safeguarded boss in the area table, played through the plugin: logging out where the safeguard blocks it,
 * the lobby panel, and the six-hour warning at the entrance. Every logout mode and six-hour mode, on hardcore and
 * regular accounts (with and without the plugin's own "hardcore only"), with each of the panel's three switches,
 * before and after the warning is due, with the crystal ready and not.
 */
public class SafeguardsTest
{
	static final Color HIGHLIGHT = new Color(0x70, 0x71, 0x72);
	static final Color ENTRANCE_FILL = new Color(0x73, 0x74, 0x75);
	/** Below both bosses' limit of 2 seconds. */
	static final Crystal READY = Crystal.ACTIVE.delay(3);
	static final String MESSAGE = "Relog - Close to 6 hour logout";

	static final class Case
	{
		final Bosses.Boss boss;
		final SafeguardAccountType logoutMode;
		final SafeguardAccountType sixHourMode;
		final Player player;
		final Config config;
		final boolean bugInfo, fixInfo, logoutSetting, due;

		Case(Bosses.Boss boss, SafeguardAccountType logoutMode, SafeguardAccountType sixHourMode, Player player, boolean hardcoreOnly,
			boolean bugInfo, boolean fixInfo, boolean logoutSetting, boolean due)
		{
			this.boss = boss;
			this.logoutMode = logoutMode;
			this.sixHourMode = sixHourMode;
			this.player = player;
			this.bugInfo = bugInfo;
			this.fixInfo = fixInfo;
			this.logoutSetting = logoutSetting;
			this.due = due;
			Config config = hardcoreOnly ? Config.DEFAULTS : Config.DEFAULTS.allowNonHardcore();
			this.config = config
				.set(boss.key + "LogoutSafeguardMode", logoutMode)
				.set(boss.key + "SixHourMode", sixHourMode)
				.set("display" + boss.name + "BugInfo", bugInfo)
				.set("display" + boss.name + "FixInfo", fixInfo)
				.set("display" + boss.name + "LogoutSetting", logoutSetting)
				// Due from the first tick, or never.
				.set(boss.key + "SixHourWarningTicks", due ? 1 : 100000)
				.set(boss.key + "LogoutBugHighlightColor", HIGHLIGHT)
				.set("entranceOverlayFillColor", ENTRANCE_FILL);
		}

		@Override
		public String toString()
		{
			return boss.name + ", logout " + logoutMode + ", six-hour " + sixHourMode + (due ? " (due)" : "") + " | " + player + " | " + config;
		}
	}

	static List<Case> cases()
	{
		List<Case> cases = new ArrayList<>();
		Object[][] accounts = {{Account.HARDCORE, true}, {Account.REGULAR, true}, {Account.REGULAR, false}};
		for (Bosses.Boss boss : Bosses.ALL)
		for (SafeguardAccountType logoutMode : SafeguardAccountType.values())
		for (SafeguardAccountType sixHourMode : SafeguardAccountType.values())
		for (Object[] account : accounts)
		for (Crystal crystal : List.of(READY, Crystal.INACTIVE))
		for (int panel = 0; panel < 8; panel++)
		for (boolean due : new boolean[]{false, true})
		{
			Player player = Player.of((Account) account[0]).with(crystal);
			cases.add(new Case(boss, logoutMode, sixHourMode, player, (Boolean) account[1],
				(panel & 1) != 0, (panel & 2) != 0, (panel & 4) != 0, due));
		}
		return cases;
	}

	/** What the safeguard showed at each spot, and at the lobby's entrance. */
	static final class Seen
	{
		final Map<Rules.BossSpot, Boolean> logoutBlocked = new EnumMap<>(Rules.BossSpot.class);
		SortedSet<Rules.PanelPart> panel = new TreeSet<>();
		String entranceOverlay = "none";
		String entranceMenu = "unchanged";

		@Override
		public boolean equals(Object other)
		{
			return other instanceof Seen && toString().equals(other.toString());
		}

		@Override
		public int hashCode()
		{
			return toString().hashCode();
		}

		@Override
		public String toString()
		{
			return "logout blocked " + logoutBlocked + ", panel " + panel + ", entrance overlay " + entranceOverlay + ", entrance menu " + entranceMenu;
		}
	}

	static Seen expected(Case each)
	{
		Seen seen = new Seen();
		Account account = each.player.account;
		for (Rules.BossSpot spot : spots(each.boss)) seen.logoutBlocked.put(spot, Rules.logoutBlocked(spot, each.logoutMode, account));
		boolean sixHour = Rules.sixHourWarning(each.sixHourMode, account, each.due);
		seen.panel = Rules.safeguardPanel(each.logoutMode, each.bugInfo, each.fixInfo, each.logoutSetting, sixHour, account);
		// The crystal warning outranks the six-hour one; only it needs the account switched on.
		boolean crystalWarning = !(each.player.crystal.withPlayer() && each.player.crystal.active) && Rules.accountEnabled(account, each.config);
		if (crystalWarning)
		{
			seen.entranceOverlay = "crystal";
			seen.entranceMenu = "Where's Your Crystal?";
		}
		else if (sixHour)
		{
			seen.entranceOverlay = "six-hour";
			seen.entranceMenu = MESSAGE;
		}
		return seen;
	}

	static List<Rules.BossSpot> spots(Bosses.Boss boss)
	{
		return boss.floorBossNpcs.isEmpty() ? List.of(Rules.BossSpot.LOBBY, Rules.BossSpot.FIGHT) : List.of(Rules.BossSpot.values());
	}

	static Seen play(Case each) throws Exception
	{
		Seen seen = new Seen();
		Bosses.Boss boss = each.boss;
		WorldPoint door = boss.entrance;
		try (Game game = Game.start(each.player, each.config))
		{
			game.loginAt(Place.region("start", Places.NOWHERE.regionId(), null));
			game.teleportTo(at("lobby", door.dx(1)));
			game.spawn("entrance", boss.entranceIsNpc ? FakeGame.Kind.NPC : FakeGame.Kind.GAME_OBJECT, boss.entranceId, door).ticks(2);
			Map<String, String> frame = game.displays();
			seen.panel = panel(frame.get("SafeguardPanel"));
			String colours = frame.getOrDefault("EntranceOverlay", "");
			if (colours.contains(DisplaysTest.hex(ENTRANCE_FILL))) seen.entranceOverlay = "crystal";
			else if (colours.contains(DisplaysTest.hex(HIGHLIGHT))) seen.entranceOverlay = "six-hour";
			MenuSpec enter = boss.entranceIsNpc ? MenuSpec.npc("Enter", boss.name, boss.entranceId) : MenuSpec.object("Enter", boss.entranceId);
			String top = EntrancesTest.plain(game.hover(MenuSpec.cancel(), MenuSpec.walkHere(), enter).get(0));
			if (!top.startsWith("Enter")) seen.entranceMenu = top;
			seen.logoutBlocked.put(Rules.BossSpot.LOBBY, logoutBlocked(game));

			WorldPoint fight = boss.fight;
			game.teleportTo(at("fight", fight)).tick();
			seen.logoutBlocked.put(Rules.BossSpot.FIGHT, logoutBlocked(game));
			if (!boss.floorBossNpcs.isEmpty())
			{
				game.spawn("floor boss", FakeGame.Kind.NPC, boss.floorBossNpcs.get(0), fight.dx(3)).tick();
				seen.logoutBlocked.put(Rules.BossSpot.FLOOR_BOSS_UP, logoutBlocked(game));
				game.spawn("hole", FakeGame.Kind.GAME_OBJECT, boss.floorClearedObjects.get(0), fight.dy(2)).tick();
				seen.logoutBlocked.put(Rules.BossSpot.BETWEEN_FLOORS, logoutBlocked(game));
			}
		}
		return seen;
	}

	static Place at(String name, WorldPoint point)
	{
		Place region = Place.region(name, point.getRegionID(), null);
		return region.shifted(name, point.getX() - region.point.getX(), point.getY() - region.point.getY());
	}

	/** True when hovering the logout button leaves Cancel on top instead of Logout. */
	private static boolean logoutBlocked(Game game)
	{
		return !game.hover(MenuSpec.cancel(), MenuSpec.widget("Logout")).get(0).startsWith("Logout");
	}

	/** The panel's parts, recognised by the panel's own texts. */
	static SortedSet<Rules.PanelPart> panel(String text) throws ReflectiveOperationException
	{
		SortedSet<Rules.PanelPart> parts = new TreeSet<>();
		if (text == null) return parts;
		if (text.contains("BUG FIXED")) parts.add(Rules.PanelPart.FIXED_HEADER);
		else if (text.contains("BUG")) parts.add(Rules.PanelPart.BUG_HEADER);
		if (text.contains(constant("BUG_INFO_TEXT"))) parts.add(Rules.PanelPart.BUG_INFO);
		if (text.contains("logout bug has been fixed")) parts.add(Rules.PanelPart.FIX_INFO);
		if (text.contains(constant("PROTECTED_TEXT"))) parts.add(Rules.PanelPart.PROTECTED);
		if (text.contains(constant("UNPROTECTED_NOTE"))) parts.add(Rules.PanelPart.UNPROTECTED);
		if (text.contains(constant("SIX_HOUR_WARNING_TEXT"))) parts.add(Rules.PanelPart.SIX_HOUR_WARNING);
		if (text.contains("Safeguards' section")) parts.add(Rules.PanelPart.BUG_INSTRUCTION);
		if (text.contains(constant("FIX_INSTRUCTION_TEXT"))) parts.add(Rules.PanelPart.FIX_INSTRUCTION);
		return parts;
	}

	private static String constant(String name) throws ReflectiveOperationException
	{
		java.lang.reflect.Field field = SafeguardPanel.class.getDeclaredField(name);
		field.setAccessible(true);
		return (String) field.get(null);
	}

	@Test
	public void eachSafeguardedBossFollowsItsSettings() throws Exception
	{
		List<String> failures = Parallel.run(cases(), each ->
		{
			Seen actual = play(each);
			Seen expected = expected(each);
			return actual.equals(expected) ? List.of() : List.of(each + ":\n  expected " + expected + "\n  got      " + actual);
		});
		assertTrue(failures.size() + " differ:\n" + String.join("\n", failures.subList(0, Math.min(20, failures.size()))), failures.isEmpty());
	}
}
