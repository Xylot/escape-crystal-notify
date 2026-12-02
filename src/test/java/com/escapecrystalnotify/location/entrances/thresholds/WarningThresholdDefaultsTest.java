package com.escapecrystalnotify.location.entrances.thresholds;

import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.areas.AreaIndex;
import com.escapecrystalnotify.location.entrances.thresholds.ui.WarningThresholdPanel;
import java.awt.Container;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class WarningThresholdDefaultsTest
{
	/** Bosses with no entrance keep the defaults they had before the table held thresholds. */
	@Test public void bossesWithoutAnEntranceKeepTheirOwnDefault()
	{
		assertEquals(5, SupportedAreas.BOSS_BARROWS.definition().getDefaultMaximumSeconds());
		assertEquals(2, SupportedAreas.BOSS_CRAZY_ARCHAEOLOGIST.definition().getDefaultMaximumSeconds());
		assertEquals(2, SupportedAreas.BOSS_SKOTIZO.definition().getDefaultMaximumSeconds());
		assertEquals(AreaDefinition.DEFAULT_MAXIMUM_SECONDS, SupportedAreas.BOSS_GIANT_MOLE.definition().getDefaultMaximumSeconds());
	}

	@Test public void everyBossAndRaidUsesItsDefaultUnlessOverridden()
	{
		Map<String, String> saved = new HashMap<>();
		WarningThresholds thresholds = new WarningThresholds(
			saved::get, (key, value) -> saved.put(key, value.toString()), () -> saved);
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			if (!area.isEncounter()) continue;
			int expected = area.getDefaultMaximumSeconds();
			assertTrue(area.getKey(), expected >= WarningThresholds.MIN_SECONDS);
			saved.clear();
			assertEquals(expected, thresholds.get(area));
			for (String invalid : new String[]{"", " ", "1", "-2", "2.5", "invalid", "999999999999"})
			{
				saved.put(WarningThresholds.key(area), invalid);
				assertEquals(area.getKey(), expected, thresholds.get(area));
			}
			int override = expected == 9 ? 10 : 9;
			thresholds.set(area, override, saved);
			assertEquals(override, thresholds.get(area));
			for (AreaDefinition other : AreaIndex.ENCOUNTERS)
			{
				if (other == area) continue;
				assertEquals(other.getDefaultMaximumSeconds(), thresholds.get(other));
			}
		}
	}

	@Test public void everyEditorAndResetUsesTheEncounterDefault() throws Exception
	{
		Map<String, String> saved = new HashMap<>();
		WarningThresholds thresholds = new WarningThresholds(
			saved::get, (key, value) -> saved.put(key, value.toString()), () -> saved);
		SwingUtilities.invokeAndWait(() ->
		{
			WarningThresholdPanel panel = new WarningThresholdPanel(thresholds, (id, label) -> {});
			try
			{
				Field field = WarningThresholdPanel.class.getDeclaredField("rows");
				field.setAccessible(true);
				Map<?, ?> rows = (Map<?, ?>) field.get(panel);
				for (AreaDefinition area : AreaIndex.ENCOUNTERS)
				{
					if (!area.hasMaximumSetting()) continue;
					Container row = (Container) rows.get(WarningThresholds.key(area));
					JSpinner spinner = find(row, JSpinner.class);
					JButton reset = findReset(row);
					int expected = area.getDefaultMaximumSeconds();
					assertEquals(expected, spinner.getValue());
					JFormattedTextField input = ((JSpinner.NumberEditor) spinner.getEditor()).getTextField();
					assertTrue(input.getToolTipText().contains("default: " + expected + ")"));
					assertEquals("Reset to " + expected + " seconds", reset.getToolTipText());
					spinner.setValue(expected == 9 ? 10 : 9);
					reset.doClick();
					assertEquals(expected, spinner.getValue());
					assertEquals(expected, thresholds.get(area));
				}
			}
			catch (ReflectiveOperationException e)
			{
				throw new AssertionError(e);
			}
		});
	}

	private JButton findReset(Container parent)
	{
		for (java.awt.Component child : parent.getComponents())
		{
			if (child instanceof JButton && "Reset".equals(((JButton) child).getText())) return (JButton) child;
			if (child instanceof Container)
			{
				JButton found = findReset((Container) child);
				if (found != null) return found;
			}
		}
		return null;
	}

	private <T> T find(Container parent, Class<T> type)
	{
		for (java.awt.Component child : parent.getComponents())
		{
			if (type.isInstance(child)) return type.cast(child);
			if (child instanceof Container)
			{
				T found = find((Container) child, type);
				if (found != null) return found;
			}
		}
		return null;
	}
}
