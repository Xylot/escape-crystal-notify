package com.escapecrystalnotify;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.WidgetLayer;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.WidgetPriority;
import com.escapecrystalnotify.crystal.overlays.widget.ActiveCrystalOverlay;
import com.escapecrystalnotify.crystal.overlays.widget.InactiveCrystalOverlay;
import java.lang.reflect.Constructor;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.InOrder;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The widgets' priority and layer settings. RuneLite sorts an overlay only as it is registered, so a widget that is
 * registered is taken out and put back to take its new place.
 */
public class WidgetOrderTest
{
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final OverlayManager overlayManager = mock(OverlayManager.class);
	private WidgetPriority activePriority = WidgetPriority.NORMAL;
	private WidgetLayer activeLayer = WidgetLayer.ALWAYS_ON_TOP;
	private WidgetPriority inactivePriority = WidgetPriority.LOW;
	private WidgetLayer inactiveLayer = WidgetLayer.ABOVE_SCENE;
	private final EscapeCrystalNotifyConfig config = new EscapeCrystalNotifyConfig()
	{
		@Override public WidgetPriority activeWidgetPriority() { return activePriority; }
		@Override public WidgetLayer activeWidgetLayer() { return activeLayer; }
		@Override public WidgetPriority inactiveWidgetPriority() { return inactivePriority; }
		@Override public WidgetLayer inactiveWidgetLayer() { return inactiveLayer; }
	};
	private final ActiveCrystalOverlay active;
	private final InactiveCrystalOverlay inactive;

	public WidgetOrderTest() throws Exception
	{
		PluginTestSupport.set(plugin, "config", config);
		PluginTestSupport.set(plugin, "overlayManager", overlayManager);
		active = build(ActiveCrystalOverlay.class);
		inactive = build(InactiveCrystalOverlay.class);
		PluginTestSupport.set(plugin, "activeOverlay", active);
		PluginTestSupport.set(plugin, "inactiveOverlay", inactive);
	}

	@Test
	public void aRegisteredWidgetIsPutBackInItsNewPlace()
	{
		when(overlayManager.remove(active)).thenReturn(true);
		activePriority = WidgetPriority.HIGHEST;
		activeLayer = WidgetLayer.UNDER_WIDGETS;
		changeSettings();

		assertEquals(Overlay.PRIORITY_HIGHEST, active.getPriority(), 0);
		assertEquals(OverlayLayer.UNDER_WIDGETS, active.getLayer());
		InOrder order = inOrder(overlayManager);
		order.verify(overlayManager).remove(active);
		order.verify(overlayManager).add(active);
		verify(overlayManager, never()).remove(inactive);
	}

	@Test
	public void theInactiveWidgetFollowsItsOwnSettings()
	{
		when(overlayManager.remove(inactive)).thenReturn(true);
		inactivePriority = WidgetPriority.HIGH;
		inactiveLayer = WidgetLayer.ABOVE_WIDGETS;
		changeSettings();

		assertEquals(Overlay.PRIORITY_HIGH, inactive.getPriority(), 0);
		assertEquals(OverlayLayer.ABOVE_WIDGETS, inactive.getLayer());
		verify(overlayManager).add(inactive);
		verify(overlayManager, never()).remove(active);
	}

	@Test
	public void aWidgetThatIsNotRegisteredStaysOut()
	{
		// Removing reports false while the plugin is switched off.
		activePriority = WidgetPriority.LOW;
		changeSettings();

		assertEquals(Overlay.PRIORITY_LOW, active.getPriority(), 0);
		verify(overlayManager).remove(active);
		verify(overlayManager, never()).add(any());
	}

	@Test
	public void unchangedSettingsLeaveTheWidgetsAlone()
	{
		changeSettings();
		verify(overlayManager, never()).remove(any());
		verify(overlayManager, never()).add(any());
	}

	private void changeSettings()
	{
		ConfigChanged event = new ConfigChanged();
		event.setGroup(EscapeCrystalNotifyConfig.GROUP);
		event.setKey("activeWidgetPriority");
		plugin.onConfigChanged(event);
	}

	/** Builds a widget the way Guice would, with the settings and nothing else it only needs for drawing. */
	private <T> T build(Class<T> type) throws ReflectiveOperationException
	{
		Constructor<?> constructor = type.getDeclaredConstructors()[0];
		constructor.setAccessible(true);
		Object[] args = new Object[constructor.getParameterCount()];
		for (int i = 0; i < args.length; i++)
		{
			if (constructor.getParameterTypes()[i] == EscapeCrystalNotifyConfig.class) args[i] = config;
		}
		return type.cast(constructor.newInstance(args));
	}
}
