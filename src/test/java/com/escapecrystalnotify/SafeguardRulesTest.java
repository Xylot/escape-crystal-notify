package com.escapecrystalnotify;

import com.escapecrystalnotify.testing.TestClock;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import com.escapecrystalnotify.safeguard.monitors.SafeguardMonitor;
import com.google.common.primitives.Primitives;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.config.ConfigItem;
import org.junit.Test;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static org.junit.Assert.*;

/**
 * The safeguard rules on their own: when a Doom floor counts as cleared, when each boss's lobby panel shows,
 * and when the six-hour warning applies, including the developer override of the login time.
 */
public class SafeguardRulesTest
{
	private static final SafeguardDefinition LEVIATHAN = SupportedAreas.BOSS_THE_LEVIATHAN.definition().getSafeguard();
	private static final SafeguardDefinition DOOM = SupportedAreas.BOSS_DOOM_OF_MOKHAIOTL.definition().getSafeguard();
	private static final int DOOM_REGION = 5269;
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final Settings settings = new Settings();

	private static final class Settings implements EscapeCrystalNotifyConfig
	{
		SafeguardAccountType logout = SafeguardAccountType.DISABLED;
		SafeguardAccountType sixHour = SafeguardAccountType.DISABLED;
		boolean bugInfo;
		boolean fixInfo;
		boolean logoutSetting;
		int loginOverride = -1;

		@Override public SafeguardAccountType leviathanLogoutSafeguardMode() { return logout; }
		@Override public SafeguardAccountType leviathanSixHourMode() { return sixHour; }
		@Override public boolean displayLeviathanBugInfo() { return bugInfo; }
		@Override public boolean displayLeviathanFixInfo() { return fixInfo; }
		@Override public boolean displayLeviathanLogoutSetting() { return logoutSetting; }
		@Override public int leviathanSixHourWarningTicks() { return 100; }
		@Override public int ticksSinceLoginOverride() { return loginOverride; }
	}

	public SafeguardRulesTest() throws Exception
	{
		CrystalTestSupport.installDefault(plugin);
		PluginTestSupport.set(plugin, "config", settings);
		PluginTestSupport.set(plugin, "developerMode", false);
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
	}

	@Test
	public void aDoomFloorIsClearedByItsBurrowHoleAndNotByOtherObjects() throws Exception
	{
		PluginTestSupport.set(plugin, "regionId", DOOM_REGION);
		monitor().onGameObjectSpawned(object(ObjectID.DOM_DESCEND_HOLE + 1000));
		assertFalse(monitor().isDisabledBySpawn());
		monitor().onGameObjectSpawned(object(ObjectID.DOM_DESCEND_HOLE));
		assertTrue(monitor().isDisabledBySpawn());

		monitor().onNpcSpawned(npc(NpcID.DOM_BOSS + 1000));
		assertTrue("Another NPC on the floor", monitor().isDisabledBySpawn());
		monitor().onNpcSpawned(npc(NpcID.DOM_BOSS_SHIELDED));
		assertFalse("Doom is back on the next floor", monitor().isDisabledBySpawn());
		monitor().onGameObjectSpawned(object(ObjectID.DOM_DESCEND_HOLE_UNIQUE));
		assertTrue(monitor().isDisabledBySpawn());
	}

	/** The floor may have changed while the plugin was switched off, so starting it forgets the floor state. */
	@Test
	public void startingForgetsAClearedFloor() throws Exception
	{
		PluginTestSupport.set(plugin, "disabledBySpawn", true);
		monitor().reset();
		assertFalse(monitor().isDisabledBySpawn());
	}

	/** Outside the Doom regions nothing about Doom is tracked, and any NPC spawn there counts as cleared. */
	@Test
	public void outsideDoomItsHoleAndNpcsDoNothing() throws Exception
	{
		PluginTestSupport.set(plugin, "regionId", 1234);
		monitor().onNpcSpawned(npc(NpcID.DOM_BOSS));
		assertTrue(monitor().isDisabledBySpawn());
		PluginTestSupport.set(plugin, "disabledBySpawn", false);
		monitor().onGameObjectSpawned(object(ObjectID.DOM_DESCEND_HOLE));
		assertFalse(monitor().isDisabledBySpawn());
	}

	@Test
	public void theLobbyPanelShowsOnlyWhenOneOfItsPartsIsOn() throws Exception
	{
		PluginTestSupport.set(plugin, "chunkId", LEVIATHAN.getLobbyChunkIds().iterator().next());
		assertNull("Nothing switched on", monitor().getPanelBoss());

		settings.fixInfo = true;
		assertEquals(LEVIATHAN, monitor().getPanelBoss());
		settings.fixInfo = false;

		settings.bugInfo = true;
		assertNull("Bug info needs the safeguard selected", monitor().getPanelBoss());
		settings.logout = SafeguardAccountType.HC_ONLY;
		assertEquals(LEVIATHAN, monitor().getPanelBoss());
		settings.bugInfo = false;
		assertNull(monitor().getPanelBoss());
		settings.logoutSetting = true;
		assertEquals(LEVIATHAN, monitor().getPanelBoss());
		settings.logoutSetting = false;

		settings.sixHour = SafeguardAccountType.ALWAYS;
		PluginTestSupport.loggedInForTicks(plugin, 100);
		assertEquals("The six-hour warning alone", LEVIATHAN, monitor().getPanelBoss());
		assertEquals(LEVIATHAN, monitor().getLobbySixHourWarning());

		PluginTestSupport.set(plugin, "chunkId", 1);
		assertNull("Outside the lobby", monitor().getPanelBoss());
		assertNull(monitor().getLobbySixHourWarning());
	}

	@Test
	public void theSixHourWarningNeedsItsModeAndTheTime() throws Exception
	{
		PluginTestSupport.loggedInForTicks(plugin, 100);
		assertTrue(monitor().isCloseToSixHourLogout(LEVIATHAN));
		assertFalse("Mode off", monitor().isSixHourWarningShown(LEVIATHAN));
		settings.sixHour = SafeguardAccountType.HC_ONLY;
		assertTrue(monitor().isSixHourWarningShown(LEVIATHAN));
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.NON_HARDCORE);
		assertFalse("Hardcore only", monitor().isSixHourWarningShown(LEVIATHAN));
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
		PluginTestSupport.loggedInForTicks(plugin, 99);
		assertFalse("Not yet", monitor().isSixHourWarningShown(LEVIATHAN));
	}

	/**
	 * RuneLite gives no way to read the login time, so a plugin started part way through a login counts from its
	 * own start. Before it starts there is no session to count.
	 */
	@Test
	public void startedPartWayThroughALoginItCountsFromItsOwnStart() throws Exception
	{
		PluginTestSupport.set(plugin, "loginTime", null);
		assertFalse("Before the plugin starts", monitor().isCloseToSixHourLogout(LEVIATHAN));

		TestClock clock = new TestClock();
		PluginTestSupport.set(plugin, "clock", clock);
		PluginTestSupport.component(plugin, com.escapecrystalnotify.account.monitors.SessionMonitor.class).startUp();
		assertFalse("Just started", monitor().isCloseToSixHourLogout(LEVIATHAN));
		clock.advance(java.time.Duration.ofMillis(100 * 600));
		assertTrue("The warning time after the plugin started", monitor().isCloseToSixHourLogout(LEVIATHAN));
	}

	/** The warning follows wall time, so it comes on time even when no ticks arrive, as while disconnected. */
	@Test
	public void theWarningFollowsTheClockNotTheTicks() throws Exception
	{
		TestClock clock = PluginTestSupport.loggedInForTicks(plugin, 0);
		assertFalse(monitor().isCloseToSixHourLogout(LEVIATHAN));
		clock.advance(java.time.Duration.ofMillis(100 * 600 - 1));
		assertFalse("One millisecond short", monitor().isCloseToSixHourLogout(LEVIATHAN));
		clock.advance(java.time.Duration.ofMillis(1));
		assertTrue(monitor().isCloseToSixHourLogout(LEVIATHAN));
	}

	/** The login time override is for testing: it only applies in a developer build, and -1 turns it off. */
	@Test
	public void theLoginOverrideOnlyAppliesInDeveloperMode() throws Exception
	{
		settings.loginOverride = 100;
		PluginTestSupport.loggedInForTicks(plugin, 0);
		assertFalse(monitor().isCloseToSixHourLogout(LEVIATHAN));
		PluginTestSupport.set(plugin, "developerMode", true);
		assertTrue(monitor().isCloseToSixHourLogout(LEVIATHAN));
		settings.loginOverride = 0;
		PluginTestSupport.loggedInForTicks(plugin, 100);
		assertFalse("An override of 0 is used too", monitor().isCloseToSixHourLogout(LEVIATHAN));
		settings.loginOverride = -1;
		assertTrue("Off at -1", monitor().isCloseToSixHourLogout(LEVIATHAN));
	}

	@Test
	public void eachBossNamesItselfInItsNotices()
	{
		assertEquals("WARNING: LEVIATHAN BUG", LEVIATHAN.getBugHeader());
		assertEquals("DOOM BUG FIXED", DOOM.getFixedHeader());
		assertTrue(DOOM.getInstructionText().startsWith("Reminder: this bug has been fixed. Navigate to the 'Doom Safeguards'"));
		assertTrue(LEVIATHAN.getFixInfoText().startsWith("The Leviathan logout bug"));
		assertEquals("Doom logout bug", DOOM.getFixTarget());
		assertNull(LEVIATHAN.getProtectedNote());
		assertEquals("Left-Click enabled when safe", DOOM.getProtectedNote());
	}

	/**
	 * Every key a boss's settings are read under is a setting the config interface declares, of the type it is
	 * read as and with the same default.
	 */
	@Test
	public void eachBossSettingKeyIsADeclaredSetting() throws Exception
	{
		Map<String, Method> declared = new HashMap<>();
		for (Method method : EscapeCrystalNotifyConfig.class.getDeclaredMethods())
		{
			ConfigItem item = method.getAnnotation(ConfigItem.class);
			if (item != null) declared.put(item.keyName(), method);
		}
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			for (SafeguardSettings.Setting setting : SafeguardSettings.Setting.values())
			{
				String key = setting.key(boss);
				Method method = declared.get(key);
				assertNotNull("No setting has the key " + key, method);
				assertEquals(key, setting.getType(), Primitives.wrap(method.getReturnType()));
				// A key never saved reads as the Setting's default, so it must be the one the settings screen shows.
				assertEquals(key, method.invoke(new EscapeCrystalNotifyConfig() {}), setting.getDefaultValue());
			}
		}
		assertEquals("doomSixHourWarningTicks", SafeguardSettings.Setting.SIX_HOUR_WARNING_TICKS.key(DOOM));
		assertEquals("displayLeviathanFixInfo", SafeguardSettings.Setting.DISPLAY_FIX_INFO.key(LEVIATHAN));
	}

	/**
	 * Players' saved settings are stored under these keys, so they must never change, even if the template and
	 * the Setting table are changed together. A new boss adds its own; it never renames these.
	 */
	@Test
	public void theExistingBossesKeepTheirSavedSettingKeys()
	{
		List<String> keys = new ArrayList<>();
		for (SafeguardDefinition boss : List.of(LEVIATHAN, DOOM))
		{
			for (SafeguardSettings.Setting setting : SafeguardSettings.Setting.values()) keys.add(setting.key(boss));
		}
		assertEquals(List.of(
			"leviathanLogoutSafeguardMode", "displayLeviathanBugInfo", "displayLeviathanFixInfo", "displayLeviathanLogoutSetting",
			"leviathanSixHourMode", "leviathanLogoutBugHighlightColor", "leviathanLogoutBugMessage", "leviathanSixHourWarningTicks",
			"doomLogoutSafeguardMode", "displayDoomBugInfo", "displayDoomFixInfo", "displayDoomLogoutSetting",
			"doomSixHourMode", "doomLogoutBugHighlightColor", "doomLogoutBugMessage", "doomSixHourWarningTicks"), keys);
	}

	/** Each boss marked with .safeguard(...) is safeguarded, and its entrance is one where logout could hit the bug. */
	@Test
	public void eachSafeguardedRegionIsABossWithALogoutBugEntrance()
	{
		assertFalse(SafeguardDefinition.all().isEmpty());
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			assertSame(boss, boss.getArea().getSafeguard());
			assertTrue(boss.toString(), boss.getArea().getEntrance().isLogoutBugPossible());
		}
		assertNull("Zulrah has no safeguard", SupportedAreas.BOSS_ZULRAH.definition().getSafeguard());
	}

	/** Short names become settings keys, so no two bosses may share one. */
	@Test
	public void eachBossHasItsOwnShortName()
	{
		Set<String> names = new HashSet<>();
		for (SafeguardDefinition boss : SafeguardDefinition.all()) assertTrue("Two bosses are called " + boss, names.add(boss.getShortName()));
	}

	@Test
	public void aShortNameMustBeOneCapitalisedWord()
	{
		for (String bad : new String[]{"Duke Sucellus", "doom", "Doom's", "", "9Lives"})
		{
			try
			{
				SafeguardDefinition.safeguard(bad);
				fail(bad);
			}
			catch (IllegalArgumentException expected)
			{
				// As intended.
			}
		}
		assertEquals("Vardorvis2", SafeguardDefinition.safeguard("Vardorvis2").getShortName());
	}

	/**
	 * Every lobby chunk is in one of its boss's own regions, the encounter's or the entrance's, so a mistyped chunk
	 * cannot put the notice somewhere else, and has room left over for the fight: some encounter region of each
	 * boss is not all lobby.
	 */
	@Test
	public void eachLobbyIsInItsBossesOwnRegions()
	{
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			Set<Integer> ownRegions = boss.getArea().getRegionIdSet();
			assertFalse(boss + " has no lobby", boss.getLobbyChunkIds().isEmpty());
			for (int chunk : boss.getLobbyChunkIds())
			{
				assertTrue(boss + " lobby chunk " + chunk + " is in region " + regionOf(chunk), ownRegions.contains(regionOf(chunk)));
			}
			assertNotNull(boss + " has no encounter region outside its lobby", fightChunk(boss));
		}
	}

	/** Lobbies and encounters never overlap, since the lookups return the first boss that matches. */
	@Test
	public void noTwoBossesShareALobbyChunkOrAnEncounterRegion()
	{
		Set<Integer> lobbies = new HashSet<>();
		Set<Integer> encounters = new HashSet<>();
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			for (int chunk : boss.getLobbyChunkIds()) assertTrue(boss + " shares lobby chunk " + chunk, lobbies.add(chunk));
			for (int region : boss.getArea().getOwnRegionIdSet())
			{
				assertTrue(boss + " shares encounter region " + region, encounters.add(region));
			}
		}
	}

	/** The region a chunk ID is in: chunks are 8 tiles and regions 64, so a region is 8 by 8 chunks. */
	static int regionOf(int chunkId)
	{
		int chunkX = chunkId >> 11;
		int chunkY = chunkId & 0x7FF;
		return ((chunkX >> 3) << 8) | (chunkY >> 3);
	}

	/** A chunk of one of the boss's encounter regions that is not in its lobby, or null if there is none. */
	static Integer fightChunk(SafeguardDefinition boss)
	{
		for (int region : new java.util.TreeSet<>(boss.getArea().getOwnRegionIdSet()))
		{
			for (int x = 0; x < 8; x++)
			{
				for (int y = 0; y < 8; y++)
				{
					int chunk = ((((region >> 8) << 3) + x) << 11) | (((region & 0xFF) << 3) + y);
					if (!boss.getLobbyChunkIds().contains(chunk)) return chunk;
				}
			}
		}
		return null;
	}

	private SafeguardMonitor monitor()
	{
		return PluginTestSupport.safeguard(plugin);
	}

	private static GameObject object(int id)
	{
		return answering(GameObject.class, (name, args) -> name.equals("getId") ? id : null);
	}

	private static NPC npc(int id)
	{
		return answering(NPC.class, (name, args) -> name.equals("getId") ? id : null);
	}
}
