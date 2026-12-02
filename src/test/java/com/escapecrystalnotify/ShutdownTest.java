package com.escapecrystalnotify;

import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.entrances.EntranceTarget;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.entrances.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.entrances.overlays.EntranceOverlay;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.name.Names;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.coords.WorldPoint;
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
import org.mockito.InOrder;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Stopping the plugin. RuneLite stops plugins off the client thread, while the overlays and the game tick walk the
 * entrance lists on it, so the lists are only cleared on the client thread, after the overlays are gone.
 */
public class ShutdownTest
{
	private final List<Runnable> clientThreadTasks = new ArrayList<>();
	private final OverlayManager overlayManager = mock(OverlayManager.class);

	@Test
	public void theEntranceListsAreClearedOnTheClientThreadAfterTheOverlaysAreRemoved() throws Exception
	{
		Injector injector = injector();
		EscapeCrystalNotifyPlugin plugin = injector.getInstance(EscapeCrystalNotifyPlugin.class);
		EntranceMonitor entrance = injector.getInstance(EntranceMonitor.class);
		LocatedEntrance located = inferno();
		entrance.getPossibleEntrances().add(located);
		entrance.getValidEntrances().add(located);

		plugin.shutDown();

		assertEquals("Still there until the client thread runs", List.of(located), entrance.getValidEntrances());
		assertEquals(List.of(located), entrance.getPossibleEntrances());
		InOrder order = inOrder(overlayManager);
		java.lang.reflect.Field overlay = EscapeCrystalNotifyPlugin.class.getDeclaredField("entranceOverlay");
		overlay.setAccessible(true);
		order.verify(overlayManager).remove((EntranceOverlay) overlay.get(plugin));

		clientThreadTasks.forEach(Runnable::run);
		assertTrue(entrance.getValidEntrances().isEmpty());
		assertTrue(entrance.getPossibleEntrances().isEmpty());
	}

	private Injector injector()
	{
		ClientThread clientThread = mock(ClientThread.class);
		doAnswer(call -> clientThreadTasks.add(call.getArgument(0))).when(clientThread).invoke(any(Runnable.class));
		return Guice.createInjector(new AbstractModule()
		{
			@Override
			protected void configure()
			{
				bind(Client.class).toInstance((Client) Proxy.newProxyInstance(Client.class.getClassLoader(),
					new Class<?>[]{Client.class}, (p, m, a) -> null));
				bind(EscapeCrystalNotifyConfig.class).toInstance(new EscapeCrystalNotifyConfig() {});
				bind(boolean.class).annotatedWith(Names.named("developerMode")).toInstance(false);
				bind(ClientThread.class).toInstance(clientThread);
				bind(OverlayManager.class).toInstance(overlayManager);
				bind(Notifier.class).toInstance(mock(Notifier.class));
				bind(ConfigManager.class).toInstance(mock(ConfigManager.class));
				bind(EventBus.class).toInstance(mock(EventBus.class));
				bind(KeyManager.class).toInstance(mock(KeyManager.class));
				bind(ClientToolbar.class).toInstance(mock(ClientToolbar.class));
				bind(ItemManager.class).toInstance(mock(ItemManager.class));
				bind(InfoBoxManager.class).toInstance(mock(InfoBoxManager.class));
				bind(ChatboxPanelManager.class).toInstance(mock(ChatboxPanelManager.class));
				bind(ModelOutlineRenderer.class).toInstance(mock(ModelOutlineRenderer.class));
			}
		});
	}

	private static LocatedEntrance inferno()
	{
		EntranceDefinition definition = SupportedAreas.BOSS_INFERNO.definition().getRegionEntrance();
		WorldPoint at = new WorldPoint(2495, 5110, 0);
		GameObject object = (GameObject) Proxy.newProxyInstance(GameObject.class.getClassLoader(),
			new Class<?>[]{GameObject.class}, (proxy, method, args) -> null);
		return new LocatedEntrance(new EntranceTarget(object), definition, at, definition.getEntranceIds()[0]);
	}
}
