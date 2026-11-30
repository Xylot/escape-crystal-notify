package com.escapecrystalnotify.entrance.thresholds;

import com.escapecrystalnotify.location.regions.Encounters;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.entrance.thresholds.ui.WarningThresholdPanel;
import java.awt.Container;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class WarningThresholdDefaultsTest {
    @Test public void everyTableEntranceSetsItsDefaultWarnThreshold() {
        for (RegionDefinition region : RegionDefinition.values()) {
            if (region.getRegionEntrance() == null) continue;
            int seconds = region.getRegionEntrance().getDefaultWarnThreshold();
            assertTrue(region.name() + " has no default warn threshold", seconds >= WarningThresholds.MIN_SECONDS);
            assertEquals(region.name(), seconds, Encounters.defaultSeconds(region));
        }
    }

    /** Bosses with no entrance keep the defaults they had before the table held thresholds. */
    @Test public void bossesWithoutAnEntranceKeepTheirOwnDefault() {
        assertEquals(5, Encounters.defaultSeconds(RegionDefinition.BOSS_BARROWS));
        assertEquals(2, Encounters.defaultSeconds(RegionDefinition.BOSS_CRAZY_ARCHAEOLOGIST));
        assertEquals(2, Encounters.defaultSeconds(RegionDefinition.BOSS_SKOTIZO));
        assertEquals(Encounters.DEFAULT_SECONDS, Encounters.defaultSeconds(RegionDefinition.BOSS_GIANT_MOLE));
    }

    @Test public void everyBossAndRaidUsesItsDefaultUnlessOverridden() {
        Map<String, String> saved = new HashMap<>();
        WarningThresholds thresholds = new WarningThresholds(
            saved::get, (key, value) -> saved.put(key, value.toString()), () -> saved);
        for (RegionDefinition region : RegionDefinition.values()) {
            if (!Encounters.supported(region)) continue;
            int expected = Encounters.defaultSeconds(region);
            assertTrue(region.name(), expected >= WarningThresholds.MIN_SECONDS);
            saved.clear();
            assertEquals(expected, thresholds.get(region));
            for (String invalid : new String[]{"", " ", "1", "-2", "2.5", "invalid", "999999999999"}) {
                saved.put(WarningThresholds.key(region), invalid);
                assertEquals(region.name(), expected, thresholds.get(region));
            }
            int override = expected == 9 ? 10 : 9;
            thresholds.set(region, override, saved);
            assertEquals(override, thresholds.get(region));
            for (RegionDefinition other : Encounters.all()) {
                if (other == region) continue;
                assertEquals(Encounters.defaultSeconds(other), thresholds.get(other));
            }
        }
    }

    @Test public void everyEditorAndResetUsesTheEncounterDefault() throws Exception {
        Map<String, String> saved = new HashMap<>();
        WarningThresholds thresholds = new WarningThresholds(
            saved::get, (key, value) -> saved.put(key, value.toString()), () -> saved);
        SwingUtilities.invokeAndWait(() -> {
            WarningThresholdPanel panel = new WarningThresholdPanel(thresholds, (id, label) -> {});
            try {
                Field field = WarningThresholdPanel.class.getDeclaredField("rows");
                field.setAccessible(true);
                Map<?, ?> rows = (Map<?, ?>) field.get(panel);
                for (RegionDefinition region : Encounters.all()) {
                    if (!Encounters.hasEntrance(region)) continue;
                    Container row = (Container) rows.get(WarningThresholds.key(region));
                    JSpinner spinner = find(row, JSpinner.class);
                    JButton reset = findReset(row);
                    int expected = Encounters.defaultSeconds(region);
                    assertEquals(expected, spinner.getValue());
                    JFormattedTextField input = ((JSpinner.NumberEditor) spinner.getEditor()).getTextField();
                    assertTrue(input.getToolTipText().contains("default: " + expected + ")"));
                    assertEquals("Reset to " + expected + " seconds", reset.getToolTipText());
                    spinner.setValue(expected == 9 ? 10 : 9);
                    reset.doClick();
                    assertEquals(expected, spinner.getValue());
                    assertEquals(expected, thresholds.get(region));
                }
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    private JButton findReset(Container parent) {
        for (java.awt.Component child : parent.getComponents()) {
            if (child instanceof JButton && "Reset".equals(((JButton) child).getText())) return (JButton) child;
            if (child instanceof Container) {
                JButton found = findReset((Container) child);
                if (found != null) return found;
            }
        }
        return null;
    }

    private <T> T find(Container parent, Class<T> type) {
        for (java.awt.Component child : parent.getComponents()) {
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container) {
                T found = find((Container) child, type);
                if (found != null) return found;
            }
        }
        return null;
    }
}
