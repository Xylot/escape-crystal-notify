package com.escapecrystalnotify;

import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.entrances.EntranceTarget;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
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
import static com.escapecrystalnotify.testing.Stubs.answering;
import static com.escapecrystalnotify.MenuEntries.entry;
import static org.junit.Assert.*;

/**
 * The warning put above a valid entrance's left-click option, and the "Set crystal limit" right-click option.
 * The rest of the menu is kept, in order, under the warning.
 */
public class EnterWarningMenuTest
{
	private static final int INFERNO = ObjectID.INFERNO_ENTRANCE;
	/** The entrance's scene tile, which the client puts in an object option's params. */
	private static final int TILE_X = 40, TILE_Y = 50;
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final List<MenuEntry> menu = new ArrayList<>();
	private final EnumSet<WorldType> worldTypes = EnumSet.of(WorldType.MEMBERS);
	private final Settings settings = new Settings();

	private static final class Settings implements EscapeCrystalNotifyConfig
	{
		boolean deprioritize = true;
		boolean setLimitOption = true;

		@Override public boolean deprioritizeEntranceEnterOption() { return deprioritize; }
		@Override public boolean showSetCrystalMaximumOption() { return setLimitOption; }
		@Override public String deprioritizedMenuText() { return "Crystal off"; }
	}

	public EnterWarningMenuTest() throws Exception
	{
		CrystalTestSupport.installDefault(plugin);
		PluginTestSupport.set(plugin, "config", settings);
		PluginTestSupport.set(plugin, "developerMode", false);
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);
		PluginTestSupport.set(plugin, "inWarningRegion", true);
		PluginTestSupport.set(plugin, "limits", new CrystalLimits(key -> null, (key, value) -> { }, () -> null));
		PluginTestSupport.set(plugin, "client", MenuEntries.client(menu,
			(name, args) -> name.equals("getWorldType") ? EnumSet.copyOf(worldTypes) : null));
		EntranceDefinition inferno = SupportedAreas.BOSS_INFERNO.definition().getEntrance();
		WorldPoint at = EntranceLifecycleTest.inChunk(inferno.getFoundInChunkIds().get(0));
		PluginTestSupport.set(plugin, "worldPoint", at.dx(1));
		GameObject object = answering(GameObject.class, (name, args) ->
			{
				switch (name)
				{
					case "getId": return INFERNO;
					case "getWorldLocation": return at;
					case "getSceneMinLocation": return new net.runelite.api.Point(TILE_X, TILE_Y);
					default: return null;
				}
			});
		PluginTestSupport.entrance(plugin).getValidEntrances().add(new LocatedEntrance(new EntranceTarget(object), inferno, at, INFERNO));
		crystal(s -> s.withPlayer(true).active(false).inactivityTicks(100));
	}

	@Test
	public void aWarningGoesAboveTheEntranceAndTheMenuStaysUnderIt()
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry walk = entry("Walk here", MenuAction.WALK, 0, null);
		MenuEntry enter = onTile(entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null));
		sort(cancel, walk, enter);
		assertEquals(4, menu.size());
		assertEquals(List.of(cancel, walk, enter), menu.subList(0, 3));
		MenuEntry warning = menu.get(3);
		assertEquals(MenuAction.CANCEL, warning.getType());
		assertTrue(warning.getOption(), warning.getOption().contains("Crystal off"));
		assertEquals("", warning.getTarget());
	}

	/** Another object in front of the entrance, as a tree can be in front of a cave, takes the left-click slot. */
	@Test
	public void aWarningGoesOnTopWhenAnotherObjectCoversTheEntrance()
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry enter = onTile(entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null));
		MenuEntry chop = entry("Chop down", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO + 1, null).setParam0(TILE_X).setParam1(TILE_Y + 1);
		sort(cancel, enter, chop);
		assertEquals(4, menu.size());
		assertEquals(List.of(cancel, enter, chop), menu.subList(0, 3));
		assertEquals(MenuAction.CANCEL, menu.get(3).getType());
		assertTrue(menu.get(3).getOption(), menu.get(3).getOption().contains("Crystal off"));
	}

	@Test
	public void anotherLeftClickEntryGetsNoWarning()
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry other = onTile(entry("Open", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO + 1, null));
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

		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.NON_HARDCORE);
		assertEquals("Account type off", 2, sortEntrance());
		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.STANDARD_HARDCORE);

		PluginTestSupport.set(plugin, "inWarningRegion", false);
		assertEquals("Not at the entrance's location", 2, sortEntrance());
		PluginTestSupport.set(plugin, "inWarningRegion", true);
		assertEquals(3, sortEntrance());
	}

	@Test
	public void setCrystalLimitIsOfferedOnceOnTheEntrance() throws Exception
	{
		open(entry("Cancel", MenuAction.CANCEL, 0, null), onTile(entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null)),
			onTile(entry("Examine", MenuAction.EXAMINE_OBJECT, INFERNO, null)));
		long offered = menu.stream().filter(e -> "Set crystal limit".equals(e.getOption())).count();
		assertEquals(1, offered);
		assertEquals("Placed second from the bottom", "Set crystal limit", menu.get(1).getOption());
		assertEquals(MenuAction.RUNELITE, menu.get(1).getType());

		open(entry("Cancel", MenuAction.CANCEL, 0, null), onTile(entry("Open", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO + 1, null)));
		assertTrue("Not on another object", menu.stream().noneMatch(e -> "Set crystal limit".equals(e.getOption())));

		settings.setLimitOption = false;
		open(entry("Cancel", MenuAction.CANCEL, 0, null), onTile(entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null)));
		assertTrue("Setting off", menu.stream().noneMatch(e -> "Set crystal limit".equals(e.getOption())));
		settings.setLimitOption = true;

		PluginTestSupport.set(plugin, "accountType", com.escapecrystalnotify.account.HardcoreType.NON_HARDCORE);
		open(entry("Cancel", MenuAction.CANCEL, 0, null), onTile(entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null)));
		assertTrue("Account type off", menu.stream().noneMatch(e -> "Set crystal limit".equals(e.getOption())));
	}

	/** The Mysterious Figure's altar is where the crystal does not work, so a limit there would do nothing. */
	@Test
	public void setCrystalLimitIsNotOfferedWhereTheCrystalDoesNotWork()
	{
		List<LocatedEntrance> valid = PluginTestSupport.entrance(plugin).getValidEntrances();
		LocatedEntrance inferno = valid.get(0);
		EntranceDefinition altar = SupportedAreas.BOSS_MYSTERIOUS_FIGURE.definition().getEntrance();
		assertTrue(altar.isEscapeCrystalDisabled());
		valid.set(0, new LocatedEntrance(inferno.getTarget(), altar, inferno.getInitialWorldPoint(), INFERNO));

		open(entry("Cancel", MenuAction.CANCEL, 0, null), onTile(entry("Search", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null)));
		assertTrue(menu.stream().noneMatch(e -> "Set crystal limit".equals(e.getOption())));
	}

	/** Puts an object option on the entrance's tile, as the client does for options on the object there. */
	private static MenuEntry onTile(MenuEntry entry)
	{
		return entry.setParam0(TILE_X).setParam1(TILE_Y);
	}

	/** An option with the entrance's ID on another tile, such as another object of the same kind nearby. */
	@Test
	public void anotherObjectWithTheEntrancesIdGetsNoWarning()
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry other = onTile(entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null)).setParam0(TILE_X + 1);
		sort(cancel, other);
		assertEquals(List.of(cancel, other), menu);
		MenuEntry item = onTile(entry("Take", MenuAction.GROUND_ITEM_THIRD_OPTION, INFERNO, null));
		sort(cancel, item);
		assertEquals("An item on the ground with the same number", List.of(cancel, item), menu);
	}

	/** Hovers the entrance's left-click option and returns the menu's size afterwards. */
	private int sortEntrance()
	{
		sort(entry("Cancel", MenuAction.CANCEL, 0, null), onTile(entry("Jump-in", MenuAction.GAME_OBJECT_FIRST_OPTION, INFERNO, null)));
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
