package com.escapecrystalnotify;

import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.entrance.EntranceDefinition;
import com.escapecrystalnotify.entrance.EntranceTarget;
import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.entrance.thresholds.WarningThresholds;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.UnaryOperator;
import net.runelite.api.GameObject;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.gameval.ObjectID;
import org.junit.Test;
import static com.escapecrystalnotify.MenuEntries.entry;
import static org.junit.Assert.*;

/**
 * The warning put above a valid entrance's left-click option, and the "Set crystal maximum" right-click option.
 * The rest of the menu is kept, in order, under the warning.
 */
public class EnterWarningMenuTest
{
	private static final int INFERNO = ObjectID.INFERNO_ENTRANCE;
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final List<MenuEntry> menu = new ArrayList<>();
	private final EnumSet<WorldType> worldTypes = EnumSet.of(WorldType.MEMBERS);
	private final Settings settings = new Settings();

	private static final class Settings implements EscapeCrystalNotifyConfig
	{
		boolean deprioritize = true;
		boolean setMaximumOption = true;

		@Override public boolean deprioritizeEntranceEnterOption() { return deprioritize; }
		@Override public boolean showSetCrystalMaximumOption() { return setMaximumOption; }
		@Override public String deprioritizedMenuText() { return "Crystal off"; }
	}

	public EnterWarningMenuTest() throws Exception
	{
		CrystalTestSupport.installDefault(plugin);
		PluginTestSupport.set(plugin, "config", settings);
		PluginTestSupport.set(plugin, "developerMode", false);
		PluginTestSupport.set(plugin, "hardcoreAccountType", true);
		PluginTestSupport.set(plugin, "atNotifyRegionId", true);
		PluginTestSupport.set(plugin, "thresholds", new WarningThresholds(key -> null, (key, value) -> { }, () -> null));
		PluginTestSupport.set(plugin, "client", MenuEntries.client(menu,
			(name, args) -> name.equals("getWorldType") ? EnumSet.copyOf(worldTypes) : null));
		EntranceDefinition inferno = RegionDefinition.BOSS_INFERNO.getRegionEntrance();
		WorldPoint at = EntranceLifecycleTest.inChunk(inferno.getChunkIds().get(0));
		PluginTestSupport.set(plugin, "currentWorldPoint", at.dx(1));
		GameObject object = EntranceLifecycleTest.target(GameObject.class, INFERNO, at);
		PluginTestSupport.entrance(plugin).getValidEntrances().add(new LocatedEntrance(new EntranceTarget(object), inferno, at, INFERNO));
		crystal(s -> s.withPlayer(true).active(false).inactivityTicks(100));
	}

	@Test
	public void aWarningGoesAboveTheEntranceAndTheMenuStaysUnderIt()
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry walk = entry("Walk here", MenuAction.WALK, 0, null);
		MenuEntry enter = entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null);
		sort(cancel, walk, enter);
		assertEquals(4, menu.size());
		assertEquals(List.of(cancel, walk, enter), menu.subList(0, 3));
		MenuEntry warning = menu.get(3);
		assertEquals(MenuAction.CANCEL, warning.getType());
		assertTrue(warning.getOption(), warning.getOption().contains("Crystal off"));
		assertEquals("", warning.getTarget());
	}

	@Test
	public void anotherLeftClickEntryGetsNoWarning()
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry other = entry("Open", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO + 1, null);
		sort(cancel, other);
		assertEquals(List.of(cancel, other), menu);
		sort();
		assertEquals("An empty menu stays empty", List.of(), menu);
	}

	@Test
	public void theWarningFollowsTheCrystal() throws Exception
	{
		crystal(s -> s.active(true).inactivityTicks(2));
		assertEquals("A low setting needs no warning", 2, sortEntrance());
		crystal(s -> s.active(true).inactivityTicks(100));
		assertEquals(3, sortEntrance());
		assertTrue(menu.get(2).getOption(), menu.get(2).getOption().contains("Crystal setting too high (60s > "));
	}

	@Test
	public void noWarningWhenItsSettingIsOffInPvpWorldsOrForOtherAccounts() throws Exception
	{
		settings.deprioritize = false;
		assertEquals(2, sortEntrance());
		settings.deprioritize = true;

		worldTypes.add(WorldType.PVP);
		assertEquals("In a PvP world", 2, sortEntrance());
		worldTypes.remove(WorldType.PVP);

		PluginTestSupport.set(plugin, "hardcoreAccountType", false);
		assertEquals("Account type off", 2, sortEntrance());
		PluginTestSupport.set(plugin, "hardcoreAccountType", true);

		PluginTestSupport.set(plugin, "atNotifyRegionId", false);
		assertEquals("Not at the entrance's location", 2, sortEntrance());
		PluginTestSupport.set(plugin, "atNotifyRegionId", true);
		assertEquals(3, sortEntrance());
	}

	@Test
	public void setCrystalMaximumIsOfferedOnceOnTheEntrance() throws Exception
	{
		open(entry("Cancel", MenuAction.CANCEL, 0, null), entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null),
			entry("Examine", MenuAction.EXAMINE_OBJECT, INFERNO, null));
		long offered = menu.stream().filter(e -> "Set crystal maximum".equals(e.getOption())).count();
		assertEquals(1, offered);
		assertEquals("Placed second from the bottom", "Set crystal maximum", menu.get(1).getOption());
		assertEquals(MenuAction.RUNELITE, menu.get(1).getType());

		open(entry("Cancel", MenuAction.CANCEL, 0, null), entry("Open", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO + 1, null));
		assertTrue("Not on another object", menu.stream().noneMatch(e -> "Set crystal maximum".equals(e.getOption())));

		settings.setMaximumOption = false;
		open(entry("Cancel", MenuAction.CANCEL, 0, null), entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null));
		assertTrue("Setting off", menu.stream().noneMatch(e -> "Set crystal maximum".equals(e.getOption())));
		settings.setMaximumOption = true;

		PluginTestSupport.set(plugin, "hardcoreAccountType", false);
		open(entry("Cancel", MenuAction.CANCEL, 0, null), entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null));
		assertTrue("Account type off", menu.stream().noneMatch(e -> "Set crystal maximum".equals(e.getOption())));
	}

	/** Hovers the entrance's left-click option and returns the menu's size afterwards. */
	private int sortEntrance()
	{
		sort(entry("Cancel", MenuAction.CANCEL, 0, null), entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null));
		return menu.size();
	}

	private void sort(MenuEntry... entries)
	{
		menu.clear();
		menu.addAll(List.of(entries));
		plugin.onPostMenuSort(new PostMenuSort());
	}

	private void open(MenuEntry... entries)
	{
		menu.clear();
		menu.addAll(List.of(entries));
		MenuOpened event = new MenuOpened();
		event.setMenuEntries(entries);
		plugin.onMenuOpened(event);
	}

	private void crystal(UnaryOperator<CrystalState.CrystalStateBuilder> change) throws ReflectiveOperationException
	{
		CrystalTestSupport.updateState(plugin, change);
	}
}
