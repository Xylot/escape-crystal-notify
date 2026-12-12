package com.escapecrystalnotify.crystal.overlays;

import com.escapecrystalnotify.CrystalTestSupport;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.OverlayDisplayType;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.PluginTestSupport;
import java.awt.Color;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

/** The info box tooltip, the text shown for the crystal's setting, and the colour when the crystal is missing. */
public class CrystalStatusTextTest
{
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final EscapeCrystalNotifyConfig config = new EscapeCrystalNotifyConfig() {};
	private final CrystalStatusText text;

	public CrystalStatusTextTest() throws Exception
	{
		PluginTestSupport.set(plugin, "config", config);
		text = PluginTestSupport.statusText(plugin);
		// Set to 100 ticks, which is 60 seconds.
		CrystalTestSupport.updateState(plugin, s -> s.withPlayer(true).active(true).inactivityTicks(100)
			.expectedTicksUntilTeleport(50));
	}

	@Test
	public void theTooltipSaysWhetherTheCrystalIsOnAndWhatItIsSetTo() throws Exception
	{
		assertEquals("Status: ACTIVE (set to 60 seconds / 100 ticks)", text.getInfoBoxTooltip());

		CrystalTestSupport.updateState(plugin, s -> s.active(false));
		assertEquals("Status: DISABLED (set to 60 seconds / 100 ticks)", text.getInfoBoxTooltip());

		CrystalTestSupport.updateState(plugin, s -> s.withPlayer(false));
		assertEquals("Without the crystal its setting is not shown", "Status: MISSING", text.getInfoBoxTooltip());
	}

	@Test
	public void aMissingCrystalShowsTheMissingTextInRedWhateverTheDisplay() throws Exception
	{
		CrystalTestSupport.updateState(plugin, s -> s.withPlayer(false));
		for (OverlayDisplayType display : OverlayDisplayType.values())
		{
			for (InactivityTimeFormat format : InactivityTimeFormat.values())
			{
				assertEquals(display + ", " + format, config.infoBoxMissingCrystalText(),
					text.getItemModelDisplayText(display, format, "Tele", "●"));
			}
			assertEquals(display.name(), Color.RED, text.getItemModelDisplayTextColor(display));
		}
	}

	@Test
	public void theSettingIsShownInEachTimeFormat() throws Exception
	{
		assertEquals("100t", text.getItemModelDisplayText(OverlayDisplayType.CURRENT_SETTING, InactivityTimeFormat.GAME_TICKS, "Tele", "●"));
		assertEquals("60s", text.getItemModelDisplayText(OverlayDisplayType.CURRENT_SETTING, InactivityTimeFormat.SECONDS, "Tele", "●"));
		assertEquals("1:00", text.getItemModelDisplayText(OverlayDisplayType.CURRENT_SETTING, InactivityTimeFormat.SECONDS_MMSS, "Tele", "●"));

		// Switched off, the time-left display shows the setting instead.
		CrystalTestSupport.updateState(plugin, s -> s.active(false));
		assertEquals("100t", text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.GAME_TICKS, "Tele", "●"));

		// A new state is formatted afresh, not read from the texts kept for the last one.
		CrystalTestSupport.updateState(plugin, s -> s.inactivityTicks(200));
		assertEquals("200t", text.getItemModelDisplayText(OverlayDisplayType.CURRENT_SETTING, InactivityTimeFormat.GAME_TICKS, "Tele", "●"));
	}

	@Test
	public void aNegativeSettingShowsAsZeroInMinutesAndSeconds() throws Exception
	{
		CrystalTestSupport.updateState(plugin, s -> s.inactivityTicks(-5));
		assertEquals("0:00", text.getItemModelDisplayText(OverlayDisplayType.CURRENT_SETTING, InactivityTimeFormat.SECONDS_MMSS, "Tele", "●"));
	}

	@Test
	public void theLongestCountdownIsTheSettingInTheCountdownsFormat() throws Exception
	{
		// Set to 100 ticks: 60 s.
		assertEquals("100", text.getLongestRemainingText(InactivityTimeFormat.GAME_TICKS));
		assertEquals("60s", text.getLongestRemainingText(InactivityTimeFormat.SECONDS));
		assertEquals("1:00", text.getLongestRemainingText(InactivityTimeFormat.SECONDS_MMSS));
		CrystalTestSupport.updateState(plugin, s -> s.inactivityTicks(-5));
		assertEquals("0", text.getLongestRemainingText(InactivityTimeFormat.GAME_TICKS));
	}
}
