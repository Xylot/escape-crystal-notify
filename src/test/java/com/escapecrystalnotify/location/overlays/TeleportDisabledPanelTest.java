package com.escapecrystalnotify.location.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.PluginTestSupport;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import org.junit.Test;
import static org.junit.Assert.*;

/** The warning shows only in a teleport-disabled region, and only with its setting on. */
public class TeleportDisabledPanelTest
{
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final Settings config = new Settings();

	private static final class Settings implements EscapeCrystalNotifyConfig
	{
		boolean displayTeleportDisabled = true;

		@Override public boolean displayTeleportDisabled() { return displayTeleportDisabled; }
	}

	@Test
	public void theWarningFollowsItsSetting() throws Exception
	{
		PluginTestSupport.set(plugin, "config", config);
		LocationMonitor location = PluginTestSupport.location(plugin);
		TeleportDisabledPanel panel = new TeleportDisabledPanel(plugin, location, config);
		assertFalse(panel.isWarningShown());
		PluginTestSupport.set(plugin, "inTeleportDisabledRegion", true);
		assertTrue(location.getState().isInTeleportDisabledRegion());
		assertTrue(panel.isWarningShown());
		config.displayTeleportDisabled = false;
		assertFalse(panel.isWarningShown());
	}
}
