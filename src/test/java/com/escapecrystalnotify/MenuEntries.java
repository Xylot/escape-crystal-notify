package com.escapecrystalnotify;

import com.escapecrystalnotify.testing.Stubs;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.widgets.Widget;

/** Stand-ins for menu entries and the client's menu, for tests of the plugin's menu changes. */
final class MenuEntries
{
	private MenuEntries()
	{
	}

	/** A blank menu entry, as the client's menu creates one: no option, target or type yet. */
	static MenuEntry blank()
	{
		return entry("", null, 0, null);
	}

	/** A menu entry that remembers what it is set to; unset numbers read 0 and unset references null. */
	static MenuEntry entry(String option, MenuAction type, int identifier, Widget widget)
	{
		Map<String, Object> values = new HashMap<>();
		values.put("Option", option);
		values.put("Target", "");
		values.put("Type", type);
		values.put("Identifier", identifier);
		values.put("Widget", widget);
		return (MenuEntry) Proxy.newProxyInstance(MenuEntry.class.getClassLoader(), new Class<?>[]{MenuEntry.class}, (proxy, method, args) ->
		{
			String name = method.getName();
			if (name.equals("equals")) return proxy == args[0];
			if (name.equals("hashCode")) return System.identityHashCode(proxy);
			if (name.equals("toString")) return "entry " + values.get("Option");
			// onClick(callback) sets what the click runs and returns the entry; onClick() reads it back.
			if (name.equals("onClick"))
			{
				if (args == null || args.length == 0) return values.get("onClick");
				values.put("onClick", args[0]);
				return proxy;
			}
			if (name.startsWith("set") && args != null && args.length == 1)
			{
				values.put(name.substring(3), args[0]);
				return proxy;
			}
			if (name.startsWith("get")) return values.getOrDefault(name.substring(3), method.getReturnType() == int.class ? 0 : null);
			if (method.getReturnType() == boolean.class) return false;
			return null;
		});
	}

	static Widget widget(int id)
	{
		return Stubs.answering(Widget.class, (name, args) -> name.equals("getId") ? id : null);
	}

	/**
	 * A client whose menu is this list, the bottom entry first and the left-click one last. New entries are made
	 * where the client would make them; other calls are answered by {@code other}, or return null.
	 */
	static Client client(List<MenuEntry> menu, java.util.function.BiFunction<String, Object[], Object> other)
	{
		java.util.function.IntFunction<MenuEntry> create = index ->
		{
			MenuEntry entry = entry("", null, 0, null);
			menu.add(index < 0 ? menu.size() + 1 + index : index, entry);
			return entry;
		};
		Menu menuApi = Stubs.answering(Menu.class, (name, args) -> name.equals("createMenuEntry") ? create.apply((Integer) args[0]) : null);
		return PluginTestSupport.fakeClient((proxy, method, args) ->
		{
			switch (method.getName())
			{
				case "getMenuEntries": return menu.toArray(new MenuEntry[0]);
				case "setMenuEntries":
					MenuEntry[] entries = ((MenuEntry[]) args[0]).clone();
					menu.clear();
					menu.addAll(List.of(entries));
					return null;
				case "getMenu": return menuApi;
				// The client inserts the new entry straight away, as the menu API does.
				case "createMenuEntry": return create.apply((Integer) args[0]);
				default: return other == null ? null : other.apply(method.getName(), args);
			}
		});
	}
}
