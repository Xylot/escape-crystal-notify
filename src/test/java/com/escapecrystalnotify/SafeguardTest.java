package com.escapecrystalnotify;

import com.escapecrystalnotify.safeguard.SafeguardBoss;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.safeguard.overlays.SafeguardPanel;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.awt.Rectangle;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import javax.imageio.ImageIO;
import net.runelite.api.MenuAction;
import net.runelite.api.Client;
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
import org.junit.rules.TemporaryFolder;

import static com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType.*;
import static com.escapecrystalnotify.EscapeCrystalNotifyConfig.GROUP;
import static org.junit.Assert.*;

public class SafeguardTest {
    @Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();
    private ConfigManager manager;
    private EscapeCrystalNotifyConfig config;
    private EscapeCrystalNotifyPlugin plugin;
    private SafeguardPanel overlay;

    @Before public void setup() throws Exception {
        // Exercise RuneLite's actual config proxy and writes, with an isolated in-memory profile.
        ScheduledExecutorService executor = (ScheduledExecutorService) Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class[]{ScheduledExecutorService.class}, (p, m, a) -> null);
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
        set("hardcoreAccountType", true);
        // A login that has only just started, so no six-hour warning applies until a test says otherwise.
        PluginTestSupport.loggedInForTicks(plugin, 0);
        overlay = PluginTestSupport.safeguardPanel(plugin, config);
        set("safeguardPanel", overlay);
    }

    @Test public void oldSavedModesDoNotOverrideNewDisabledDefaults() throws Exception {
        manager.setConfiguration(GROUP, "leviathanSafeguardMode", ALWAYS);
        manager.setConfiguration(GROUP, "doomSafeguardMode", HC_ONLY);
        assertEquals(DISABLED, config.leviathanLogoutSafeguardMode());
        assertEquals(DISABLED, config.doomLogoutSafeguardMode());
        assertTrue(config.displayLeviathanFixInfo());
        assertTrue(config.displayDoomFixInfo());
        assertFalse(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(SafeguardBoss.LEVIATHAN));
        assertFalse(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(SafeguardBoss.DOOM));
        manager.setConfiguration(GROUP, "leviathanLogoutSafeguardMode", ALWAYS);
        manager.setConfiguration(GROUP, "doomLogoutSafeguardMode", HC_ONLY);
        assertTrue(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(SafeguardBoss.LEVIATHAN));
        assertTrue(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(SafeguardBoss.DOOM));
        set("accountType", HardcoreType.NON_HARDCORE);
        set("hardcoreAccountType", false);
        assertTrue(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(SafeguardBoss.LEVIATHAN));
        assertFalse(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(SafeguardBoss.DOOM));
    }

    @Test public void logoutIsBlockedInTheFightButNotItsLobbyOrBetweenDoomFloors() throws Exception {
        manager.setConfiguration(GROUP, "leviathanLogoutSafeguardMode", ALWAYS);
        manager.setConfiguration(GROUP, "doomLogoutSafeguardMode", ALWAYS);
        set("currentRegionId", 8291);
        set("currentChunkId", lobbyChunk(null));
        assertTrue("In the Leviathan fight", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
        set("currentRegionId", 8292);
        set("currentChunkId", lobbyChunk(SafeguardBoss.LEVIATHAN));
        assertFalse("In the Leviathan lobby", PluginTestSupport.safeguard(plugin).isLogoutBlocked());

        set("currentRegionId", 5269);
        set("currentChunkId", lobbyChunk(null));
        assertTrue("On a Doom floor", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
        set("currentChunkId", lobbyChunk(SafeguardBoss.DOOM));
        assertFalse("In the Doom lobby, which is inside a Doom region", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
        set("currentChunkId", lobbyChunk(null));
        set("doomFloorCleared", true);
        assertFalse("Between Doom floors", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
        set("doomFloorCleared", false);
        manager.setConfiguration(GROUP, "doomLogoutSafeguardMode", DISABLED);
        assertFalse("With the safeguard off", PluginTestSupport.safeguard(plugin).isLogoutBlocked());
    }

    @Test public void sixHourThresholdsAreIndependentAndHonorLoginOverrideAndBounds() throws Exception {
        assertEquals(31500, config.leviathanSixHourWarningTicks());
        assertEquals(31500, config.doomSixHourWarningTicks());
        PluginTestSupport.loggedInForTicks(plugin, 31499);
        assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
        assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.DOOM));
        PluginTestSupport.loggedInForTicks(plugin, 31500);
        assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
        assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.DOOM));

        manager.setConfiguration(GROUP, "leviathanSixHourWarningTicks", 32000);
        manager.setConfiguration(GROUP, "doomSixHourWarningTicks", 33000);
        PluginTestSupport.loggedInForTicks(plugin, 32000);
        assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
        assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.DOOM));
        manager.setConfiguration(GROUP, "ticksSinceLoginOverride", 33000);
        assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.DOOM)); // Saved debug settings cannot affect normal sessions.
        set("developerMode", true);
        assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.DOOM));
        manager.setConfiguration(GROUP, "ticksSinceLoginOverride", 31999);
        assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
        assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.DOOM));
        manager.setConfiguration(GROUP, "ticksSinceLoginOverride", -1);
        assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));

        // The minimum and maximum supported config values activate at their exact thresholds.
        manager.setConfiguration(GROUP, "leviathanSixHourWarningTicks", 0);
        manager.setConfiguration(GROUP, "doomSixHourWarningTicks", 36000);
        PluginTestSupport.loggedInForTicks(plugin, 0);
        assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.LEVIATHAN));
        assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.DOOM));
        PluginTestSupport.loggedInForTicks(plugin, 35999);
        assertFalse(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.DOOM));
        PluginTestSupport.loggedInForTicks(plugin, 36000);
        assertTrue(PluginTestSupport.safeguard(plugin).isCloseToSixHourLogout(SafeguardBoss.DOOM));
    }

    @Test public void eachLobbyWarningIsIndependentOfLogoutModeAndInfoCheckboxes() throws Exception {
        manager.setConfiguration(GROUP, "leviathanSixHourWarningTicks", 32000);
        manager.setConfiguration(GROUP, "doomSixHourWarningTicks", 33000);
        for (String boss : Arrays.asList("Leviathan", "Doom")) {
            lobby(boss);
            assertEquals(DISABLED, boss.equals("Leviathan") ? config.leviathanLogoutSafeguardMode() : config.doomLogoutSafeguardMode());
            manager.setConfiguration(GROUP, "display" + boss + "BugInfo", false);
            manager.setConfiguration(GROUP, "display" + boss + "FixInfo", false);
            manager.setConfiguration(GROUP, "display" + boss + "LogoutSetting", false);
            int threshold = boss.equals("Leviathan") ? 32000 : 33000;
            PluginTestSupport.loggedInForTicks(plugin, threshold - 1);
            assertNull(render());
            PluginTestSupport.loggedInForTicks(plugin, threshold);
            assertNotNull(render());
            assertTrue(text().contains("approaching the 6-hour"));
            assertFalse(text().contains("Current Logout Setting"));
            assertTrue(overlay.getMenuEntries().isEmpty());
            manager.setConfiguration(GROUP, boss.toLowerCase() + "SixHourMode", DISABLED);
            manager.setConfiguration(GROUP, boss.toLowerCase() + "LogoutSafeguardMode", ALWAYS);
            assertNull(render());
        }
    }

    @Test public void sixHourModesDefaultToHardcoreAndAreIndependentForEachBoss() throws Exception {
        assertEquals(HC_ONLY, config.leviathanSixHourMode());
        assertEquals(HC_ONLY, config.doomSixHourMode());
        for (boolean hardcore : new boolean[]{false, true}) {
            set("hardcoreAccountType", hardcore);
            for (EscapeCrystalNotifyConfig.SafeguardAccountType leviathanMode : values()) {
                manager.setConfiguration(GROUP, "leviathanSixHourMode", leviathanMode);
                for (EscapeCrystalNotifyConfig.SafeguardAccountType doomMode : values()) {
                    manager.setConfiguration(GROUP, "doomSixHourMode", doomMode);
                    assertEquals(leviathanMode == ALWAYS || leviathanMode == HC_ONLY && hardcore,
                        PluginTestSupport.safeguard(plugin).isSixHourWarningEnabled(SafeguardBoss.LEVIATHAN));
                    assertEquals(doomMode == ALWAYS || doomMode == HC_ONLY && hardcore,
                        PluginTestSupport.safeguard(plugin).isSixHourWarningEnabled(SafeguardBoss.DOOM));
                    assertFalse(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(SafeguardBoss.LEVIATHAN));
                    assertFalse(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(SafeguardBoss.DOOM));
                }
            }
        }
        manager.setConfiguration(GROUP, "leviathanSixHourMode", DISABLED);
        manager.setConfiguration(GROUP, "doomSixHourMode", DISABLED);
        manager.setConfiguration(GROUP, "leviathanLogoutSafeguardMode", ALWAYS);
        manager.setConfiguration(GROUP, "doomLogoutSafeguardMode", ALWAYS);
        assertTrue(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(SafeguardBoss.LEVIATHAN));
        assertTrue(PluginTestSupport.safeguard(plugin).isSafeguardEnabled(SafeguardBoss.DOOM));
        assertFalse(PluginTestSupport.safeguard(plugin).isSixHourWarningEnabled(SafeguardBoss.LEVIATHAN));
        assertFalse(PluginTestSupport.safeguard(plugin).isSixHourWarningEnabled(SafeguardBoss.DOOM));
    }

    @Test public void disabledModesShowOnlyFixAndConfirmationHidesOnlyThatBoss() throws Exception {
        for (String boss : Arrays.asList("Leviathan", "Doom")) {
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
            assertEquals("false", manager.getConfiguration(GROUP, "display" + boss + "FixInfo"));
            assertNull(render());
            assertTrue(overlay.getMenuEntries().isEmpty());
            if (boss.equals("Leviathan")) assertTrue(config.displayDoomFixInfo());
            manager.setConfiguration(GROUP, "display" + boss + "FixInfo", true);
            assertNotNull(render());
            assertEquals(1, overlay.getMenuEntries().size());
        }
    }

    @Test public void enabledModesAppendFixAndKeepBugAfterConfirmation() throws Exception {
        for (String boss : Arrays.asList("Leviathan", "Doom")) {
            lobby(boss);
            // HC_ONLY is still a non-disabled mode on a non-hardcore account.
            for (EscapeCrystalNotifyConfig.SafeguardAccountType mode : Arrays.asList(ALWAYS, HC_ONLY)) {
                set("accountType", HardcoreType.NON_HARDCORE);
                set("hardcoreAccountType", false);
                manager.setConfiguration(GROUP, boss.toLowerCase() + "LogoutSafeguardMode", mode);
                manager.setConfiguration(GROUP, "display" + boss + "FixInfo", true);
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
                assertEquals(mode, boss.equals("Doom") ? config.doomLogoutSafeguardMode() : config.leviathanLogoutSafeguardMode());
            }
        }
    }

    @Test public void fixCanDisplayIndependentlyOfBugAndLogoutCheckboxes() throws Exception {
        for (String boss : Arrays.asList("Leviathan", "Doom")) {
            lobby(boss);
            manager.setConfiguration(GROUP, "display" + boss + "BugInfo", false);
            manager.setConfiguration(GROUP, "display" + boss + "LogoutSetting", false);
            for (EscapeCrystalNotifyConfig.SafeguardAccountType mode : values()) {
                manager.setConfiguration(GROUP, boss.toLowerCase() + "LogoutSafeguardMode", mode);
                manager.setConfiguration(GROUP, "display" + boss + "FixInfo", true);
                assertNotNull(render());
                assertTrue(text().contains("logout bug has been fixed"));
                assertFalse(text().contains("UNAVOIDABLE DEATH"));
                manager.setConfiguration(GROUP, "display" + boss + "FixInfo", false);
                assertNull(render());
            }
        }
    }

    @Test public void confirmationsCannotAffectOtherPanelsOrBossesOutsideLobby() throws Exception {
        lobby("Leviathan");
        render();
        OverlayMenuEntry entry = overlay.getMenuEntries().get(0);
        plugin.onOverlayMenuClicked(new OverlayMenuClicked(entry, PluginTestSupport.safeguardPanel(plugin, config)));
        assertTrue(config.displayLeviathanFixInfo());
        plugin.onOverlayMenuClicked(new OverlayMenuClicked(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY,
            "Unrelated action", entry.getTarget()), overlay));
        assertTrue(config.displayLeviathanFixInfo());
        lobby("Doom");
        plugin.onOverlayMenuClicked(new OverlayMenuClicked(entry, overlay));
        assertTrue(config.displayLeviathanFixInfo());
        assertTrue(config.displayDoomFixInfo());
        set("currentChunkId", lobbyChunk(null));
        assertNull(render());
        assertTrue(overlay.getMenuEntries().isEmpty());
    }

    @Test public void ordinaryRightClickConfirmsWithoutShiftAndDoesNotDuplicateNativeMenu() throws Exception {
        lobby("Leviathan");
        render();
        overlay.setBounds(new Rectangle(100, 100, 235, 200));
        net.runelite.api.Point[] mouse = {new net.runelite.api.Point(120, 120)};
        List<MenuEntry> menu = new ArrayList<>();
        menu.add(menuEntry().setOption("Cancel").setTarget(""));
        set("client", Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{Client.class}, (p, m, a) -> {
            if (m.getName().equals("getMouseCanvasPosition")) return mouse[0];
            if (m.getName().equals("createMenuEntry")) {
                MenuEntry entry = menuEntry();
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

    @Test public void renderNoticePreviews() throws Exception {
        File directory = new File("build/reports/safeguard-previews");
        assertTrue(directory.isDirectory() || directory.mkdirs());
        for (String boss : Arrays.asList("Leviathan", "Doom")) {
            lobby(boss);
            for (EscapeCrystalNotifyConfig.SafeguardAccountType mode : Arrays.asList(DISABLED, ALWAYS)) {
                manager.setConfiguration(GROUP, boss.toLowerCase() + "LogoutSafeguardMode", mode);
                render(); // PanelComponent uses the previous frame's dimensions for its background.
                BufferedImage image = new BufferedImage(260, 650, BufferedImage.TYPE_INT_ARGB);
                Graphics2D graphics = image.createGraphics();
                Dimension size;
                try { size = overlay.render(graphics); } finally { graphics.dispose(); }
                assertNotNull(size);
                assertTrue(size.height < image.getHeight());
                ImageIO.write(image.getSubimage(0, 0, size.width, size.height), "png",
                    new File(directory, boss + "-" + mode.name() + ".png"));
            }
        }
    }

    private void lobby(String boss) throws Exception {
        set("currentChunkId", lobbyChunk(boss.equals("Leviathan") ? SafeguardBoss.LEVIATHAN : SafeguardBoss.DOOM));
    }

    /** Puts the player in a safeguarded boss's lobby, or in neither lobby when null. */
    private static int lobbyChunk(SafeguardBoss boss) {
        return boss == null ? 0 : boss.getLobbyChunkIds().iterator().next();
    }

    private Dimension render() {
        Graphics2D graphics = new BufferedImage(300, 800, BufferedImage.TYPE_INT_ARGB).createGraphics();
        try { return overlay.render(graphics); } finally { graphics.dispose(); }
    }

    private String text() throws Exception {
        PanelComponent panel = (PanelComponent) field(OverlayPanel.class, "panelComponent").get(overlay);
        StringBuilder text = new StringBuilder();
        for (Object line : panel.getChildren()) {
            text.append(field(LineComponent.class, "left").get(line)).append(' ')
                .append(field(LineComponent.class, "right").get(line)).append('\n');
        }
        return text.toString();
    }

    private void set(String name, Object value) throws Exception {
        PluginTestSupport.set(plugin, name, value);
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private MenuEntry menuEntry() {
        Map<String, Object> values = new HashMap<>();
        return (MenuEntry) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{MenuEntry.class}, (p, m, a) -> {
            if (m.getName().equals("onClick")) {
                if (a == null) return values.get("onClick");
                values.put("onClick", a[0]);
                return p;
            }
            if (m.getName().startsWith("set")) {
                values.put(m.getName().substring(3), a[0]);
                return p;
            }
            return values.get(m.getName().substring(3));
        });
    }
}
