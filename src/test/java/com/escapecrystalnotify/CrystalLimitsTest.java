package com.escapecrystalnotify;

import com.escapecrystalnotify.testing.Canvas;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.limits.ui.CrystalLimitInput;
import com.escapecrystalnotify.limits.ui.CrystalLimitPanel;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.entrances.EntranceTarget;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.entrances.overlays.EntranceOverlay;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.*;
import javax.swing.*;
import net.runelite.api.*;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.PostMenuSort;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.ui.components.IconTextField;
import org.junit.Test;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static com.escapecrystalnotify.PluginTestSupport.set;
import static org.junit.Assert.*;

public class CrystalLimitsTest
{
	private static final SafeguardDefinition LEVIATHAN = SupportedAreas.BOSS_THE_LEVIATHAN.definition().getSafeguard();
	private static final SafeguardDefinition DOOM = SupportedAreas.BOSS_DOOM_OF_MOKHAIOTL.definition().getSafeguard();
	private Map<String, String> profile = new HashMap<>();
	private final CrystalLimits limits = new CrystalLimits(
		key -> profile.get(key), (key, value) -> profile.put(key, value.toString()), () -> profile);

	@Test public void rightClickAddsOneActionForTheHoveredEntranceAndOpensItsPrompt() throws Exception
	{
		List<AreaDefinition> opened = new ArrayList<>();
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		set(plugin, "limitInput", new CrystalLimitInput()
		{
			@Override public void openLimitInput(AreaDefinition encounter) { opened.add(encounter); }
		});
		set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		LocatedEntrance entrance = entrance(SupportedAreas.BOSS_ARAXXOR.definition());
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
		set(plugin, "inEntranceRegion", true); // Valid entrances are only kept where entrances warn.
		plugin.onMenuOpened(event);
		assertEquals(3, menu[0].length); // Nor a non-hardcore account while the plugin requires a hardcore one.
		set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
		plugin.onMenuOpened(event);
		assertEquals(4, menu[0].length);
		assertSame(enter, menu[0][3]);
		assertEquals("Set crystal limit", menu[0][1].getOption());
		assertTrue(menu[0][1].getTarget().contains("Araxxor"));
		assertEquals(MenuAction.RUNELITE, menu[0][1].getType());
		menu[0][1].onClick().accept(menu[0][1]);
		assertEquals(Arrays.asList(SupportedAreas.BOSS_ARAXXOR.definition()), opened);
	}

	@Test public void rightClickMatchesNpcDefinitionIdInsteadOfMenuIndex() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin();
		LocatedEntrance entrance = entrance(SupportedAreas.BOSS_NIGHTMARE.definition());
		int id = entrance.getTarget().getId();
		NPC npc = answering(NPC.class, (name, a) -> name.equals("getId") ? id : null);
		entrance = new LocatedEntrance(new EntranceTarget(npc), entrance.getDefinition(), entrance.getInitialWorldPoint(), id);
		PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance);
		MenuEntry npcEntry = answering(MenuEntry.class, (name, a) -> name.equals("getNpc") ? npc : 42);
		MenuEntry[][] menu = {new MenuEntry[]{npcEntry}};
		installClient(plugin, menu, EnumSet.noneOf(WorldType.class));
		MenuOpened event = new MenuOpened();
		event.setMenuEntries(menu[0]);
		plugin.onMenuOpened(event);
		assertEquals(2, menu[0].length);
		assertEquals("Set crystal limit", menu[0][1].getOption());
		assertTrue(menu[0][1].getTarget().contains("Nightmare"));
	}

	@Test public void limitsAreCappedAtTheMaximum() throws Exception
	{
		AreaDefinition araxxor = SupportedAreas.BOSS_ARAXXOR.definition();
		EscapeCrystalNotifyPlugin plugin = plugin();
		for (String above : Arrays.asList("300", "301", "500", "999999999999"))
		{
			limits.set(araxxor, 7, profile);
			assertTrue(above, PluginTestSupport.limitInput(plugin).saveLimitInput(araxxor, above, profile));
			assertEquals(above, "300", profile.get(CrystalLimits.key(araxxor)));
		}
		limits.set(araxxor, 500, profile);
		assertEquals("300", profile.get(CrystalLimits.key(araxxor)));
		// Saved before the maximum existed: read as the maximum, not the default.
		profile.put(CrystalLimits.key(araxxor), "500");
		limits.refresh();
		assertEquals(300, limits.get(araxxor));
	}

	@Test public void chatboxInputRejectsInvalidValuesAndDoesNotSaveToAnotherProfile() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin();
		assertTrue(PluginTestSupport.limitInput(plugin).saveLimitInput(SupportedAreas.BOSS_ARAXXOR.definition(), "7", profile));
		assertEquals(7, limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
		for (String invalid : Arrays.asList("", "0", "1", "-1", "1.5", "word"))
		{
			assertFalse(PluginTestSupport.limitInput(plugin).saveLimitInput(SupportedAreas.BOSS_ARAXXOR.definition(), invalid, profile));
			assertEquals(7, limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
		}
		assertTrue(PluginTestSupport.limitInput(plugin).saveLimitInput(SupportedAreas.BOSS_ARAXXOR.definition(), "2", profile));
		assertEquals(2, limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
		limits.set(SupportedAreas.BOSS_ARAXXOR.definition(), 1, profile);
		assertEquals(2, limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
		Object oldProfile = profile;
		profile = new HashMap<>();
		assertTrue(PluginTestSupport.limitInput(plugin).saveLimitInput(SupportedAreas.BOSS_ARAXXOR.definition(), "9", oldProfile));
		assertTrue(profile.isEmpty());
		assertEquals(SupportedAreas.BOSS_ARAXXOR.definition().getDefaultLimitSeconds(), limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
	}

	@Test public void distinctLongProfileIdsWithSameValueAreTreatedAsSameProfile()
	{
		Map<String, String> saved = new HashMap<>();
		long[] profileId = {1000L};
		CrystalLimits idLimits = new CrystalLimits(saved::get, (k, v) -> saved.put(k, v.toString()),
			() -> Long.valueOf(profileId[0]));
		AreaDefinition araxxor = SupportedAreas.BOSS_ARAXXOR.definition();
		Object initial = idLimits.profile();
		// Simulates RuneLite replacing ConfigProfile with a new instance having the same id.
		idLimits.set(araxxor, 12, initial);
		assertEquals(12, idLimits.get(araxxor));
		profileId[0] = 2000L;
		idLimits.set(araxxor, 25, initial);
		assertEquals("Different profile ID must not be overwritten", 12, idLimits.get(araxxor));
	}

	@Test public void profilesPersistIndependentlyAndRejectStaleEdits()
	{
		assertEquals(SupportedAreas.BOSS_ARAXXOR.definition().getDefaultLimitSeconds(), limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
		for (String invalid : Arrays.asList("", "-1", "0", "1", "2.5", "bad"))
		{
			profile.put("maximumSeconds_BOSS_ARAXXOR", invalid);
			limits.refresh(); // As the change event for the saved limit would.
			assertEquals(SupportedAreas.BOSS_ARAXXOR.definition().getDefaultLimitSeconds(), limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
		}
		Map<String, String> first = profile;
		limits.set(SupportedAreas.BOSS_ARAXXOR.definition(), 8, first);
		assertEquals(8, limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
		assertEquals(SupportedAreas.BOSS_AMOXLIATL.definition().getDefaultLimitSeconds(), limits.get(SupportedAreas.BOSS_AMOXLIATL.definition()));
		profile = new HashMap<>();
		limits.refresh(); // As a profile switch would.
		limits.set(SupportedAreas.BOSS_ARAXXOR.definition(), 9, first);
		assertTrue(profile.isEmpty());
		assertEquals(SupportedAreas.BOSS_ARAXXOR.definition().getDefaultLimitSeconds(), limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
		limits.set(SupportedAreas.BOSS_ARAXXOR.definition(), 3, profile);
		assertEquals(3, limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
		profile = first;
		limits.refresh();
		assertEquals(8, limits.get(SupportedAreas.BOSS_ARAXXOR.definition()));
	}

	@Test public void catalogGroupsEntrancesAndCoversEveryBossAndRaid()
	{
		for (AreaDefinition area : SupportedAreas.definitions())
		{
			if (!area.isEncounter()) continue;
			assertTrue(AreaTable.supported().getAreas().getEncounters().contains(area));
			assertNotEquals(net.runelite.api.gameval.ItemID.TOB_TELEPORT, area.getPanelIcon());
			if (area.getEntrance() != null)
			{
				assertSame(area, AreaTable.supported().getEntrances().encounterOf(area.getEntrance()));
			}
		}
		assertFalse(SupportedAreas.BOSS_BARROWS.definition().hasCrystalLimit());
		assertFalse(SupportedAreas.BOSS_MYSTERIOUS_FIGURE.definition().hasCrystalLimit());
		assertNull(AreaTable.supported().getEntrances().encounterOf(EntranceDefinition.debug(123)));
	}

	@Test public void panelCommitsIntegersAndRefreshesWithoutWriting() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			List<Integer> icons = new ArrayList<>();
			CrystalLimitPanel panel = new CrystalLimitPanel(limits, AreaTable.supported().getAreas().getEncounters(), (id, label) -> icons.add(id));
			assertEquals(AreaTable.supported().getAreas().getEncounters().size(), icons.size());
			JSpinner spinner = findSpinner(panel);
			int defaultSeconds = (Integer) spinner.getValue();
			JFormattedTextField input = ((JSpinner.NumberEditor) spinner.getEditor()).getTextField();
			input.setText("9");
			input.postActionEvent();
			assertEquals(9, spinner.getValue());
			assertEquals(1, profile.size());
			for (String invalid : Arrays.asList("", "0", "1", "-1", "2.5", "oops"))
			{
				input.setText(invalid);
				input.postActionEvent();
				assertEquals("9", input.getText());
			}
			input.setText("500");
			input.postActionEvent();
			assertEquals(300, spinner.getValue());
			assertNull(spinner.getNextValue());
			input.setText("2");
			input.postActionEvent();
			assertEquals(2, spinner.getValue());
			assertNull(spinner.getPreviousValue());
			input.setText("7");
			for (java.awt.event.FocusListener listener : input.getFocusListeners())
			{
				listener.focusLost(new java.awt.event.FocusEvent(input, java.awt.event.FocusEvent.FOCUS_LOST));
			}
			assertEquals(7, spinner.getValue());
			Map<String, String> first = profile;
			profile = new HashMap<>();
			limits.refresh(); // As a profile switch would.
			input.setText("12");
			input.postActionEvent();
			assertTrue(profile.isEmpty());
			assertEquals(defaultSeconds, spinner.getValue());
			profile = first;
			limits.refresh();
			panel.refresh();
			assertEquals(7, spinner.getValue());
			assertEquals(1, profile.size());
		});
	}

	@Test public void comparesRoundedSettingNotCountdownAndPreservesInactiveWarnings() throws Exception
	{
		limits.set(SupportedAreas.BOSS_ARAXXOR.definition(), 4, profile); // Explicit boundary for this behavior test.
		EscapeCrystalNotifyPlugin plugin = plugin();
		LocatedEntrance entrance = entrance(SupportedAreas.BOSS_ARAXXOR.definition());
		PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance);
		for (int ticks : new int[]{5, 6, 7})
		{
			CrystalTestSupport.set(plugin, "escapeCrystalInactivityTicks", ticks);
			assertEquals(0, PluginTestSupport.warnings(plugin).getExceededLimitSeconds(entrance));
		}
		CrystalTestSupport.set(plugin, "escapeCrystalInactivityTicks", 8); // 4.8 seconds displays as 5.
		CrystalTestSupport.set(plugin, "expectedTicksUntilTeleport", 0);
		assertEquals(4, PluginTestSupport.warnings(plugin).getExceededLimitSeconds(entrance));
		assertNotNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
		limits.set(SupportedAreas.BOSS_ARAXXOR.definition(), 5, profile);
		assertEquals(0, PluginTestSupport.warnings(plugin).getExceededLimitSeconds(entrance));
		CrystalTestSupport.set(plugin, "escapeCrystalActive", false);
		assertEquals(0, PluginTestSupport.warnings(plugin).getExceededLimitSeconds(entrance));
		assertNotNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
		CrystalTestSupport.set(plugin, "escapeCrystalActive", true);
		CrystalTestSupport.set(plugin, "escapeCrystalWithPlayer", false);
		assertEquals(0, PluginTestSupport.warnings(plugin).getExceededLimitSeconds(entrance));
		assertNotNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
		CrystalTestSupport.set(plugin, "escapeCrystalWithPlayer", true);
		LocatedEntrance araxxor = entrance(SupportedAreas.BOSS_ARAXXOR.definition());
		LocatedEntrance disabled = new LocatedEntrance(araxxor.getTarget(), EntranceDefinition.object(araxxor.getTarget().getId()).crystalDisabled(),
			araxxor.getInitialWorldPoint(), araxxor.getInitialTargetId());
		assertEquals(0, PluginTestSupport.warnings(plugin).getExceededLimitSeconds(disabled));
		LocatedEntrance debug = new LocatedEntrance(araxxor.getTarget(), EntranceDefinition.debug(araxxor.getTarget().getId()),
			araxxor.getInitialWorldPoint(), araxxor.getInitialTargetId());
		assertEquals(0, PluginTestSupport.warnings(plugin).getExceededLimitSeconds(debug));
	}

	@Test public void targetedRefreshPreservesOtherDraftsAndResetRespectsProfiles() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			CrystalLimitPanel panel = new CrystalLimitPanel(limits, AreaTable.supported().getAreas().getEncounters(), (id, label) -> {});
			List<JSpinner> spinners = components(panel, JSpinner.class);
			JSpinner first = spinners.get(0);
			int firstDefault = (Integer) first.getValue();
			int secondDefault = (Integer) spinners.get(1).getValue();
			JFormattedTextField draft = ((JSpinner.NumberEditor) spinners.get(1).getEditor()).getTextField();
			draft.setText("12");
			limits.set(SupportedAreas.BOSS_ABYSSAL_SIRE.definition(), 9, profile);
			panel.refresh(CrystalLimits.key(SupportedAreas.BOSS_ABYSSAL_SIRE.definition()));
			assertEquals(9, first.getValue());
			assertEquals("12", draft.getText());
			assertEquals(secondDefault, spinners.get(1).getValue());

			JButton reset = components(panel, JButton.class).stream()
				.filter(button -> "Reset".equals(button.getText())).findFirst().get();
			reset.doClick();
			assertEquals(firstDefault, first.getValue());
			assertEquals(SupportedAreas.BOSS_ABYSSAL_SIRE.definition().getDefaultLimitSeconds(), limits.get(SupportedAreas.BOSS_ABYSSAL_SIRE.definition()));
			assertEquals("12", draft.getText());

			profile = new HashMap<>();
			limits.set(SupportedAreas.BOSS_ABYSSAL_SIRE.definition(), 7, profile);
			reset.doClick(); // A stale panel must not reset the newly selected profile.
			assertEquals(7, first.getValue());
			assertEquals(7, limits.get(SupportedAreas.BOSS_ABYSSAL_SIRE.definition()));
			assertEquals(Integer.toString(secondDefault), draft.getText());
		});
	}

	@Test public void searchFiltersRowsAndSectionsWithoutChangingSettings() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			CrystalLimitPanel panel = new CrystalLimitPanel(limits, AreaTable.supported().getAreas().getEncounters(), (id, label) -> {});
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

	@Test public void nearbySectionReusesEditorsAndPreservesSearchAndDrafts() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			List<Integer> loadedIcons = new ArrayList<>();
			CrystalLimitPanel panel = new CrystalLimitPanel(limits, AreaTable.supported().getAreas().getEncounters(), (id, label) -> loadedIcons.add(id));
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
			panel.setNearbyBosses(Set.of(SupportedAreas.BOSS_ABYSSAL_SIRE.definition(), SupportedAreas.RAIDS_TOMBS_OF_AMASCUT.definition()));
			assertNotSame(bossSection, bossRow.getParent());
			assertSame(bossRow.getParent(), raidRow.getParent());
			assertEquals(2, bossRow.getParent().getComponentCount());
			assertSame(boss, findSpinner(panel));
			assertEquals(originalSpinners.size(), components(panel, JSpinner.class).size());
			assertEquals(AreaTable.supported().getAreas().getEncounters().size(), loadedIcons.size());
			assertEquals("12", draft.getText());
			assertTrue(profile.isEmpty());

			IconTextField search = components(panel, IconTextField.class).get(0);
			search.setText("tombs");
			assertFalse(bossRow.isVisible());
			assertTrue(raidRow.isVisible());
			panel.setNearbyBosses(Set.of(SupportedAreas.BOSS_ABYSSAL_SIRE.definition()));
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

	/** A boss removed by a completed quest no longer warns, so the panel hides it, and shows it again without the quest. */
	@Test public void panelHidesEncountersWhoseQuestIsCompleted() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			CrystalLimitPanel panel = new CrystalLimitPanel(limits, AreaTable.supported().getAreas().getEncounters(), (id, label) -> {});
			Container figure = row(panel, "Mysterious Figure");
			Container sire = row(panel, "Abyssal Sire");
			Container bosses = figure.getParent();
			int index = Arrays.asList(bosses.getComponents()).indexOf(figure);
			Component after = bosses.getComponent(index + 1);
			int rowsBefore = bosses.getComponentCount();
			assertTrue(figure.isVisible());
			panel.setCompletedQuests(Set.of(Quest.DESERT_TREASURE_II__THE_FALLEN_EMPIRE));
			assertFalse(figure.isVisible());
			assertNull("Out of the list, so its grid cell leaves no gap", figure.getParent());
			assertEquals(rowsBefore - 1, bosses.getComponentCount());
			assertSame("The next boss moves up", after, bosses.getComponent(index));
			assertTrue("A boss without a quest", sire.isVisible());
			IconTextField search = components(panel, IconTextField.class).get(0);
			search.setText("mysterious");
			assertFalse("Not found by searching", figure.isVisible());
			assertTrue(components(panel, JLabel.class).stream()
				.anyMatch(label -> "No matching encounters".equals(label.getText()) && label.isVisible()));
			search.setText("");
			panel.setCompletedQuests(Set.of());
			assertTrue(figure.isVisible());
			assertSame("Back in its place", figure, bosses.getComponent(index));
		});
	}

	/** The row of the boss or raid with this name. */
	private Container row(CrystalLimitPanel panel, String name)
	{
		return components(panel, JLabel.class).stream()
			.filter(label -> label.getText() != null && label.getText().contains(">" + name + "<"))
			.findFirst().get().getParent().getParent();
	}

	@Test public void unsupportedEncountersHaveNoEditorAndRefreshPreservesTheirSavedSettings() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			limits.set(SupportedAreas.BOSS_BARROWS.definition(), 9, profile);
			CrystalLimitPanel panel = new CrystalLimitPanel(limits, AreaTable.supported().getAreas().getEncounters(), (id, label) -> {});
			List<JLabel> unavailable = new ArrayList<>();
			for (JLabel label : components(panel, JLabel.class))
			{
				if (label.getText() != null && label.getText().contains("Entrance warning unavailable"))
				{
					unavailable.add(label);
					Container row = label.getParent().getParent();
					assertTrue(components(row, JSpinner.class).isEmpty());
					assertTrue(components(row, JButton.class).isEmpty());
				}
			}
			long editable = AreaTable.supported().getAreas().getEncounters().stream()
				.filter(AreaDefinition::hasCrystalLimit).count();
			assertEquals(editable, components(panel, JSpinner.class).size());
			assertEquals(AreaTable.supported().getAreas().getEncounters().size() - editable, unavailable.size());
			panel.refresh(CrystalLimits.key(SupportedAreas.BOSS_BARROWS.definition()));
			panel.refresh();
			assertEquals(9, limits.get(SupportedAreas.BOSS_BARROWS.definition()));
			assertEquals(1, profile.size());
		});
	}

	@Test public void resetSavesOnceAndItsRefreshPreservesANewDraft() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			List<String> reads = new ArrayList<>();
			List<Integer> writes = new ArrayList<>();
			CrystalLimits settings = new CrystalLimits(key ->
			{
				reads.add(key);
				return profile.get(key);
			}, (key, value) -> {
				writes.add(value);
				profile.put(key, value.toString());
			}, () -> profile);
			CrystalLimitPanel panel = new CrystalLimitPanel(settings, AreaTable.supported().getAreas().getEncounters(), (id, label) -> {});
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
			String key = CrystalLimits.key(SupportedAreas.BOSS_ABYSSAL_SIRE.definition());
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

	@Test public void configEventsIgnoreOtherPluginsButStillRecomputeOwnSettings() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin();
		int[] reads = {0};
		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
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

	@Test public void menuUsesHoveredBossAndPutsTheCrystalWarningFirst() throws Exception
	{
		limits.set(SupportedAreas.BOSS_ARAXXOR.definition(), 4, profile); // Explicit boundary for this behavior test.
		EscapeCrystalNotifyPlugin plugin = plugin();
		List<String> reads = new ArrayList<>();
		set(plugin, "limits", new CrystalLimits(key ->
		{
			reads.add(key);
			return profile.get(key);
		}, (key, value) -> profile.put(key, value.toString()), () -> profile));
		LocatedEntrance araxxor = entrance(SupportedAreas.BOSS_ARAXXOR.definition());
		LocatedEntrance amoxliatl = entrance(SupportedAreas.BOSS_AMOXLIATL.definition());
		PluginTestSupport.entrance(plugin).getValidEntrances().addAll(Arrays.asList(araxxor, amoxliatl));
		limits.set(SupportedAreas.BOSS_AMOXLIATL.definition(), 10, profile);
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
			menuEntry(araxxor.getTarget().getId()).setType(MenuAction.WALK)))
		{
			menu[0] = new MenuEntry[]{matchingId};
			plugin.onPostMenuSort(new PostMenuSort());
			assertEquals(1, menu[0].length);
			assertTrue(reads.isEmpty());
			reads.clear();
		}
		for (String field : Arrays.asList("escapeCrystalActive", "escapeCrystalWithPlayer"))
		{
			CrystalTestSupport.set(plugin, field, false);
			menu[0] = new MenuEntry[]{menuEntry(araxxor.getTarget().getId())};
			plugin.onPostMenuSort(new PostMenuSort());
			assertTrue(menu[0][1].getOption().contains("Where's Your Crystal?"));
			assertTrue(reads.isEmpty());
			CrystalTestSupport.set(plugin, field, true);
		}
		LocatedEntrance doom = entrance(SupportedAreas.BOSS_DOOM_OF_MOKHAIOTL.definition());
		PluginTestSupport.entrance(plugin).getValidEntrances().clear();
		PluginTestSupport.entrance(plugin).getValidEntrances().add(doom);
		set(plugin, "chunkId", lobbyChunk(DOOM));
		PluginTestSupport.loggedInForTicks(plugin, 31500);
		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public SafeguardAccountType doomSixHourMode() { return SafeguardAccountType.HC_ONLY; }
		});
		menu[0] = new MenuEntry[]{menuEntry(doom.getTarget().getId())};
		plugin.onPostMenuSort(new PostMenuSort());
		assertTrue("The crystal warning comes first", menu[0][1].getOption().contains("too high"));
		assertEquals("Checking it reads only Doom's limit", 1, reads.size());
		reads.clear();
		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean deprioritizeEntranceEnterOption() { return false; }
			@Override public SafeguardAccountType doomSixHourMode() { return SafeguardAccountType.HC_ONLY; }
		});
		menu[0] = new MenuEntry[]{menuEntry(doom.getTarget().getId())};
		plugin.onPostMenuSort(new PostMenuSort());
		assertTrue(menu[0][1].getOption().contains("Relog"));
		assertTrue(reads.isEmpty());
	}

	@Test public void entranceLogoutWarningsUseEachBossThreshold() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin();
		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean deprioritizeEntranceEnterOption() { return false; }
			@Override public SafeguardAccountType leviathanSixHourMode() { return SafeguardAccountType.ALWAYS; }
			@Override public SafeguardAccountType doomSixHourMode() { return SafeguardAccountType.ALWAYS; }
			@Override public int leviathanSixHourWarningTicks() { return 32000; }
			@Override public int doomSixHourWarningTicks() { return 33000; }
		});
		for (AreaDefinition area : Arrays.asList(SupportedAreas.BOSS_THE_LEVIATHAN.definition(), SupportedAreas.BOSS_DOOM_OF_MOKHAIOTL.definition()))
		{
			boolean leviathan = area == SupportedAreas.BOSS_THE_LEVIATHAN.definition();
			set(plugin, "chunkId", lobbyChunk(leviathan ? LEVIATHAN : DOOM));
			LocatedEntrance entrance = entrance(area);
			int threshold = leviathan ? 32000 : 33000;
			PluginTestSupport.loggedInForTicks(plugin, threshold - 1);
			assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(entrance));
			PluginTestSupport.loggedInForTicks(plugin, threshold);
			assertTrue(PluginTestSupport.menus(plugin).getEntranceMenuWarning(entrance).contains("Relog"));
		}
		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean deprioritizeEntranceEnterOption() { return false; }
			@Override public SafeguardAccountType leviathanLogoutSafeguardMode() { return SafeguardAccountType.ALWAYS; }
			@Override public SafeguardAccountType doomLogoutSafeguardMode() { return SafeguardAccountType.ALWAYS; }
			@Override public SafeguardAccountType leviathanSixHourMode() { return SafeguardAccountType.DISABLED; }
			@Override public SafeguardAccountType doomSixHourMode() { return SafeguardAccountType.DISABLED; }
		});
		for (AreaDefinition area : Arrays.asList(SupportedAreas.BOSS_THE_LEVIATHAN.definition(), SupportedAreas.BOSS_DOOM_OF_MOKHAIOTL.definition()))
		{
			set(plugin, "chunkId", lobbyChunk(area == SupportedAreas.BOSS_THE_LEVIATHAN.definition() ? LEVIATHAN : DOOM));
			assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(entrance(area)));
		}
	}

	@Test public void respectsPvpAccountRegionAndHighlightOnlyEntrances() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin();
		PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance(SupportedAreas.BOSS_ARTIO.definition()));
		assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
		PluginTestSupport.entrance(plugin).getValidEntrances().clear();
		PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance(SupportedAreas.BOSS_ARAXXOR.definition()));
		installClient(plugin, new MenuEntry[][]{new MenuEntry[0]}, EnumSet.of(WorldType.PVP));
		assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
		installClient(plugin, new MenuEntry[][]{new MenuEntry[0]}, EnumSet.noneOf(WorldType.class));
		set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.NON_HARDCORE);
		assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
		set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
		set(plugin, "inWarningRegion", false);
		assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
	}

	@Test public void overlayPaintsOrangeOnlyAboveTheLimit() throws Exception
	{
		limits.set(SupportedAreas.BOSS_ARAXXOR.definition(), 4, profile); // Explicit boundary for this behavior test.
		EscapeCrystalNotifyPlugin plugin = plugin();
		List<String> reads = new ArrayList<>();
		set(plugin, "limits", new CrystalLimits(key ->
		{
			reads.add(key);
			return profile.get(key);
		}, (key, value) -> profile.put(key, value.toString()), () -> profile));
		PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance(SupportedAreas.BOSS_ARAXXOR.definition()));
		set(plugin, "entranceIcon", new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));
		EntranceOverlay overlay = PluginTestSupport.entranceOverlay(plugin, new EscapeCrystalNotifyConfig() {});
		BufferedImage image = Canvas.paint(400, 250, overlay::render);
		assertEquals(Arrays.asList("maximumSeconds_BOSS_ARAXXOR"), reads);
		java.awt.Color fill = new java.awt.Color(image.getRGB(15, 15), true);
		assertEquals(255, fill.getRed());
		assertEquals(75, fill.getAlpha());
		assertTrue(Math.abs(140 - fill.getGreen()) <= 2); // Alpha compositing rounds channels.
		EscapeCrystalNotifyConfig hidden = new EscapeCrystalNotifyConfig()
		{
			@Override public boolean displayEntranceOverlay() { return false; }
		};
		BufferedImage hiddenImage = Canvas.paint(400, 250, g -> PluginTestSupport.entranceOverlay(plugin, hidden).render(g));
		assertEquals(0, hiddenImage.getRGB(15, 15));
		assertNotNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
		set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public boolean deprioritizeEntranceEnterOption() { return false; }
		});
		assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
		assertEquals(4, PluginTestSupport.warnings(plugin).getExceededLimitSeconds(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
		limits.set(SupportedAreas.BOSS_ARAXXOR.definition(), 6, profile);
		PluginTestSupport.clearKeptSettings(plugin); // As the change event for the write would.
		BufferedImage safe = Canvas.paint(400, 250, overlay::render);
		assertEquals(0, safe.getRGB(15, 15));
	}

	@Test public void neighbouringCopiesMarkedSharedTextDrawTheirWarningOnceBetweenThem() throws Exception
	{
		// Hydra's door halves are marked sharedText; Araxxor's entrance is not.
		AreaDefinition shared = SupportedAreas.BOSS_HYDRA.definition();
		AreaDefinition own = SupportedAreas.BOSS_ARAXXOR.definition();
		assertTrue(shared.getEntrance().isSharedText());
		assertFalse(own.getEntrance().isSharedText());

		assertEquals("next to each other", List.of("middle"), warningTexts(shared, 1));
		assertEquals("at the farthest that shares", List.of("middle"), warningTexts(shared, 2));
		assertEquals("too far apart", List.of("left", "right"), warningTexts(shared, 3));
		assertEquals("not marked", List.of("left", "right"), warningTexts(own, 1));
	}

	/**
	 * Where two copies of the area's entrance, this many tiles apart with labels far apart on screen, draw their
	 * "setting too high" text: under the left copy, under the right, or once in the middle.
	 */
	private List<String> warningTexts(AreaDefinition area, int tilesApart) throws Exception
	{
		limits.set(area, 4, profile); // Below the crystal's 6 seconds, so each copy warns with text.
		EscapeCrystalNotifyPlugin plugin = plugin();
		set(plugin, "entranceIcon", new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));
		List<LocatedEntrance> valid = PluginTestSupport.entrance(plugin).getValidEntrances();
		valid.add(entrance(area, new WorldPoint(3200, 3200, 0), new net.runelite.api.Point(150, 100)));
		valid.add(entrance(area, new WorldPoint(3200 + tilesApart, 3200, 0), new net.runelite.api.Point(650, 100)));
		EscapeCrystalNotifyConfig config = new EscapeCrystalNotifyConfig() {};
		int text = config.highSettingOverlayTextColor().getRGB();
		BufferedImage image = Canvas.paint(800, 250, PluginTestSupport.entranceOverlay(plugin, config)::render);
		List<String> found = new ArrayList<>();
		if (drawsAround(image, text, 150)) found.add("left");
		if (drawsAround(image, text, 400)) found.add("middle");
		if (drawsAround(image, text, 650)) found.add("right");
		return found;
	}

	/** True when the colour is drawn within 20 pixels of this column, below the labels. */
	private static boolean drawsAround(BufferedImage image, int colour, int x)
	{
		for (int column = x - 20; column <= x + 20; column++)
		{
			for (int row = 110; row < image.getHeight(); row++) if (image.getRGB(column, row) == colour) return true;
		}
		return false;
	}

	@Test public void safeEntranceHighlightsWithoutRegionNotifications() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = plugin();
		set(plugin, "accountType", HardcoreType.STANDARD_HARDCORE);
		plugin.onConfigChanged(null);
		set(plugin, "inWarningRegion", false);
		set(plugin, "regionId", 12582);
		set(plugin, "inEntranceRegion", true);
		set(plugin, "worldPoint", new WorldPoint(3176, 2477, 0));
		set(plugin, "entranceIcon", new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));
		PluginTestSupport.entrance(plugin).getValidEntrances().add(entrance(SupportedAreas.BOSS_SHELLBANE_GRYPHON.definition()));
		EntranceOverlay overlay = PluginTestSupport.entranceOverlay(plugin, new EscapeCrystalNotifyConfig() {});
		BufferedImage image = Canvas.paint(400, 250, overlay::render);
		assertFalse(PluginTestSupport.location(plugin).getState().isInWarningRegion());
		assertNotEquals(0, image.getRGB(15, 15));
		assertNotNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
		assertEquals(SupportedAreas.BOSS_SHELLBANE_GRYPHON.definition(), AreaTable.supported().getEntrances().encounterOf(
			PluginTestSupport.entrance(plugin).getValidEntrances().get(0).getDefinition()));

		CrystalTestSupport.set(plugin, "escapeCrystalWithPlayer", true);
		CrystalTestSupport.set(plugin, "escapeCrystalActive", true);
		limits.set(SupportedAreas.BOSS_SHELLBANE_GRYPHON.definition(), 6, profile);
		BufferedImage ready = Canvas.paint(400, 250, overlay::render);
		assertEquals(0, ready.getRGB(15, 15));
		assertNull(PluginTestSupport.menus(plugin).getEntranceMenuWarning(PluginTestSupport.entrance(plugin).getValidEntrances().get(0)));
	}

	private EscapeCrystalNotifyPlugin plugin() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		set(plugin, "limits", limits);
		set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
		set(plugin, "inWarningRegion", true);
		CrystalTestSupport.set(plugin, "escapeCrystalInactivityTicks", 10);
		set(plugin, "worldPoint", new WorldPoint(3200, 3200, 0));
		installClient(plugin, new MenuEntry[][]{new MenuEntry[0]}, EnumSet.noneOf(WorldType.class));
		return plugin;
	}

	/** Puts the player in a safeguarded boss's lobby, or in neither lobby when null. */
	private static int lobbyChunk(SafeguardDefinition boss)
	{
		return boss == null ? 0 : boss.getLobbyChunkIds().iterator().next();
	}

	/** The main scene, not an instance, as every entrance here is in. */
	private static final WorldView TOP_LEVEL_VIEW = answering(WorldView.class, (name, a) ->
	{
			switch (name)
			{
				case "getId": return WorldView.TOPLEVEL;
				case "isInstance": return false;
				default: return null;
			}
		});

	private LocatedEntrance entrance(AreaDefinition area)
	{
		return entrance(area, new WorldPoint(3200, 3200, 0), new net.runelite.api.Point(200, 100));
	}

	/** A copy of the area's entrance on this tile, its label at this point on screen. */
	private LocatedEntrance entrance(AreaDefinition area, WorldPoint tile, net.runelite.api.Point label)
	{
		EntranceDefinition definition = area.getEntrance();
		int id = definition.getEntranceIds()[0];
		GameObject target = answering(GameObject.class, (name, a) ->
		{
				switch (name)
				{
					case "getId": return id;
					case "getWorldLocation": return tile;
					case "getLocalLocation": return new net.runelite.api.coords.LocalPoint(10 * 128, 20 * 128);
					case "getSceneMinLocation": return new net.runelite.api.Point(10, 20);
					case "getWorldView": return TOP_LEVEL_VIEW;
					case "getConvexHull": return new Rectangle(10, 10, 20, 20);
					case "getCanvasTextLocation": return label;
					default: return null;
				}
			});
		return new LocatedEntrance(new EntranceTarget(target), definition, tile, id);
	}

	private void installClient(EscapeCrystalNotifyPlugin plugin, MenuEntry[][] menu, EnumSet<WorldType> worlds) throws Exception
	{
		set(plugin, "client", PluginTestSupport.fakeClient((p, m, a) ->
		{
			switch (m.getName())
			{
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

	/** An entry for the first option on a game object with this ID, as the client lists one. */
	private static MenuEntry menuEntry(int id)
	{
		return MenuEntries.entry("", MenuAction.GAME_OBJECT_FIRST_OPTION, id, null)
			.setParam0(10).setParam1(20).setWorldViewId(WorldView.TOPLEVEL);
	}

	private JSpinner findSpinner(Container container)
	{
		return components(container, JSpinner.class).stream().findFirst().orElse(null);
	}

	private <T> List<T> components(Container container, Class<T> type)
	{
		List<T> found = new ArrayList<>();
		for (java.awt.Component child : container.getComponents())
		{
			if (type.isInstance(child)) found.add(type.cast(child));
			if (child instanceof Container) found.addAll(components((Container) child, type));
		}
		return found;
	}
}

