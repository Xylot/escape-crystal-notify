package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.safeguard.SafeguardDefaults;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.escapecrystalnotify.safeguard.SafeguardSettings.Setting;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import com.escapecrystalnotify.safeguard.overlays.SafeguardPanel;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import javax.imageio.ImageIO;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.events.MenuOpened;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.ui.overlay.OverlayMenuEntry;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.PanelComponent;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static com.escapecrystalnotify.testing.Reflect.field;
import static com.escapecrystalnotify.EscapeCrystalNotifyConfig.GROUP;
import static com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class SafeguardTest
{
	private static final SafeguardDefinition LEVIATHAN = SupportedAreas.BOSS_THE_LEVIATHAN.definition().getSafeguard();
	private static final SafeguardDefinition DOOM = SupportedAreas.BOSS_DOOM_OF_MOKHAIOTL.definition().getSafeguard();
	@Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();
	private ConfigManager manager;
	private EscapeCrystalNotifyConfig config;
	private EscapeCrystalNotifyPlugin plugin;
	private SafeguardPanel overlay;

	@Before public void setup() throws Exception
	{
		// Exercise RuneLite's actual config proxy and writes, with an isolated in-memory profile.
		ScheduledExecutorService executor = answering(ScheduledExecutorService.class, (name, a) -> null);
		Constructor<?> constructor = ConfigManager.class.getDeclaredConstructors()[0];
		constructor.setAccessible(true);
		manager = (ConfigManager) constructor.newInstance(null, executor, new EventBus(), null, null, null, null, null);
		Constructor<?> dataConstructor = Class.forName("net.runelite.client.config.ConfigData").getDeclaredConstructor(File.class);
		dataConstructor.setAccessible(true);
		field(ConfigManager.class, "configProfile").set(manager, dataConstructor.newInstance(temporaryFolder.newFile()));
		config = manager.getConfig(EscapeCrystalNotifyConfig.class);
		plugin = new EscapeCrystalNotifyPlugin();
		set("config", config);
		set("configManager", manager);
		set("accountType", HardcoreType.STANDARD_HARDCORE);
		// A login that has only just started, so no six-hour warning applies until a test says otherwise.
		PluginTestSupport.loggedInForTicks(plugin, 0);
		overlay = PluginTestSupport.safeguardPanel(plugin);
		set("safeguardPanel", overlay);
	}

	@Test public void oldSavedModesDoNotOverrideNewDisabledDefaults() throws Exception
	{
		manager.setConfiguration(GROUP, "leviathanSafeguardMode", ALWAYS);
		manager.setConfiguration(GROUP, "doomSafeguardMode", HC_ONLY);
		assertEquals(DISABLED, config.leviathanLogoutSafeguardMode());
		assertEquals(DISABLED, config.doomLogoutSafeguardMode());
		assertTrue(config.displayLeviathanFixInfo());
		assertTrue(config.displayDoomFixInfo());
		assertFalse(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(LEVIATHAN));
		assertFalse(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(DOOM));
		manager.setConfiguration(GROUP, "leviathanLogoutSafeguardMode", ALWAYS);
		manager.setConfiguration(GROUP, "doomLogoutSafeguardMode", HC_ONLY);
		assertTrue(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(LEVIATHAN));
		assertTrue(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(DOOM));
		set("accountType", HardcoreType.NON_HARDCORE);
		assertTrue(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(LEVIATHAN));
		assertFalse(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(DOOM));
	}

	@Test public void logoutIsBlockedInTheFightButNotItsLobbyOrBetweenDoomFloors() throws Exception
	{
		manager.setConfiguration(GROUP, "leviathanLogoutSafeguardMode", ALWAYS);
		manager.setConfiguration(GROUP, "doomLogoutSafeguardMode", ALWAYS);
		set("chunkId", SafeguardRulesTest.fightChunk(LEVIATHAN));
		assertTrue("In the Leviathan fight", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
		set("chunkId", lobbyChunk(LEVIATHAN));
		assertFalse("In the Leviathan lobby", PluginTestSupport.safeguard(plugin).isLogoutBlocked());

		set("chunkId", SafeguardRulesTest.fightChunk(DOOM));
		assertTrue("On a Doom floor", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
		set("chunkId", lobbyChunk(DOOM));
		assertFalse("In the Doom lobby, which is inside a Doom region", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
		set("chunkId", SafeguardRulesTest.fightChunk(DOOM));
		set("disabledBySpawn", true);
		assertFalse("Between Doom floors", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
		set("disabledBySpawn", false);
		manager.setConfiguration(GROUP, "doomLogoutSafeguardMode", DISABLED);
		assertFalse("With the safeguard off", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
	}

	/**
	 * For every safeguarded boss: logout is blocked in the fight and not in its lobby, only while its own safeguard
	 * is on, and, for a boss with floors, not between floors.
	 */
	@Test public void everyBossBlocksLogoutInItsFightButNotItsLobby() throws Exception
	{
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			int fight = SafeguardRulesTest.fightChunk(boss);
			int lobby = lobbyChunk(boss);
			for (SafeguardDefinition other : SafeguardDefinition.all()) manager.setConfiguration(GROUP, Setting.LOGOUT_MODE.key(other), DISABLED);
			set("regionId", SafeguardRulesTest.regionOf(fight));
			set("chunkId", fight);
			set("disabledBySpawn", false);
			assertFalse(boss + " with its safeguard off", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
			for (SafeguardDefinition other : SafeguardDefinition.all())
			{
				if (other != boss) manager.setConfiguration(GROUP, Setting.LOGOUT_MODE.key(other), ALWAYS);
			}
			assertFalse(boss + " with only the other bosses' safeguards on", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
			manager.setConfiguration(GROUP, Setting.LOGOUT_MODE.key(boss), ALWAYS);
			assertTrue("In the " + boss + " fight", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
			if (boss.isDisabledBySpawns())
			{
				set("disabledBySpawn", true);
				assertFalse("Between " + boss + " floors", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
				set("disabledBySpawn", false);
			}
			set("regionId", SafeguardRulesTest.regionOf(lobby));
			set("chunkId", lobby);
			assertFalse("In the " + boss + " lobby", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
			assertSame(boss, PluginTestSupport.safeguard(plugin).getLobbyBoss());
		}
	}

	@Test public void sixHourThresholdsAreIndependentAndHonorLoginOverrideAndBounds() throws Exception
	{
		assertEquals(31500, config.leviathanSixHourWarningTicks());
		assertEquals(31500, config.doomSixHourWarningTicks());
		PluginTestSupport.loggedInForTicks(plugin, 31499);
		assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(LEVIATHAN));
		assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(DOOM));
		PluginTestSupport.loggedInForTicks(plugin, 31500);
		assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(LEVIATHAN));
		assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(DOOM));

		manager.setConfiguration(GROUP, "leviathanSixHourWarningTicks", 32000);
		manager.setConfiguration(GROUP, "doomSixHourWarningTicks", 33000);
		PluginTestSupport.loggedInForTicks(plugin, 32000);
		assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(LEVIATHAN));
		assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(DOOM));
		manager.setConfiguration(GROUP, "ticksSinceLoginOverride", 33000);
		assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(DOOM)); // Saved debug settings cannot affect normal sessions.
		set("developerMode", true);
		assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(DOOM));
		manager.setConfiguration(GROUP, "ticksSinceLoginOverride", 31999);
		assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(LEVIATHAN));
		assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(DOOM));
		manager.setConfiguration(GROUP, "ticksSinceLoginOverride", -1);
		assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(LEVIATHAN));

		// The minimum and maximum supported config values activate at their exact thresholds.
		manager.setConfiguration(GROUP, "leviathanSixHourWarningTicks", 0);
		manager.setConfiguration(GROUP, "doomSixHourWarningTicks", 36000);
		PluginTestSupport.loggedInForTicks(plugin, 0);
		assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(LEVIATHAN));
		assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(DOOM));
		PluginTestSupport.loggedInForTicks(plugin, 35999);
		assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(DOOM));
		PluginTestSupport.loggedInForTicks(plugin, 36000);
		assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(DOOM));
	}

	@Test public void eachLobbyWarningIsIndependentOfLogoutModeAndInfoCheckboxes() throws Exception
	{
		// A different threshold for each boss, so one boss's setting cannot stand in for another's.
		for (int i = 0; i < SafeguardDefinition.all().size(); i++)
		{
			manager.setConfiguration(GROUP, Setting.SIX_HOUR_WARNING_TICKS.key(SafeguardDefinition.all().get(i)), 32000 + 1000 * i);
		}
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			lobby(boss);
			assertEquals(DISABLED, settings().logoutMode(boss));
			manager.setConfiguration(GROUP, Setting.DISPLAY_BUG_INFO.key(boss), false);
			manager.setConfiguration(GROUP, Setting.DISPLAY_FIX_INFO.key(boss), false);
			manager.setConfiguration(GROUP, Setting.DISPLAY_LOGOUT_SETTING.key(boss), false);
			int threshold = 32000 + 1000 * SafeguardDefinition.all().indexOf(boss);
			PluginTestSupport.loggedInForTicks(plugin, threshold - 1);
			assertNull(render());
			PluginTestSupport.loggedInForTicks(plugin, threshold);
			assertNotNull(render());
			assertTrue(text().contains("approaching the 6-hour"));
			assertFalse(text().contains("Current Logout Setting"));
			assertTrue(overlay.getMenuEntries().isEmpty());
			manager.setConfiguration(GROUP, Setting.SIX_HOUR_MODE.key(boss), DISABLED);
			manager.setConfiguration(GROUP, Setting.LOGOUT_MODE.key(boss), ALWAYS);
			assertNull(render());
		}
	}

	@Test public void sixHourModesDefaultToHardcoreAndAreIndependentForEachBoss() throws Exception
	{
		assertEquals(HC_ONLY, config.leviathanSixHourMode());
		assertEquals(HC_ONLY, config.doomSixHourMode());
		for (boolean hardcore : new boolean[]{false, true})
		{
			set("accountType", hardcore ? com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE : com.escapecrystalnotify.account.HardcoreType.NON_HARDCORE);
			for (EscapeCrystalNotifyConfig.SafeguardAccountType leviathanMode : values())
			{
				manager.setConfiguration(GROUP, "leviathanSixHourMode", leviathanMode);
				for (EscapeCrystalNotifyConfig.SafeguardAccountType doomMode : values())
				{
					manager.setConfiguration(GROUP, "doomSixHourMode", doomMode);
					assertEquals(leviathanMode == ALWAYS || leviathanMode == HC_ONLY && hardcore,
						PluginTestSupport.safeguard(plugin).isSixHourWarningEnabled(LEVIATHAN));
					assertEquals(doomMode == ALWAYS || doomMode == HC_ONLY && hardcore,
						PluginTestSupport.safeguard(plugin).isSixHourWarningEnabled(DOOM));
					assertFalse(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(LEVIATHAN));
					assertFalse(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(DOOM));
				}
			}
		}
		manager.setConfiguration(GROUP, "leviathanSixHourMode", DISABLED);
		manager.setConfiguration(GROUP, "doomSixHourMode", DISABLED);
		manager.setConfiguration(GROUP, "leviathanLogoutSafeguardMode", ALWAYS);
		manager.setConfiguration(GROUP, "doomLogoutSafeguardMode", ALWAYS);
		assertTrue(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(LEVIATHAN));
		assertTrue(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(DOOM));
		assertFalse(PluginTestSupport.safeguard(plugin).isSixHourWarningEnabled(LEVIATHAN));
		assertFalse(PluginTestSupport.safeguard(plugin).isSixHourWarningEnabled(DOOM));
	}

	@Test public void disabledModesShowOnlyFixAndConfirmationHidesOnlyThatBoss() throws Exception
	{
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			lobby(boss);
			assertNotNull(render());
			String text = text();
			assertTrue(text.contains("BUG FIXED"));
			assertTrue(text.contains("logout bug has been fixed"));
			assertFalse(text.contains("UNAVOIDABLE DEATH"));
			assertFalse(text.contains("Current Logout Setting"));
			assertFalse(text.contains("NOT PROTECTED"));
			assertEquals(1, overlay.getMenuEntries().size());
			OverlayMenuEntry entry = overlay.getMenuEntries().get(0);
			assertEquals("Confirm fix", entry.getOption());
			plugin.onOverlayMenuClicked(new OverlayMenuClicked(entry, overlay));
			assertEquals("false", manager.getConfiguration(GROUP, Setting.DISPLAY_FIX_INFO.key(boss)));
			assertNull(render());
			assertTrue(overlay.getMenuEntries().isEmpty());
			for (SafeguardDefinition other : SafeguardDefinition.all())
			{
				if (other != boss) assertTrue("Only " + boss + "'s notice is hidden", settings().displayFixInfo(other));
			}
			manager.setConfiguration(GROUP, Setting.DISPLAY_FIX_INFO.key(boss), true);
			assertNotNull(render());
			assertEquals(1, overlay.getMenuEntries().size());
		}
	}

	@Test public void enabledModesAppendFixAndKeepBugAfterConfirmation() throws Exception
	{
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			lobby(boss);
			for (EscapeCrystalNotifyConfig.SafeguardAccountType mode : Arrays.asList(ALWAYS, HC_ONLY))
			{
				manager.setConfiguration(GROUP, Setting.LOGOUT_MODE.key(boss), mode);
				manager.setConfiguration(GROUP, Setting.DISPLAY_FIX_INFO.key(boss), true);
				assertNotNull(render());
				String text = text();
				assertTrue(text.contains("UNAVOIDABLE DEATH"));
				assertTrue(text.indexOf("logout bug has been fixed") > text.indexOf("UNAVOIDABLE DEATH"));
				assertFalse(text.contains("BUG FIXED")); // Only the existing bug header.
				assertEquals(1, overlay.getMenuEntries().size());
				plugin.onOverlayMenuClicked(new OverlayMenuClicked(overlay.getMenuEntries().get(0), overlay));
				assertNotNull(render());
				assertTrue(text().contains("UNAVOIDABLE DEATH"));
				assertFalse(text().contains("logout bug has been fixed"));
				assertTrue(overlay.getMenuEntries().isEmpty());
				assertEquals(mode, settings().logoutMode(boss));
			}
		}
	}

	@Test public void aNonHardcoreAccountSeesNoPanelUnlessItsSafeguardIsAlwaysOn() throws Exception
	{
		set("accountType", HardcoreType.NON_HARDCORE);
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			lobby(boss);
			for (EscapeCrystalNotifyConfig.SafeguardAccountType mode : Arrays.asList(DISABLED, HC_ONLY))
			{
				manager.setConfiguration(GROUP, Setting.LOGOUT_MODE.key(boss), mode);
				assertNull(boss + " " + mode, render());
				assertTrue(overlay.getMenuEntries().isEmpty());
			}
			manager.setConfiguration(GROUP, Setting.LOGOUT_MODE.key(boss), ALWAYS);
			assertNotNull(render());
			String text = text();
			assertTrue(text.contains("UNAVOIDABLE DEATH"));
			assertTrue(text.contains("Reminder: this bug has been fixed"));
			assertFalse(text.contains("logout bug has been fixed"));
			assertTrue(overlay.getMenuEntries().isEmpty());
			assertTrue(settings().displayFixInfo(boss));
		}
	}

	@Test public void fixCanDisplayIndependentlyOfBugAndLogoutCheckboxes() throws Exception
	{
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			lobby(boss);
			manager.setConfiguration(GROUP, Setting.DISPLAY_BUG_INFO.key(boss), false);
			manager.setConfiguration(GROUP, Setting.DISPLAY_LOGOUT_SETTING.key(boss), false);
			for (EscapeCrystalNotifyConfig.SafeguardAccountType mode : values())
			{
				manager.setConfiguration(GROUP, Setting.LOGOUT_MODE.key(boss), mode);
				manager.setConfiguration(GROUP, Setting.DISPLAY_FIX_INFO.key(boss), true);
				assertNotNull(render());
				assertTrue(text().contains("logout bug has been fixed"));
				assertFalse(text().contains("UNAVOIDABLE DEATH"));
				manager.setConfiguration(GROUP, Setting.DISPLAY_FIX_INFO.key(boss), false);
				assertNull(render());
			}
		}
	}

	@Test public void confirmationsCannotAffectOtherPanelsOrBossesOutsideLobby() throws Exception
	{
		lobby(LEVIATHAN);
		render();
		OverlayMenuEntry entry = overlay.getMenuEntries().get(0);
		plugin.onOverlayMenuClicked(new OverlayMenuClicked(entry, PluginTestSupport.safeguardPanel(plugin)));
		assertTrue(config.displayLeviathanFixInfo());
		plugin.onOverlayMenuClicked(new OverlayMenuClicked(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY,
			"Unrelated action", entry.getTarget()), overlay));
		assertTrue(config.displayLeviathanFixInfo());
		lobby(DOOM);
		plugin.onOverlayMenuClicked(new OverlayMenuClicked(entry, overlay));
		assertTrue(config.displayLeviathanFixInfo());
		assertTrue(config.displayDoomFixInfo());
		set("chunkId", lobbyChunk(null));
		assertNull(render());
		assertTrue(overlay.getMenuEntries().isEmpty());
	}

	@Test public void ordinaryRightClickConfirmsWithoutShiftAndDoesNotDuplicateNativeMenu() throws Exception
	{
		lobby(LEVIATHAN);
		render();
		overlay.setBounds(new Rectangle(100, 100, 235, 200));
		net.runelite.api.Point[] mouse = {new net.runelite.api.Point(120, 120)};
		List<MenuEntry> menu = new ArrayList<>();
		menu.add(MenuEntries.blank().setOption("Cancel").setTarget(""));
		set("client", PluginTestSupport.fakeClient((p, m, a) ->
		{
			if (m.getName().equals("getMouseCanvasPosition")) return mouse[0];
			if (m.getName().equals("createMenuEntry"))
			{
				MenuEntry entry = MenuEntries.blank();
				menu.add((Integer) a[0], entry);
				return entry;
			}
			throw new AssertionError("Unexpected client call: " + m.getName());
		}));
		MenuOpened event = new MenuOpened();
		event.setMenuEntries(menu.toArray(new MenuEntry[0]));
		plugin.onMenuOpened(event);
		assertEquals(2, menu.size());
		MenuEntry confirm = menu.get(1);
		assertEquals("Confirm fix", confirm.getOption());
		assertEquals(MenuAction.RUNELITE_OVERLAY, confirm.getType());
		event.setMenuEntries(menu.toArray(new MenuEntry[0]));
		plugin.onMenuOpened(event);
		assertEquals(2, menu.size());
		confirm.onClick().accept(confirm);
		assertFalse(config.displayLeviathanFixInfo());
		assertTrue(config.displayDoomFixInfo());

		manager.setConfiguration(GROUP, "displayLeviathanFixInfo", true);
		mouse[0] = new net.runelite.api.Point(0, 0);
		menu.remove(1);
		event.setMenuEntries(menu.toArray(new MenuEntry[0]));
		plugin.onMenuOpened(event);
		assertEquals(1, menu.size());
	}

	@Test public void renderNoticePreviews() throws Exception
	{
		File directory = new File("build/reports/safeguard-previews");
		assertTrue(directory.isDirectory() || directory.mkdirs());
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			lobby(boss);
			for (EscapeCrystalNotifyConfig.SafeguardAccountType mode : Arrays.asList(DISABLED, ALWAYS))
			{
				manager.setConfiguration(GROUP, Setting.LOGOUT_MODE.key(boss), mode);
				render(); // PanelComponent uses the previous frame's dimensions for its background.
				BufferedImage image = new BufferedImage(260, 650, BufferedImage.TYPE_INT_ARGB);
				Graphics2D graphics = image.createGraphics();
				Dimension size;
				try { size = overlay.render(graphics); } finally { graphics.dispose(); }
				assertNotNull(size);
				assertTrue(size.height < image.getHeight());
				ImageIO.write(image.getSubimage(0, 0, size.width, size.height), "png",
					new File(directory, boss.getShortName() + "-" + mode.name() + ".png"));
			}
		}
	}

	@Test public void settingsReadAsTheSettingsScreenShowsThem()
	{
		for (SafeguardDefinition boss : SafeguardDefinition.all())
		{
			assertEquals("Never saved", SafeguardDefaults.MESSAGE, settings().logoutBugMessage(boss));
			manager.setConfiguration(GROUP, Setting.MESSAGE.key(boss), "");
			assertEquals("An emptied text box stays empty", "", settings().logoutBugMessage(boss));
			manager.setConfiguration(GROUP, Setting.SIX_HOUR_MODE.key(boss), "NOT_A_MODE");
			assertEquals("Unreadable reads as the default", SafeguardDefaults.SIX_HOUR_MODE, settings().sixHourMode(boss));
			manager.setConfiguration(GROUP, Setting.SIX_HOUR_WARNING_TICKS.key(boss), "12x");
			assertEquals(SafeguardDefaults.WARNING_TICKS, settings().sixHourWarningTicks(boss));
		}
	}

	private void lobby(SafeguardDefinition boss) throws Exception
	{
		set("chunkId", lobbyChunk(boss));
	}

	private SafeguardSettings settings()
	{
		return PluginTestSupport.safeguard(plugin).getSettings();
	}

	/** Puts the player in a safeguarded boss's lobby, or in neither lobby when null. */
	private static int lobbyChunk(SafeguardDefinition boss)
	{
		return boss == null ? 0 : boss.getLobbyChunkIds().iterator().next();
	}

	private Dimension render()
	{
		Graphics2D graphics = new BufferedImage(300, 800, BufferedImage.TYPE_INT_ARGB).createGraphics();
		try { return overlay.render(graphics); } finally { graphics.dispose(); }
	}

	private String text() throws Exception
	{
		PanelComponent panel = (PanelComponent) field(OverlayPanel.class, "panelComponent").get(overlay);
		StringBuilder text = new StringBuilder();
		for (Object line : panel.getChildren())
		{
			text.append(field(LineComponent.class, "left").get(line)).append(' ')
				.append(field(LineComponent.class, "right").get(line)).append('\n');
		}
		return text.toString();
	}

	private void set(String name, Object value) throws Exception
	{
		PluginTestSupport.set(plugin, name, value);
	}
}
