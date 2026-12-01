package com.escapecrystalnotify;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import java.util.ArrayList;
import java.util.List;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.widgets.InterfaceID;
import org.junit.Test;
import static com.escapecrystalnotify.MenuEntries.entry;
import static com.escapecrystalnotify.MenuEntries.widget;
import static org.junit.Assert.*;

/**
 * While logout is blocked, a left-click Logout or world switcher entry is moved below Cancel, so logging out
 * takes a right-click. Nothing else in the menu moves, and nothing moves while logout is allowed.
 */
public class LogoutMenuTest
{
	private static final int LEVIATHAN_FIGHT_REGION = 8291;
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final List<MenuEntry> menu = new ArrayList<>();
	private SafeguardAccountType mode = SafeguardAccountType.ALWAYS;

	public LogoutMenuTest() throws Exception
	{
		CrystalTestSupport.installDefault(plugin);
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override
			public SafeguardAccountType leviathanLogoutSafeguardMode()
			{
				return mode;
			}
		});
		PluginTestSupport.set(plugin, "developerMode", false);
		PluginTestSupport.set(plugin, "client", MenuEntries.client(menu, null));
		PluginTestSupport.set(plugin, "currentRegionId", LEVIATHAN_FIGHT_REGION);
	}

	@Test
	public void aLeftClickLogoutSwapsWithTheBottomEntry()
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry walk = entry("Walk here", MenuAction.WALK, 0, null);
		MenuEntry logout = entry("Logout", MenuAction.CC_OP, 0, null);
		sort(cancel, walk, logout);
		assertEquals(List.of(logout, walk, cancel), menu);
	}

	@Test
	public void aLogoutAloneGetsACancelAbove()
	{
		MenuEntry logout = entry("Logout", MenuAction.CC_OP, 0, null);
		sort(logout);
		assertEquals(2, menu.size());
		assertEquals("A Cancel entry is put at the bottom", MenuAction.CANCEL, menu.get(0).getType());
		assertSame(logout, menu.get(1));
	}

	@Test
	public void aWorldSwitcherEntryIsMovedButASwitchElsewhereIsNot()
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry world = entry("Switch", MenuAction.CC_OP, 0, widget((InterfaceID.WORLD_SWITCHER << 16) | 18));
		sort(cancel, world);
		assertEquals(List.of(world, cancel), menu);

		MenuEntry other = entry("Switch", MenuAction.CC_OP, 0, widget((InterfaceID.WORLD_SWITCHER + 1) << 16));
		sort(cancel, other);
		assertEquals(List.of(cancel, other), menu);
	}

	/** A "Switch" option on an object or NPC has no widget; it stays where it is. */
	@Test
	public void aSwitchOptionWithoutAWidgetStays()
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry onObject = entry("Switch", MenuAction.GAME_OBJECT_FIRST_OPTION, 1234, null);
		sort(cancel, onObject);
		assertEquals(List.of(cancel, onObject), menu);
	}

	@Test
	public void otherLeftClickEntriesStay()
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry logoutBelow = entry("Logout", MenuAction.CC_OP, 0, null);
		MenuEntry walk = entry("Walk here", MenuAction.WALK, 0, null);
		sort(cancel, logoutBelow, walk);
		assertEquals(List.of(cancel, logoutBelow, walk), menu);
		sort();
		assertEquals("An empty menu stays empty", List.of(), menu);
	}

	@Test
	public void nothingMovesWhileLogoutIsAllowed() throws Exception
	{
		MenuEntry cancel = entry("Cancel", MenuAction.CANCEL, 0, null);
		MenuEntry logout = entry("Logout", MenuAction.CC_OP, 0, null);
		mode = SafeguardAccountType.DISABLED;
		sort(cancel, logout);
		assertEquals(List.of(cancel, logout), menu);

		mode = SafeguardAccountType.ALWAYS;
		PluginTestSupport.set(plugin, "currentRegionId", 1234);
		sort(cancel, logout);
		assertEquals("Outside the fight", List.of(cancel, logout), menu);
	}

	private void sort(MenuEntry... entries)
	{
		menu.clear();
		menu.addAll(List.of(entries));
		plugin.onPostMenuSort(new PostMenuSort());
	}
}
