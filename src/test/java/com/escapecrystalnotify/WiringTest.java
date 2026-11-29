package com.escapecrystalnotify;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.name.Names;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Builds the plugin through Guice, as RuneLite does, and checks that every part of the plugin shares one
 * instance of each monitor. A missing {@code @Singleton} would otherwise split state between two copies.
 */
public class WiringTest
{
	@Test
	public void everyComponentIsSharedAcrossThePlugin() throws Exception
	{
		Injector injector = Guice.createInjector(new AbstractModule()
		{
			@Override
			protected void configure()
			{
				bind(Client.class).toInstance((Client) Proxy.newProxyInstance(Client.class.getClassLoader(),
					new Class<?>[]{Client.class}, (p, m, a) -> null));
				bind(EscapeCrystalNotifyConfig.class).toInstance(new EscapeCrystalNotifyConfig() {});
				bind(boolean.class).annotatedWith(Names.named("developerMode")).toInstance(true);
				for (Class<?> service : new Class<?>[]{Notifier.class, ClientThread.class, ConfigManager.class, EventBus.class,
					KeyManager.class, ClientToolbar.class, OverlayManager.class, ItemManager.class, InfoBoxManager.class,
					ChatboxPanelManager.class, ModelOutlineRenderer.class})
				{
					bindUnconstructed(service);
				}
			}

			private <T> void bindUnconstructed(Class<T> type)
			{
				bind(type).toInstance(type.cast(allocate(type)));
			}
		});

		EscapeCrystalNotifyPlugin plugin = injector.getInstance(EscapeCrystalNotifyPlugin.class);

		Map<Class<?>, Object> seen = new HashMap<>();
		Set<Object> visited = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
		Deque<Object> queue = new ArrayDeque<>();
		queue.add(plugin);
		while (!queue.isEmpty())
		{
			Object owner = queue.remove();
			if (!visited.add(owner)) continue;
			for (Class<?> c = owner.getClass(); c != null && c.getName().startsWith("com.escapecrystalnotify"); c = c.getSuperclass())
			{
				for (Field field : c.getDeclaredFields())
				{
					if (Modifier.isStatic(field.getModifiers())) continue;
					field.setAccessible(true);
					Object value = field.get(owner);
					if (value == null || !value.getClass().getName().startsWith("com.escapecrystalnotify")) continue;
					if (value.getClass().isEnum() || value.getClass().isAnonymousClass()) continue;
					Object previous = seen.putIfAbsent(value.getClass(), value);
					assertSame(c.getSimpleName() + "." + field.getName() + " has its own " + value.getClass().getSimpleName(),
						previous == null ? value : previous, value);
					queue.add(value);
				}
			}
		}
		assertTrue("Expected the monitors to be reachable from the plugin, saw " + seen.keySet(), seen.size() > 20);
	}

	private static Object allocate(Class<?> type)
	{
		try
		{
			Field field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
			field.setAccessible(true);
			Object unsafe = field.get(null);
			return unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, type);
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
	}
}
