package com.escapecrystalnotify.location.entrances.warnings;

import com.escapecrystalnotify.CrystalTestSupport;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig.SafeguardAccountType;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.PluginTestSupport;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.entrances.EntranceTarget;
import com.escapecrystalnotify.location.entrances.LocatedEntrance;
import com.escapecrystalnotify.location.entrances.warnings.EntranceWarnings.Kind;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.GameObject;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.*;

/** The one decision the entrance overlay and the "Enter" menu warning share, in the order they rely on. */
public class EntranceWarningsTest
{
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final Map<String, String> saved = new HashMap<>();

	public EntranceWarningsTest() throws Exception
	{
		CrystalTestSupport.installDefault(plugin);
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		PluginTestSupport.set(plugin, "limits", new CrystalLimits(saved::get,
			(key, value) -> saved.put(key, value.toString()), () -> saved));
		crystal(true, 10); // 6 seconds.
	}

	@Test
	public void whereTheCrystalDoesNotWorkThatIsTheWarningWhateverItsState() throws Exception
	{
		LocatedEntrance altar = located(SupportedAreas.BOSS_MYSTERIOUS_FIGURE.definition().getEntrance());
		assertEquals(Kind.CRYSTAL_DOES_NOT_WORK, warnings().warningFor(altar).getKind());
		crystal(false, 10);
		assertEquals(Kind.CRYSTAL_DOES_NOT_WORK, warnings().warningFor(altar).getKind());
	}

	@Test
	public void anInactiveCrystalComesBeforeItsSetting() throws Exception
	{
		LocatedEntrance araxxor = located(SupportedAreas.BOSS_ARAXXOR.definition().getEntrance());
		crystal(false, 100);
		assertEquals(Kind.CRYSTAL_INACTIVE, warnings().warningFor(araxxor).getKind());
	}

	@Test
	public void aSettingAboveTheLimitWarnsWithBothNumbers() throws Exception
	{
		LocatedEntrance araxxor = located(SupportedAreas.BOSS_ARAXXOR.definition().getEntrance());
		EntranceWarnings.Warning warning = warnings().warningFor(araxxor);
		assertEquals(Kind.SETTING_TOO_HIGH, warning.getKind());
		assertEquals(6, warning.getCurrentSeconds());
		assertEquals(2, warning.getLimitSeconds());

		saved.put(CrystalLimits.key(SupportedAreas.BOSS_ARAXXOR.definition()), "6");
		PluginTestSupport.clearKeptSettings(plugin); // As the change event for the saved limit would.
		assertNull("At the limit the crystal is ready", warnings().warningFor(araxxor));
	}

	@Test
	public void anEntranceOutsideAnyBossOrRaidOnlyWarnsAboutAnInactiveCrystal() throws Exception
	{
		LocatedEntrance debug = located(EntranceDefinition.debug(123));
		assertNull(warnings().warningFor(debug));
		crystal(false, 10);
		assertEquals(Kind.CRYSTAL_INACTIVE, warnings().warningFor(debug).getKind());
	}

	/** The overlay shows one warning per entrance: any crystal warning outranks the six-hour one. */
	@Test
	public void theOverlaysWarningIsTheCrystalsBeforeTheSixHourOne() throws Exception
	{
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public SafeguardAccountType leviathanSixHourMode() { return SafeguardAccountType.ALWAYS; }
			@Override public int leviathanSixHourWarningTicks() { return 100; }
		});
		SafeguardDefinition leviathan = SupportedAreas.BOSS_THE_LEVIATHAN.definition().getSafeguard();
		PluginTestSupport.set(plugin, "chunkId", leviathan.getLobbyChunkIds().iterator().next());
		PluginTestSupport.loggedInForTicks(plugin, 100);
		LocatedEntrance entrance = located(SupportedAreas.BOSS_THE_LEVIATHAN.definition().getEntrance());
		saved.put(CrystalLimits.key(SupportedAreas.BOSS_THE_LEVIATHAN.definition()), "6");

		assertEquals("The crystal is ready", Kind.LOGOUT_BUG, warnings().topWarningFor(entrance, true).getKind());
		crystal(true, 100);
		assertEquals(Kind.SETTING_TOO_HIGH, warnings().topWarningFor(entrance, true).getKind());
		crystal(false, 10);
		assertEquals(Kind.CRYSTAL_INACTIVE, warnings().topWarningFor(entrance, true).getKind());
		assertEquals("Crystal warnings not shown", Kind.LOGOUT_BUG, warnings().topWarningFor(entrance, false).getKind());

		PluginTestSupport.set(plugin, "chunkId", 1);
		assertNull("Outside the lobby", warnings().topWarningFor(entrance, false));
	}

	private EntranceWarnings warnings()
	{
		return PluginTestSupport.warnings(plugin);
	}

	private void crystal(boolean active, int ticks) throws ReflectiveOperationException
	{
		CrystalTestSupport.updateState(plugin, s -> s.withPlayer(true).active(active).inactivityTicks(ticks));
	}

	private static LocatedEntrance located(EntranceDefinition definition)
	{
		int id = definition.getEntranceIds()[0];
		GameObject object = (GameObject) Proxy.newProxyInstance(GameObject.class.getClassLoader(),
			new Class<?>[]{GameObject.class}, (proxy, method, args) -> method.getName().equals("getId") ? id : null);
		return new LocatedEntrance(new EntranceTarget(object), definition, new WorldPoint(3200, 3200, 0), id);
	}
}
