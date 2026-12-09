package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.testing.Reflect;
import java.util.OptionalInt;
import net.runelite.client.config.Range;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class TeleportLeadOverrideTest
{
	private int override = -1;
	private boolean testingMode = true;

	private DebugMode debugMode(boolean developerMode) throws Exception
	{
		DebugMode debugMode = new DebugMode();
		Reflect.field(DebugMode.class, "config").set(debugMode, new EscapeCrystalNotifyConfig()
		{
			@Override
			public int teleportLeadTicksOverride() { return override; }

			@Override
			public boolean enableDebugMode() { return testingMode; }
		});
		Reflect.field(DebugMode.class, "developerMode").set(debugMode, developerMode);
		return debugMode;
	}

	@Test
	public void theOverrideReplacesTheLeadOnlyInDeveloperModeWithTestingOn() throws Exception
	{
		assertEquals("-1 is no override", OptionalInt.empty(), debugMode(true).teleportLeadTicksOverride());
		override = 5;
		assertEquals(OptionalInt.of(5), debugMode(true).teleportLeadTicksOverride());
		override = 0;
		assertEquals("No lead at all", OptionalInt.of(0), debugMode(true).teleportLeadTicksOverride());
		assertEquals("Not in developer mode", OptionalInt.empty(), debugMode(false).teleportLeadTicksOverride());
		testingMode = false;
		assertEquals("Testing mode off", OptionalInt.empty(), debugMode(true).teleportLeadTicksOverride());
	}

	@Test
	public void theBoxAcceptsMinusOne() throws Exception
	{
		Range range = EscapeCrystalNotifyConfig.class.getMethod("teleportLeadTicksOverride").getAnnotation(Range.class);
		assertEquals(-1, range.min());
	}
}
