package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.TestingAccountType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.TestingZulrahDiary;
import com.escapecrystalnotify.scenario.simulation.FakeGame;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * The debug settings, which only work in a RuneLite developer build: each is played with and without developer
 * mode, and checked to stand in for the real value only there. The account type and Zulrah diary overrides act
 * as the real values would; the login time override decides the six-hour warning; debug entrances are warned about
 * like any entrance, with debug mode on too; and the debug overlay shows with debug mode and its own setting on.
 */
public class DebugOverridesTest
{
	static Config developer(Config config, boolean developerMode)
	{
		return developerMode ? config.developerMode() : config;
	}

	/** The account type override acts as that account type, in a developer build only. */
	@Test
	public void theAccountTypeOverride() throws Exception
	{
		List<Object[]> cases = new ArrayList<>();
		for (Account real : List.of(Account.REGULAR, Account.HARDCORE))
		for (TestingAccountType override : TestingAccountType.values())
		for (boolean developerMode : new boolean[]{false, true})
		{
			cases.add(new Object[]{real, override, developerMode});
		}
		List<String> failures = Parallel.run(cases, each ->
		{
			Account real = (Account) each[0];
			TestingAccountType override = (TestingAccountType) each[1];
			boolean developerMode = (Boolean) each[2];
			Config config = developer(Config.DEFAULTS.set("testingAccountTypeOverride", override), developerMode);
			Account acting = developerMode && override.getAccountType() != null ? Account.of(override.getAccountType()) : real;
			Player player = Player.of(real).with(Crystal.MISSING);
			List<String> mismatches = new ArrayList<>();
			try (Game game = Game.start(player, config))
			{
				for (Place place : List.of(Places.CERBERUS, Places.FIGHT_CAVES))
				{
					List<String> actual = game.arriveAndWait(place, RealAreasTest.TICKS_AT_EACH_PLACE);
					List<String> expected = Rules.onArrival(player.with(acting), config, place, RealAreasTest.TICKS_AT_EACH_PLACE);
					if (!actual.equals(expected)) mismatches.add(player + " at " + place + " | " + config + ": expected " + expected + ", got " + actual);
				}
			}
			return mismatches;
		});
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}

	/** The diary a Zulrah diary override acts as, or null for the real one. */
	static Player.Diary diary(TestingZulrahDiary override)
	{
		switch (override)
		{
			case NOT_COMPLETED: return Player.Diary.NO_ELITE;
			case REVIVE_UNUSED: return Player.Diary.ELITE_REVIVE_UNUSED;
			case REVIVE_USED: return Player.Diary.ELITE_REVIVE_USED;
			default: return null;
		}
	}

	/** The Zulrah diary override decides whether Zulrah is safe, in a developer build, with Zulrah's setting on. */
	@Test
	public void theZulrahDiaryOverride() throws Exception
	{
		List<Object[]> cases = new ArrayList<>();
		for (Player.Diary real : Player.Diary.values())
		for (TestingZulrahDiary override : TestingZulrahDiary.values())
		for (boolean developerMode : new boolean[]{false, true})
		for (boolean setting : new boolean[]{true, false})
		{
			cases.add(new Object[]{real, override, developerMode, setting});
		}
		List<String> failures = Parallel.run(cases, each ->
		{
			Player player = Player.of(Account.HARDCORE).with(Crystal.MISSING).with((Player.Diary) each[0]);
			TestingZulrahDiary override = (TestingZulrahDiary) each[1];
			Config config = Config.DEFAULTS.set("testingZulrahDiaryOverride", override);
			if (!(Boolean) each[3]) config = config.zulrahAlwaysDangerous();
			config = developer(config, (Boolean) each[2]);
			Player acting = (Boolean) each[2] && diary(override) != null ? player.with(diary(override)) : player;
			try (Game game = Game.start(player, config))
			{
				List<String> actual = game.arriveAndWait(Places.ZULRAH, RealAreasTest.TICKS_AT_EACH_PLACE);
				List<String> expected = Rules.onArrival(acting, config, Places.ZULRAH, RealAreasTest.TICKS_AT_EACH_PLACE);
				return actual.equals(expected) ? List.of() : List.of(player + " | " + config + ": expected " + expected + ", got " + actual);
			}
		});
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}

	/** The login time override stands in for the time since login, for each boss's six-hour warning. */
	@Test
	public void theLoginTimeOverride() throws Exception
	{
		List<String> failures = new ArrayList<>();
		for (Bosses.Boss boss : Bosses.ALL)
		for (boolean developerMode : new boolean[]{false, true})
		for (int override : new int[]{-1, 0, 29, 30, 5000})
		{
			Config config = developer(Config.DEFAULTS
				.set(boss.key + "SixHourMode", SafeguardAccountType.ALWAYS)
				.set(boss.key + "SixHourWarningTicks", 30)
				.set("display" + boss.name + "FixInfo", false)
				.set("ticksSinceLoginOverride", override), developerMode);
			// Measured, the login has lasted a few ticks: well short of the warning's 30.
			boolean due = developerMode && override >= 30;
			try (Game game = Game.start(Player.of(Account.HARDCORE).with(SafeguardsTest.READY), config))
			{
				game.loginAt(Places.NOWHERE);
				game.teleportTo(SafeguardsTest.at("lobby", boss.entrance.dx(1))).ticks(2);
				boolean warned = SafeguardsTest.panel(game.displays().get("SafeguardPanel")).contains(Rules.PanelPart.SIX_HOUR_WARNING);
				if (warned != due) failures.add(boss + " | " + config + ": expected the six-hour warning " + (due ? "shown" : "hidden"));
			}
		}
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}

	static final int DEBUG_ENTRANCE = 1234;

	/**
	 * A debug entrance is warned about like any entrance, where entrances are, with debug mode on in a developer
	 * build. Here, an inactive crystal's overlay at a warning region, and nothing where no area applies.
	 */
	@Test
	public void debugEntrances() throws Exception
	{
		List<String> failures = new ArrayList<>();
		for (boolean developerMode : new boolean[]{false, true})
		for (boolean debugMode : new boolean[]{false, true})
		for (boolean listed : new boolean[]{false, true})
		for (Place place : List.of(Places.CERBERUS, Places.NOWHERE))
		{
			Config config = developer(Config.DEFAULTS
				.set("enableDebugMode", debugMode)
				.set("debugEntranceObjects", listed ? String.valueOf(DEBUG_ENTRANCE) : "")
				.set("entranceOverlayFillColor", EntrancesTest.FILL), developerMode);
			boolean expected = developerMode && debugMode && listed && Rules.atEntranceLocation(place, Player.HC_NO_CRYSTAL, config);
			try (Game game = Game.start(Player.of(Account.HARDCORE).with(Crystal.INACTIVE), config))
			{
				game.loginAt(place);
				WorldPoint beside = place.point.dx(2);
				game.spawn("debug entrance", FakeGame.Kind.GAME_OBJECT, DEBUG_ENTRANCE, beside).ticks(2);
				Map<String, String> frame = game.displays();
				boolean shown = frame.getOrDefault("EntranceOverlay", "").contains(DisplaysTest.hex(EntrancesTest.FILL));
				if (shown != expected) failures.add("at " + place + " | " + config + ": expected the debug entrance " + (expected ? "warned about" : "not warned about"));
			}
		}
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}

	/** The debug overlay shows in a developer build with debug mode and its own setting on. */
	@Test
	public void theDebugOverlay() throws Exception
	{
		List<String> failures = new ArrayList<>();
		for (boolean developerMode : new boolean[]{false, true})
		for (boolean debugMode : new boolean[]{false, true})
		for (boolean overlay : new boolean[]{false, true})
		{
			Config config = developer(Config.DEFAULTS.set("enableDebugMode", debugMode).set("showDebugOverlay", overlay), developerMode);
			try (Game game = Game.start(Player.of(Account.HARDCORE), config))
			{
				game.loginAt(Places.CERBERUS).ticks(2);
				boolean shown = game.displays().containsKey("DebugOverlay");
				boolean expected = developerMode && debugMode && overlay;
				if (shown != expected) failures.add(config + ": expected the debug overlay " + (expected ? "shown" : "hidden"));
			}
		}
		assertTrue(String.join("\n", failures), failures.isEmpty());
	}
}
