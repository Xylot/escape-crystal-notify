package com.escapecrystalnotify.location.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.PluginTestSupport;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import org.junit.Test;
import static org.junit.Assert.*;

/** The warning shows only in a teleport-disabled region, with its setting on, for an account the plugin is on for. */
public class TeleportDisabledPanelTest
{
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final Settings config = new Settings();

	private static final class Settings implements EscapeCrystalNotifyConfig
	{
		boolean displayTeleportDisabled = true;
		boolean requireHardcore = false;

		@Override public boolean displayTeleportDisabled() { return displayTeleportDisabled; }
		@Override public boolean requireHardcoreAccountType() { return requireHardcore; }
	}

	@Test
	public void theWarningFollowsItsSetting() throws Exception
	{
		PluginTestSupport.set(plugin, "config", config);
		LocationMonitor location = PluginTestSupport.location(plugin);
		TeleportDisabledPanel panel = new TeleportDisabledPanel(plugin, location, PluginTestSupport.account(plugin), config);
		assertFalse(panel.isWarningShown());
		PluginTestSupport.set(plugin, "inTeleportDisabledRegion", true);
		assertTrue(location.getState().isInTeleportDisabledRegion());
		assertTrue(panel.isWarningShown());
		config.displayTeleportDisabled = false;
		assertFalse(panel.isWarningShown());
	}

	@Test
	public void aNonHardcoreAccountDoesNotSeeItWithHardcoreOnlyOn() throws Exception
	{
		PluginTestSupport.set(plugin, "config", config);
		LocationMonitor location = PluginTestSupport.location(plugin);
		TeleportDisabledPanel panel = new TeleportDisabledPanel(plugin, location, PluginTestSupport.account(plugin), config);
		PluginTestSupport.set(plugin, "inTeleportDisabledRegion", true);
		PluginTestSupport.set(plugin, "accountType", HardcoreType.NON_HARDCORE);
		assertTrue(panel.isWarningShown());
		config.requireHardcore = true;
		assertFalse(panel.isWarningShown());
		PluginTestSupport.set(plugin, "accountType", HardcoreType.STANDARD_HARDCORE);
		assertTrue(panel.isWarningShown());
	}
}
