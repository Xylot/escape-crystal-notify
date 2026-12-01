package com.escapecrystalnotify;

import com.escapecrystalnotify.safeguard.SafeguardBoss;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.regions.Encounters;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.location.regions.EntranceDefinition;
import com.escapecrystalnotify.entrance.EntranceTarget;
import com.escapecrystalnotify.entrance.overlays.EntranceOverlay;
import com.escapecrystalnotify.entrance.thresholds.ui.WarningThresholdPanel;
import com.escapecrystalnotify.entrance.thresholds.WarningThresholds;
import com.escapecrystalnotify.entrance.thresholds.ui.WarningThresholdInput;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Proxy;
import java.util.*;
import javax.swing.*;
import net.runelite.api.*;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.MenuOpened;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.ui.components.IconTextField;
import org.junit.Test;
import static com.escapecrystalnotify.location.regions.RegionDefinition.*;
import static org.junit.Assert.*;

public class WarningThresholdsTest {
    private Map<String, String> profile = new HashMap<>();
    private final WarningThresholds thresholds = new WarningThresholds(
        key -> profile.get(key), (key, value) -> profile.put(key, value.toString()), () -> profile);

    @Test public void rightClickAddsOneActionForTheHoveredEntranceAndOpensItsPrompt() throws Exception {
        List<RegionDefinition> opened = new ArrayList<>();
        EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
        set(plugin, "thresholdInput", new WarningThresholdInput() {
            @Override public void openThresholdInput(RegionDefinition encounter) { opened.add(encounter); }
        });
        set(plugin, "config", new EscapeCrystalNotifyConfig() {});
        LocatedEntrance entrance = entrance(BOSS_ARAXXOR);
        PluginTestSupport.entrance(plugin).getPossibleEntrances().addAll(Arrays.asList(entrance, entrance));
        MenuEntry enter = menuEntry(entrance.getTarget().getId()).setType(MenuAction.GAME_OBJECT_FIRST_OPTION)
            .setParam0(10).setParam1(20).setWorldViewId(WorldView.TOPLEVEL);
        MenuEntry examine = menuEntry(entrance.getTarget().getId()).setType(MenuAction.EXAMINE_OBJECT)
            .setParam0(10).setParam1(20).setWorldViewId(WorldView.TOPLEVEL);
        MenuEntry[][] menu = {new MenuEntry[]{menuEntry(0).setType(MenuAction.CANCEL), examine, enter}};
        installClient(plugin, menu, EnumSet.noneOf(WorldType.class));
        MenuOpened event = new MenuOpened();
        event.setMenuEntries(menu[0]);
        plugin.onMenuOpened(event);
        assertEquals(3, menu[0].length); // Possible entrances alone must not expose the editor.
        PluginTestSupport.entrance(plugin).getValidEntrances().addAll(Arrays.asList(entrance, entrance));
        plugin.onMenuOpened(event);
        assertEquals(3, menu[0].length); // Nor a non-hardcore account while the plugin requires a hardcore one.
        set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
        plugin.onMenuOpened(event);
        assertEquals(4, menu[0].length);
        assertSame(enter, menu[0][3]);
        assertEquals("Set crystal maximum", menu[0][1].getOption());
        assertTrue(menu[0][1].getTarget().contains("Araxxor"));
        assertEquals(MenuAction.RUNELITE, menu[0][1].getType());
        menu[0][1].onClick().accept(menu[0][1]);
        assertEquals(Arrays.asList(BOSS_ARAXXOR), opened);
    }

    @Test public void rightClickMatchesNpcDefinitionIdInsteadOfMenuIndex() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin();
        LocatedEntrance entrance = entrance(BOSS_NIGHTMARE);
        int id = entrance.getTarget().getId();
        NPC npc = (NPC) Proxy.newProxyInstance(NPC.class.getClassLoader(), new Class[]{NPC.class},
            (p,m,a) -> m.getName().equals("getId") ? id : null);
        entrance = new LocatedEntrance(new EntranceTarget(npc), entrance.getDefinition(), entrance.getInitialWorldPoint(), id);
        PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance);
        MenuEntry npcEntry = (MenuEntry) Proxy.newProxyInstance(MenuEntry.class.getClassLoader(), new Class[]{MenuEntry.class},
            (p,m,a) -> m.getName().equals("getNpc") ? npc : 42);
        MenuEntry[][] menu = {new MenuEntry[]{npcEntry}};
        installClient(plugin, menu, EnumSet.noneOf(WorldType.class));
        MenuOpened event = new MenuOpened();
        event.setMenuEntries(menu[0]);
        plugin.onMenuOpened(event);
        assertEquals(2, menu[0].length);
        assertEquals("Set crystal maximum", menu[0][1].getOption());
        assertTrue(menu[0][1].getTarget().contains("Nightmare"));
    }

    @Test public void chatboxInputRejectsInvalidValuesAndDoesNotSaveToAnotherProfile() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin();
        assertTrue(PluginTestSupport.thresholdInput(plugin).saveThresholdInput(BOSS_ARAXXOR, "7", profile));
        assertEquals(7, thresholds.get(BOSS_ARAXXOR));
        for (String invalid : Arrays.asList("", "0", "1", "-1", "1.5", "word", "999999999999")) {
            assertFalse(PluginTestSupport.thresholdInput(plugin).saveThresholdInput(BOSS_ARAXXOR, invalid, profile));
            assertEquals(7, thresholds.get(BOSS_ARAXXOR));
        }
        assertTrue(PluginTestSupport.thresholdInput(plugin).saveThresholdInput(BOSS_ARAXXOR, "2", profile));
        assertEquals(2, thresholds.get(BOSS_ARAXXOR));
        thresholds.set(BOSS_ARAXXOR, 1, profile);
        assertEquals(2, thresholds.get(BOSS_ARAXXOR));
        Object oldProfile = profile;
        profile = new HashMap<>();
        assertTrue(PluginTestSupport.thresholdInput(plugin).saveThresholdInput(BOSS_ARAXXOR, "9", oldProfile));
        assertTrue(profile.isEmpty());
        assertEquals(Encounters.defaultSeconds(BOSS_ARAXXOR), thresholds.get(BOSS_ARAXXOR));
    }

    @Test public void profilesPersistIndependentlyAndRejectStaleEdits() {
        assertEquals(Encounters.defaultSeconds(BOSS_ARAXXOR), thresholds.get(BOSS_ARAXXOR));
        for (String invalid : Arrays.asList("", "-1", "0", "1", "2.5", "bad", "999999999999")) {
            profile.put("maximumSeconds_BOSS_ARAXXOR", invalid);
            assertEquals(Encounters.defaultSeconds(BOSS_ARAXXOR), thresholds.get(BOSS_ARAXXOR));
        }
        Map<String, String> first = profile;
        thresholds.set(BOSS_ARAXXOR, 8, first);
        assertEquals(8, thresholds.get(BOSS_ARAXXOR));
        assertEquals(Encounters.defaultSeconds(BOSS_AMOXLIATL), thresholds.get(BOSS_AMOXLIATL));
        profile = new HashMap<>();
        thresholds.set(BOSS_ARAXXOR, 9, first);
        assertTrue(profile.isEmpty());
        assertEquals(Encounters.defaultSeconds(BOSS_ARAXXOR), thresholds.get(BOSS_ARAXXOR));
        thresholds.set(BOSS_ARAXXOR, 3, profile);
        assertEquals(3, thresholds.get(BOSS_ARAXXOR));
        profile = first;
        assertEquals(8, thresholds.get(BOSS_ARAXXOR));
    }

    @Test public void catalogGroupsEntrancesAndCoversEveryBossAndRaid() {
        for (RegionDefinition region : RegionDefinition.values()) {
            if (!Encounters.supported(region)) continue;
            assertTrue(Encounters.all().contains(region));
            assertNotEquals(net.runelite.api.gameval.ItemID.TOB_TELEPORT, Encounters.icon(region));
            if (region.getRegionEntrance() != null) {
                assertSame(region, Encounters.forEntrance(region.getRegionEntrance()));
            }
        }
        assertFalse(Encounters.hasEntrance(BOSS_BARROWS));
        assertFalse(Encounters.hasEntrance(BOSS_MYSTERIOUS_FIGURE));
        assertNull(Encounters.forEntrance(EntranceDefinition.debug(123)));
    }

    @Test public void panelCommitsIntegersAndRefreshesWithoutWriting() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<Integer> icons = new ArrayList<>();
            WarningThresholdPanel panel = new WarningThresholdPanel(thresholds, (id, label) -> icons.add(id));
            assertEquals(Encounters.all().size(), icons.size());
            JSpinner spinner = findSpinner(panel);
            int defaultSeconds = (Integer) spinner.getValue();
            JFormattedTextField input = ((JSpinner.NumberEditor) spinner.getEditor()).getTextField();
            input.setText("9");
            input.postActionEvent();
            assertEquals(9, spinner.getValue());
            assertEquals(1, profile.size());
            for (String invalid : Arrays.asList("", "0", "1", "-1", "2.5", "oops", "999999999999")) {
                input.setText(invalid);
                input.postActionEvent();
                assertEquals("9", input.getText());
            }
            input.setText("2");
            input.postActionEvent();
            assertEquals(2, spinner.getValue());
            assertNull(spinner.getPreviousValue());
            input.setText("7");
            for (java.awt.event.FocusListener listener : input.getFocusListeners()) {
                listener.focusLost(new java.awt.event.FocusEvent(input, java.awt.event.FocusEvent.FOCUS_LOST));
            }
            assertEquals(7, spinner.getValue());
            Map<String, String> first = profile;
            profile = new HashMap<>();
            input.setText("12");
            input.postActionEvent();
            assertTrue(profile.isEmpty());
            assertEquals(defaultSeconds, spinner.getValue());
            profile = first;
            panel.refresh();
            assertEquals(7, spinner.getValue());
            assertEquals(1, profile.size());
        });
    }

    @Test public void comparesRoundedSettingNotCountdownAndPreservesInactiveWarnings() throws Exception {
        thresholds.set(BOSS_ARAXXOR, 4, profile); // Explicit boundary for this behavior test.
        EscapeCrystalNotifyPlugin plugin = plugin();
        LocatedEntrance entrance = entrance(BOSS_ARAXXOR);
        PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance);
        for (int ticks : new int[]{5, 6, 7}) {
            CrystalTestSupport.set(plugin, "escapeCrystalInactivityTicks", ticks);
            assertEquals(0, PluginTestSupport.thresholdCheck(plugin).getExceededMaximumSeconds(entrance));
        }
        CrystalTestSupport.set(plugin, "escapeCrystalInactivityTicks", 8); // 4.8 seconds displays as 5.
        CrystalTestSupport.set(plugin, "expectedTicksUntilTeleport", 0);
        assertEquals(4, PluginTestSupport.thresholdCheck(plugin).getExceededMaximumSeconds(entrance));
        assertNotNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
        thresholds.set(BOSS_ARAXXOR, 5, profile);
        assertEquals(0, PluginTestSupport.thresholdCheck(plugin).getExceededMaximumSeconds(entrance));
        CrystalTestSupport.set(plugin, "escapeCrystalActive", false);
        assertEquals(0, PluginTestSupport.thresholdCheck(plugin).getExceededMaximumSeconds(entrance));
        assertNotNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
        CrystalTestSupport.set(plugin, "escapeCrystalActive", true);
        CrystalTestSupport.set(plugin, "escapeCrystalWithPlayer", false);
        assertEquals(0, PluginTestSupport.thresholdCheck(plugin).getExceededMaximumSeconds(entrance));
        assertNotNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
        CrystalTestSupport.set(plugin, "escapeCrystalWithPlayer", true);
        assertEquals(0, PluginTestSupport.thresholdCheck(plugin).getExceededMaximumSeconds(entrance(BOSS_MYSTERIOUS_FIGURE)));
        LocatedEntrance araxxor = entrance(BOSS_ARAXXOR);
        LocatedEntrance debug = new LocatedEntrance(araxxor.getTarget(), EntranceDefinition.debug(araxxor.getTarget().getId()),
            araxxor.getInitialWorldPoint(), araxxor.getInitialTargetId());
        assertEquals(0, PluginTestSupport.thresholdCheck(plugin).getExceededMaximumSeconds(debug));
    }

    @Test public void targetedRefreshPreservesOtherDraftsAndResetRespectsProfiles() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            WarningThresholdPanel panel = new WarningThresholdPanel(thresholds, (id, label) -> {});
            List<JSpinner> spinners = components(panel, JSpinner.class);
            JSpinner first = spinners.get(0);
            int firstDefault = (Integer) first.getValue();
            int secondDefault = (Integer) spinners.get(1).getValue();
            JFormattedTextField draft = ((JSpinner.NumberEditor) spinners.get(1).getEditor()).getTextField();
            draft.setText("12");
            thresholds.set(BOSS_ABYSSAL_SIRE, 9, profile);
            panel.refresh(WarningThresholds.key(BOSS_ABYSSAL_SIRE));
            assertEquals(9, first.getValue());
            assertEquals("12", draft.getText());
            assertEquals(secondDefault, spinners.get(1).getValue());

            JButton reset = components(panel, JButton.class).stream()
                .filter(button -> "Reset".equals(button.getText())).findFirst().get();
            reset.doClick();
            assertEquals(firstDefault, first.getValue());
            assertEquals(Encounters.defaultSeconds(BOSS_ABYSSAL_SIRE), thresholds.get(BOSS_ABYSSAL_SIRE));
            assertEquals("12", draft.getText());

            profile = new HashMap<>();
            thresholds.set(BOSS_ABYSSAL_SIRE, 7, profile);
            reset.doClick(); // A stale panel must not reset the newly selected profile.
            assertEquals(7, first.getValue());
            assertEquals(7, thresholds.get(BOSS_ABYSSAL_SIRE));
            assertEquals(Integer.toString(secondDefault), draft.getText());
        });
    }

    @Test public void searchFiltersRowsAndSectionsWithoutChangingSettings() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            WarningThresholdPanel panel = new WarningThresholdPanel(thresholds, (id, label) -> {});
            IconTextField search = components(panel, IconTextField.class).get(0);
            List<JSpinner> spinners = components(panel, JSpinner.class);
            List<JLabel> labels = components(panel, JLabel.class);
            JLabel bosses = labels.stream().filter(label -> "Bosses".equals(label.getText())).findFirst().get();
            JLabel raids = labels.stream().filter(label -> "Raids".equals(label.getText())).findFirst().get();
            JLabel empty = labels.stream().filter(label -> "No matching encounters".equals(label.getText())).findFirst().get();
            search.setText("  aRaXxOr  ");
            assertEquals(1, spinners.stream().filter(spinner -> spinner.getParent().getParent().getParent().isVisible()).count());
            assertTrue(bosses.isVisible());
            assertFalse(raids.isVisible());
            search.setText("tombs");
            assertFalse(bosses.isVisible());
            assertTrue(raids.isVisible());
            search.setText("no such encounter");
            assertTrue(empty.isVisible());
            assertFalse(bosses.isVisible());
            assertFalse(raids.isVisible());
            JButton clear = components(search, JButton.class).stream()
                .filter(button -> "×".equals(button.getText())).findFirst().get();
            clear.doClick();
            assertEquals("", search.getText());
            assertFalse(empty.isVisible());
            assertEquals(spinners.size(), spinners.stream().filter(spinner -> spinner.getParent().getParent().getParent().isVisible()).count());
            assertTrue(profile.isEmpty());
        });
    }

    @Test public void nearbySectionReusesEditorsAndPreservesSearchAndDrafts() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<Integer> loadedIcons = new ArrayList<>();
            WarningThresholdPanel panel = new WarningThresholdPanel(thresholds, (id, label) -> loadedIcons.add(id));
            List<JSpinner> originalSpinners = components(panel, JSpinner.class);
            JSpinner boss = originalSpinners.get(0); // Abyssal Sire is the first alphabetically.
            Container bossRow = boss.getParent().getParent().getParent();
            Container bossSection = bossRow.getParent();
            JLabel raidName = components(panel, JLabel.class).stream()
                .filter(label -> label.getText() != null && label.getText().contains(">Tombs of Amascut<"))
                .findFirst().get();
            Container raidRow = raidName.getParent().getParent();
            Container raidSection = raidRow.getParent();
            JFormattedTextField draft = ((JSpinner.NumberEditor) boss.getEditor()).getTextField();
            draft.setText("12");
            panel.setNearbyBosses(Set.of(BOSS_ABYSSAL_SIRE, RAIDS_TOMBS_OF_AMASCUT));
            assertNotSame(bossSection, bossRow.getParent());
            assertSame(bossRow.getParent(), raidRow.getParent());
            assertEquals(2, bossRow.getParent().getComponentCount());
            assertSame(boss, findSpinner(panel));
            assertEquals(originalSpinners.size(), components(panel, JSpinner.class).size());
            assertEquals(Encounters.all().size(), loadedIcons.size());
            assertEquals("12", draft.getText());
            assertTrue(profile.isEmpty());

            IconTextField search = components(panel, IconTextField.class).get(0);
            search.setText("tombs");
            assertFalse(bossRow.isVisible());
            assertTrue(raidRow.isVisible());
            panel.setNearbyBosses(Set.of(BOSS_ABYSSAL_SIRE));
            assertSame(raidSection, raidRow.getParent());
            assertTrue(raidRow.isVisible());
            assertFalse(bossRow.isVisible());
            panel.setNearbyBosses(Collections.emptySet());
            search.setText("");
            assertSame(bossSection, bossRow.getParent());
            assertEquals(originalSpinners, components(panel, JSpinner.class));
            assertEquals("12", draft.getText());
            assertTrue(components(panel, JLabel.class).stream()
                .anyMatch(label -> "No supported entrances nearby".equals(label.getText()) && label.isVisible()));
            assertTrue(profile.isEmpty());
        });
    }

    @Test public void unsupportedEncountersHaveNoEditorAndRefreshPreservesTheirSavedSettings() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            thresholds.set(BOSS_BARROWS, 9, profile);
            WarningThresholdPanel panel = new WarningThresholdPanel(thresholds, (id, label) -> {});
            List<JLabel> unavailable = new ArrayList<>();
            for (JLabel label : components(panel, JLabel.class)) {
                if (label.getText() != null && label.getText().contains("Entrance warning unavailable")) {
                    unavailable.add(label);
                    Container row = label.getParent().getParent();
                    assertTrue(components(row, JSpinner.class).isEmpty());
                    assertTrue(components(row, JButton.class).isEmpty());
                }
            }
            long editable = Encounters.all().stream()
                .filter(Encounters::hasEntrance).count();
            assertEquals(editable, components(panel, JSpinner.class).size());
            assertEquals(Encounters.all().size() - editable, unavailable.size());
            panel.refresh(WarningThresholds.key(BOSS_BARROWS));
            panel.refresh();
            assertEquals(9, thresholds.get(BOSS_BARROWS));
            assertEquals(1, profile.size());
        });
    }

    @Test public void resetSavesOnceAndItsRefreshPreservesANewDraft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> reads = new ArrayList<>();
            List<Integer> writes = new ArrayList<>();
            WarningThresholds settings = new WarningThresholds(key -> {
                reads.add(key);
                return profile.get(key);
            }, (key, value) -> {
                writes.add(value);
                profile.put(key, value.toString());
            }, () -> profile);
            WarningThresholdPanel panel = new WarningThresholdPanel(settings, (id, label) -> {});
            JSpinner spinner = findSpinner(panel);
            int defaultSeconds = (Integer) spinner.getValue();
            JFormattedTextField input = ((JSpinner.NumberEditor) spinner.getEditor()).getTextField();
            spinner.setValue(9);
            reads.clear();
            writes.clear();
            JButton reset = components(panel, JButton.class).stream()
                .filter(button -> "Reset".equals(button.getText())).findFirst().get();
            reset.doClick();
            assertEquals(Arrays.asList(defaultSeconds), writes);
            assertTrue(reads.isEmpty()); // Reset uses the editor's save path without rereading the row.
            input.setText("12");
            String key = WarningThresholds.key(BOSS_ABYSSAL_SIRE);
            panel.refresh(key); // The config event for Reset arrives after another edit began.
            assertEquals(Arrays.asList(key), reads);
            assertEquals("12", input.getText());
            reset.doClick(); // Reset must also discard a draft when the saved value is already the default.
            assertEquals(Integer.toString(defaultSeconds), input.getText());
            assertEquals(Arrays.asList(defaultSeconds), writes);
            input.setText("8");
            profile = new HashMap<>();
            panel.refresh(key);
            assertEquals(Integer.toString(defaultSeconds), input.getText()); // A profile switch forces refresh even if both saved values equal the default.
            assertTrue(profile.isEmpty());
        });
    }

    @Test public void configEventsIgnoreOtherPluginsButStillRecomputeOwnSettings() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin();
        int[] reads = {0};
        set(plugin, "config", new EscapeCrystalNotifyConfig() {
            @Override public boolean displayBosses() { reads[0]++; return true; }
        });
        ConfigChanged event = new ConfigChanged();
        event.setGroup("menuentryswapper");
        event.setKey("item_1");
        plugin.onConfigChanged(event);
        assertEquals(0, reads[0]);
        event.setGroup(EscapeCrystalNotifyConfig.GROUP);
        event.setKey("displayBosses");
        plugin.onConfigChanged(event);
        assertTrue(reads[0] > 0);
    }

    @Test public void menuUsesHoveredBossAndKeepsLogoutPriority() throws Exception {
        thresholds.set(BOSS_ARAXXOR, 4, profile); // Explicit boundary for this behavior test.
        EscapeCrystalNotifyPlugin plugin = plugin();
        List<String> reads = new ArrayList<>();
        set(plugin, "thresholds", new WarningThresholds(key -> {
            reads.add(key);
            return profile.get(key);
        }, (key, value) -> profile.put(key, value.toString()), () -> profile));
        LocatedEntrance araxxor = entrance(BOSS_ARAXXOR);
        LocatedEntrance amoxliatl = entrance(BOSS_AMOXLIATL);
        PluginTestSupport.entrance(plugin).getValidEntrances().addAll(Arrays.asList(araxxor, amoxliatl));
        thresholds.set(BOSS_AMOXLIATL, 10, profile);
        MenuEntry[][] menu = {new MenuEntry[]{menuEntry(amoxliatl.getTarget().getId())}};
        installClient(plugin, menu, EnumSet.noneOf(WorldType.class));
        plugin.onPostMenuSort(new PostMenuSort());
        assertEquals(1, menu[0].length);
        assertEquals(Arrays.asList("maximumSeconds_BOSS_AMOXLIATL"), reads);
        reads.clear();
        menu[0] = new MenuEntry[]{menuEntry(araxxor.getTarget().getId())};
        plugin.onPostMenuSort(new PostMenuSort());
        assertEquals(2, menu[0].length);
        assertTrue(menu[0][1].getOption().contains("Crystal setting too high (6s > 4s)"));
        assertTrue(menu[0][1].getOption().contains("ff8c00"));
        assertEquals(Arrays.asList("maximumSeconds_BOSS_ARAXXOR"), reads);
        reads.clear();
        menu[0] = new MenuEntry[]{menuEntry(0)};
        plugin.onPostMenuSort(new PostMenuSort());
        assertEquals(1, menu[0].length);
        assertTrue(reads.isEmpty());
        // Entries that only share the entrance's ID are not it: another tile, another world view, or not an
        // action on an object at all.
        for (MenuEntry matchingId : Arrays.asList(
            menuEntry(araxxor.getTarget().getId()).setParam0(11),
            menuEntry(araxxor.getTarget().getId()).setWorldViewId(2),
            menuEntry(araxxor.getTarget().getId()).setType(MenuAction.WALK))) {
            menu[0] = new MenuEntry[]{matchingId};
            plugin.onPostMenuSort(new PostMenuSort());
            assertEquals(1, menu[0].length);
            assertTrue(reads.isEmpty());
            reads.clear();
        }
        for (String field : Arrays.asList("escapeCrystalActive", "escapeCrystalWithPlayer")) {
            CrystalTestSupport.set(plugin, field, false);
            menu[0] = new MenuEntry[]{menuEntry(araxxor.getTarget().getId())};
            plugin.onPostMenuSort(new PostMenuSort());
            assertTrue(menu[0][1].getOption().contains("Where's Your Crystal?"));
            assertTrue(reads.isEmpty());
            CrystalTestSupport.set(plugin, field, true);
        }
        LocatedEntrance doom = entrance(BOSS_DOOM_OF_MOKHAIOTL);
        PluginTestSupport.entrance(plugin).getValidEntrances().clear();
        PluginTestSupport.entrance(plugin).getValidEntrances().add(doom);
        set(plugin, "currentChunkId", lobbyChunk(SafeguardBoss.DOOM));
        PluginTestSupport.loggedInForTicks(plugin, 31500);
        set(plugin, "config", new EscapeCrystalNotifyConfig() {
            @Override public SafeguardAccountType doomSixHourMode() { return SafeguardAccountType.HC_ONLY; }
        });
        menu[0] = new MenuEntry[]{menuEntry(doom.getTarget().getId())};
        plugin.onPostMenuSort(new PostMenuSort());
        assertTrue(menu[0][1].getOption().contains("Relog"));
        assertTrue(reads.isEmpty());
        set(plugin, "config", new EscapeCrystalNotifyConfig() {
            @Override public boolean deprioritizeEntranceEnterOption() { return false; }
            @Override public SafeguardAccountType doomSixHourMode() { return SafeguardAccountType.HC_ONLY; }
        });
        menu[0] = new MenuEntry[]{menuEntry(doom.getTarget().getId())};
        plugin.onPostMenuSort(new PostMenuSort());
        assertTrue(menu[0][1].getOption().contains("Relog"));
        assertTrue(reads.isEmpty());
    }

    @Test public void entranceLogoutWarningsUseEachBossThreshold() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin();
        set(plugin, "config", new EscapeCrystalNotifyConfig() {
            @Override public boolean deprioritizeEntranceEnterOption() { return false; }
            @Override public SafeguardAccountType leviathanSixHourMode() { return SafeguardAccountType.ALWAYS; }
            @Override public SafeguardAccountType doomSixHourMode() { return SafeguardAccountType.ALWAYS; }
            @Override public int leviathanSixHourWarningTicks() { return 32000; }
            @Override public int doomSixHourWarningTicks() { return 33000; }
        });
        for (RegionDefinition region : Arrays.asList(BOSS_THE_LEVIATHAN, BOSS_DOOM_OF_MOKHAIOTL)) {
            boolean leviathan = region == BOSS_THE_LEVIATHAN;
            set(plugin, "currentChunkId", lobbyChunk(leviathan ? SafeguardBoss.LEVIATHAN : SafeguardBoss.DOOM));
            LocatedEntrance entrance = entrance(region);
            int threshold = leviathan ? 32000 : 33000;
            PluginTestSupport.loggedInForTicks(plugin, threshold - 1);
            assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(entrance));
            PluginTestSupport.loggedInForTicks(plugin, threshold);
            assertTrue(PluginTestSupport.menus(plugin).getEntranceMenuWarning(entrance).contains("Relog"));
        }
        set(plugin, "config", new EscapeCrystalNotifyConfig() {
            @Override public boolean deprioritizeEntranceEnterOption() { return false; }
            @Override public SafeguardAccountType leviathanLogoutSafeguardMode() { return SafeguardAccountType.ALWAYS; }
            @Override public SafeguardAccountType doomLogoutSafeguardMode() { return SafeguardAccountType.ALWAYS; }
            @Override public SafeguardAccountType leviathanSixHourMode() { return SafeguardAccountType.DISABLED; }
            @Override public SafeguardAccountType doomSixHourMode() { return SafeguardAccountType.DISABLED; }
        });
        for (RegionDefinition region : Arrays.asList(BOSS_THE_LEVIATHAN, BOSS_DOOM_OF_MOKHAIOTL)) {
            set(plugin, "currentChunkId", lobbyChunk(region == BOSS_THE_LEVIATHAN ? SafeguardBoss.LEVIATHAN : SafeguardBoss.DOOM));
            assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(entrance(region)));
        }
    }

    @Test public void respectsPvpAccountRegionAndHighlightOnlyEntrances() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin();
        PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance(BOSS_ARTIO));
        assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
        PluginTestSupport.entrance(plugin).getValidEntrances().clear();
        PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance(BOSS_ARAXXOR));
        installClient(plugin, new MenuEntry[][]{new MenuEntry[0]}, EnumSet.of(WorldType.PVP));
        assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
        installClient(plugin, new MenuEntry[][]{new MenuEntry[0]}, EnumSet.noneOf(WorldType.class));
        set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.NON_HARDCORE);
        assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
        set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
        set(plugin, "atNotifyRegionId", false);
        assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
    }

    @Test public void overlayPaintsOrangeOnlyAboveMaximum() throws Exception {
        thresholds.set(BOSS_ARAXXOR, 4, profile); // Explicit boundary for this behavior test.
        EscapeCrystalNotifyPlugin plugin = plugin();
        List<String> reads = new ArrayList<>();
        set(plugin, "thresholds", new WarningThresholds(key -> {
            reads.add(key);
            return profile.get(key);
        }, (key, value) -> profile.put(key, value.toString()), () -> profile));
        PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance(BOSS_ARAXXOR));
        set(plugin, "entranceIcon", new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));
        EntranceOverlay overlay = PluginTestSupport.entranceOverlay(plugin, new EscapeCrystalNotifyConfig() {});
        BufferedImage image = new BufferedImage(400, 250, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D graphics = image.createGraphics();
        overlay.render(graphics);
        graphics.dispose();
        assertEquals(Arrays.asList("maximumSeconds_BOSS_ARAXXOR"), reads);
        java.awt.Color fill = new java.awt.Color(image.getRGB(15, 15), true);
        assertEquals(255, fill.getRed());
        assertEquals(75, fill.getAlpha());
        assertTrue(Math.abs(140 - fill.getGreen()) <= 2); // Alpha compositing rounds channels.
        EscapeCrystalNotifyConfig hidden = new EscapeCrystalNotifyConfig() {
            @Override public boolean displayEntranceOverlay() { return false; }
        };
        BufferedImage hiddenImage = new BufferedImage(400, 250, BufferedImage.TYPE_INT_ARGB);
        graphics = hiddenImage.createGraphics();
        PluginTestSupport.entranceOverlay(plugin, hidden).render(graphics);
        graphics.dispose();
        assertEquals(0, hiddenImage.getRGB(15, 15));
        assertNotNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
        set(plugin, "config", new EscapeCrystalNotifyConfig() {
            @Override public boolean deprioritizeEntranceEnterOption() { return false; }
        });
        assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
        assertEquals(4, PluginTestSupport.thresholdCheck(plugin).getExceededMaximumSeconds(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
        thresholds.set(BOSS_ARAXXOR, 6, profile);
        BufferedImage safe = new BufferedImage(400, 250, BufferedImage.TYPE_INT_ARGB);
        graphics = safe.createGraphics();
        overlay.render(graphics);
        graphics.dispose();
        assertEquals(0, safe.getRGB(15, 15));
    }

    @Test public void safeEntranceHighlightsWithoutRegionNotifications() throws Exception {
        EscapeCrystalNotifyPlugin plugin = plugin();
        set(plugin, "accountType", HardcoreType.STANDARD_HARDCORE);
        plugin.onConfigChanged(null);
        set(plugin, "atNotifyRegionId", false);
        set(plugin, "currentRegionId", 12582);
        set(plugin, "regionLocationRequirementsMet", true);
        set(plugin, "currentWorldPoint", new WorldPoint(3176, 2477, 0));
        set(plugin, "entranceIcon", new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));
        PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance(BOSS_SHELLBANE_GRYPHON));
        EntranceOverlay overlay = PluginTestSupport.entranceOverlay(plugin, new EscapeCrystalNotifyConfig() {});
        BufferedImage image = new BufferedImage(400, 250, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D graphics = image.createGraphics();
        overlay.render(graphics);
        graphics.dispose();
        assertFalse(PluginTestSupport.location(plugin).isAtNotifyRegionId());
        assertNotEquals(0, image.getRGB(15, 15));
        assertNotNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
        assertEquals(BOSS_SHELLBANE_GRYPHON, Encounters.forEntrance(
            PluginTestSupport.entrance(plugin).getValidEntrances().get(0).getDefinition()));

        CrystalTestSupport.set(plugin, "escapeCrystalWithPlayer", true);
        CrystalTestSupport.set(plugin, "escapeCrystalActive", true);
        thresholds.set(BOSS_SHELLBANE_GRYPHON, 6, profile);
        BufferedImage ready = new BufferedImage(400, 250, BufferedImage.TYPE_INT_ARGB);
        graphics = ready.createGraphics();
        overlay.render(graphics);
        graphics.dispose();
        assertEquals(0, ready.getRGB(15, 15));
        assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
    }

    private EscapeCrystalNotifyPlugin plugin() throws Exception {
        EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
        set(plugin, "config", new EscapeCrystalNotifyConfig() {});
        set(plugin, "thresholds", thresholds);
        set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
        set(plugin, "atNotifyRegionId", true);
        CrystalTestSupport.set(plugin, "escapeCrystalInactivityTicks", 10);
        set(plugin, "currentWorldPoint", new WorldPoint(3200, 3200, 0));
        installClient(plugin, new MenuEntry[][]{new MenuEntry[0]}, EnumSet.noneOf(WorldType.class));
        return plugin;
    }

    /** Puts the player in a safeguarded boss's lobby, or in neither lobby when null. */
    private static int lobbyChunk(SafeguardBoss boss) {
        return boss == null ? 0 : boss.getLobbyChunkIds().iterator().next();
    }

    /** The main scene, not an instance, as every entrance here is in. */
    private static final WorldView TOP_LEVEL_VIEW = (WorldView) Proxy.newProxyInstance(WorldView.class.getClassLoader(),
        new Class[]{WorldView.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "getId": return WorldView.TOPLEVEL;
                case "isInstance": return false;
                default: return null;
            }
        });

    private LocatedEntrance entrance(RegionDefinition region) {
        EntranceDefinition definition = region.getRegionEntrance();
        int id = definition.getEntranceIds()[0];
        GameObject target = (GameObject) Proxy.newProxyInstance(GameObject.class.getClassLoader(), new Class[]{GameObject.class},
            (p, m, a) -> {
                switch (m.getName()) {
                    case "getId": return id;
                    case "getWorldLocation": return new WorldPoint(3200, 3200, 0);
                    case "getLocalLocation": return new net.runelite.api.coords.LocalPoint(10 * 128, 20 * 128);
                    case "getSceneMinLocation": return new net.runelite.api.Point(10, 20);
                    case "getWorldView": return TOP_LEVEL_VIEW;
                    case "getConvexHull": return new Rectangle(10, 10, 20, 20);
                    case "getCanvasTextLocation": return new net.runelite.api.Point(200, 100);
                    default: return null;
                }
            });
        return new LocatedEntrance(new EntranceTarget(target), definition, new WorldPoint(3200, 3200, 0), id);
    }

    private void installClient(EscapeCrystalNotifyPlugin plugin, MenuEntry[][] menu, EnumSet<WorldType> worlds) throws Exception {
        set(plugin, "client", Proxy.newProxyInstance(Client.class.getClassLoader(), new Class[]{Client.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "getWorldType": return worlds;
                case "getMenuEntries": return menu[0];
                case "setMenuEntries": menu[0] = (MenuEntry[]) a[0]; return null;
                case "createMenuEntry":
                    MenuEntry created = menuEntry(0);
                    List<MenuEntry> entries = new ArrayList<>(Arrays.asList(menu[0]));
                    entries.add((Integer) a[0], created);
                    menu[0] = entries.toArray(new MenuEntry[0]);
                    return created;
                default: return null;
            }
        }));
    }

    private MenuEntry menuEntry(int id) {
        Map<String, Object> values = new HashMap<>();
        values.put("Identifier", id);
        values.put("Type", MenuAction.GAME_OBJECT_FIRST_OPTION);
        values.put("Param0", 10);
        values.put("Param1", 20);
        values.put("WorldViewId", WorldView.TOPLEVEL);
        return (MenuEntry) Proxy.newProxyInstance(MenuEntry.class.getClassLoader(), new Class[]{MenuEntry.class}, (p, m, a) -> {
            if (m.getName().equals("onClick")) {
                if (a == null) return values.get("onClick");
                values.put("onClick", a[0]);
                return p;
            }
            if (m.getName().startsWith("set")) { values.put(m.getName().substring(3), a[0]); return p; }
            return values.get(m.getName().substring(3));
        });
    }

    private JSpinner findSpinner(Container container) {
        return components(container, JSpinner.class).stream().findFirst().orElse(null);
    }

    private <T> List<T> components(Container container, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (java.awt.Component child : container.getComponents()) {
            if (type.isInstance(child)) found.add(type.cast(child));
            if (child instanceof Container) found.addAll(components((Container) child, type));
        }
        return found;
    }

    private void set(EscapeCrystalNotifyPlugin target, String name, Object value) throws Exception {
        PluginTestSupport.set(target, name, value);
    }
}

