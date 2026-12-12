package com.escapecrystalnotify;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.OverlayDisplayType;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.escapecrystalnotify.safeguard.SafeguardSettings;
import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.mock;

/**
 * Values read every frame are kept between reads. The crystal limits are kept until the plugin clears them on a
 * change to its settings, a profile switch or its own write. The safeguard settings are read through the config
 * interface, which RuneLite keeps and clears itself. The crystal time texts are kept for one crystal state.
 */
public class KeptSettingsTest
{
	private static final SafeguardDefinition DOOM = SupportedAreas.BOSS_DOOM_OF_MOKHAIOTL.definition().getSafeguard();
	private static final AreaDefinition ARAXXOR = SupportedAreas.BOSS_ARAXXOR.definition();

	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final Map<String, String> limitsSaved = new HashMap<>();
	private final AtomicInteger limitReads = new AtomicInteger();

	@Before
	public void setUp() throws Exception
	{
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		PluginTestSupport.set(plugin, "limits", new CrystalLimits(key ->
		{
			limitReads.incrementAndGet();
			return limitsSaved.get(key);
		}, (key, value) -> limitsSaved.put(key, value.toString()), () -> limitsSaved));
	}

	@Test
	public void eachSafeguardSettingIsReadUnderItsOwnKey() throws Exception
	{
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public SafeguardAccountType doomSixHourMode() { return SafeguardAccountType.ALWAYS; }
			@Override public int doomSixHourWarningTicks() { return 1234; }
			@Override public Color doomLogoutBugHighlightColor() { return Color.MAGENTA; }
		});
		SafeguardSettings settings = PluginTestSupport.component(plugin, SafeguardSettings.class);
		assertEquals(SafeguardAccountType.ALWAYS, settings.sixHourMode(DOOM));
		assertEquals(1234, settings.sixHourWarningTicks(DOOM));
		assertEquals(Color.MAGENTA, settings.highlightColor(DOOM));
		assertEquals("Unchanged settings read as the method's default",
			new EscapeCrystalNotifyConfig() {}.doomLogoutSafeguardMode(), settings.logoutMode(DOOM));
	}

	@Test
	public void aCrystalLimitIsReadOnceUntilItChanges()
	{
		limitsSaved.put(CrystalLimits.key(ARAXXOR), "9");
		assertEquals(9, limits().get(ARAXXOR));
		assertEquals(9, limits().get(ARAXXOR));
		assertEquals(1, limitReads.get());

		limitsSaved.put(CrystalLimits.key(ARAXXOR), "11");
		change("anotherPlugin", "something");
		assertEquals("Another plugin's setting changes nothing here", 9, limits().get(ARAXXOR));
		change(EscapeCrystalNotifyConfig.GROUP, CrystalLimits.key(ARAXXOR));
		assertEquals("A limit's own change clears the kept limits", 11, limits().get(ARAXXOR));

		limits().set(ARAXXOR, 14, limitsSaved);
		assertEquals("The side panel's write is used straight away", 14, limits().get(ARAXXOR));

		limitsSaved.put(CrystalLimits.key(ARAXXOR), "20");
		change(EscapeCrystalNotifyConfig.GROUP, "displayBosses");
		assertEquals("Any other setting of the plugin clears them too", 20, limits().get(ARAXXOR));
	}

	@Test
	public void aProfileSwitchClearsTheKeptLimits() throws Exception
	{
		// The crystal monitor hands its own profile reset to the client thread.
		CrystalTestSupport.install(plugin, new CrystalMonitor(null, mock(ClientThread.class), null, (group, key) -> null, () -> CrystalMonitor.TELEPORT_LEAD_TICKS));
		limitsSaved.put(CrystalLimits.key(ARAXXOR), "9");
		assertEquals(9, limits().get(ARAXXOR));

		limitsSaved.put(CrystalLimits.key(ARAXXOR), "12");
		plugin.onProfileChanged(new ProfileChanged());
		assertEquals(12, limits().get(ARAXXOR));
	}

	@Test
	public void theTimeTextIsFormattedOncePerCrystalState() throws Exception
	{
		CrystalTestSupport.updateState(plugin, s -> s.withPlayer(true).active(true).inactivityTicks(200).expectedTicksUntilTeleport(150));
		CrystalStatusText text = PluginTestSupport.statusText(plugin);
		String first = text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.SECONDS_MMSS, "", "");
		assertEquals("1:30", first);
		assertSame("Kept for the same state", first,
			text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.SECONDS_MMSS, "", ""));
		assertEquals("Each format is kept apart", "150",
			text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.GAME_TICKS, "", ""));

		CrystalTestSupport.updateState(plugin, s -> s.expectedTicksUntilTeleport(149));
		assertEquals("1:29", text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.SECONDS_MMSS, "", ""));
		assertEquals("149", text.getItemModelDisplayText(OverlayDisplayType.REMAINING_TIME, InactivityTimeFormat.GAME_TICKS, "", ""));
	}

	private CrystalLimits limits()
	{
		try
		{
			return (CrystalLimits) PluginTestSupport.get(plugin, "limits");
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
	}

	private void change(String group, String key)
	{
		ConfigChanged event = new ConfigChanged();
		event.setGroup(group);
		event.setKey(key);
		plugin.onConfigChanged(event);
	}
}
