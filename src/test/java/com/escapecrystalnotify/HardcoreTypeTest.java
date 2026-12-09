package com.escapecrystalnotify;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.areas.Places;
import com.escapecrystalnotify.location.monitors.LocationState;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.runelite.api.Player;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static com.escapecrystalnotify.PluginTestSupport.get;
import static com.escapecrystalnotify.PluginTestSupport.set;
import static org.junit.Assert.*;

public class HardcoreTypeTest
{
	private static final SafeguardDefinition LEVIATHAN = SupportedAreas.BOSS_THE_LEVIATHAN.definition().getSafeguard();
	private static final SafeguardDefinition DOOM = SupportedAreas.BOSS_DOOM_OF_MOKHAIOTL.definition().getSafeguard();
	/** The supported areas and a made-up one of the AREA type, which the supported areas do not have yet. */
	private static final AreaTable TABLE = Places.supportedWithMadeUpArea();
	@Test
	public void hardcoreMainUsesGroupHardcorePolicyWithoutReadingAccountVarbit() throws Exception
	{
		Fixture main = new Fixture();
		main.worlds.add(WorldType.HARDCORE_MAIN);
		main.worlds.add(WorldType.MEMBERS);
		main.rejectAccountVarbit = true;
		main.refresh();

		Fixture group = new Fixture();
		group.accountVarbit = 5;
		group.refresh();

		assertEquals(HardcoreType.HARDCORE_MAIN, PluginTestSupport.account(main.plugin).getAccountType());
		assertTrue(PluginTestSupport.account(main.plugin).isHardcoreAccountType());
		assertTrue(PluginTestSupport.account(main.plugin).isAccountTypeEnabled());
		assertEquals(policies(group.plugin), policies(main.plugin));
		assertFalse("Inferno remains dangerous on Hardcore Main", safeAt(main.plugin, 9043, 0));
	}

	@Test
	public void worldChangesRecomputeAccountAndRegionPolicies() throws Exception
	{
		Fixture f = new Fixture();
		for (int varbit : new int[]{0, 3, 5})
		{
			f.accountVarbit = varbit;
			f.worlds.add(WorldType.HARDCORE_MAIN);
			f.refresh();
			assertEquals(HardcoreType.HARDCORE_MAIN, PluginTestSupport.account(f.plugin).getAccountType());
			assertTrue(PluginTestSupport.account(f.plugin).isHardcoreAccountType());
			assertFalse(safeAt(f.plugin, 9043, 0));

			f.worlds.clear();
			f.refresh();
			HardcoreType expected = varbit == 3
				? HardcoreType.STANDARD_HARDCORE
				: varbit == 5 ? HardcoreType.GROUP_HARDCORE
				: HardcoreType.NON_HARDCORE;
			assertEquals(expected, PluginTestSupport.account(f.plugin).getAccountType());
			assertEquals(varbit != 0, PluginTestSupport.account(f.plugin).isHardcoreAccountType());
			assertEquals(varbit != 5, safeAt(f.plugin, 9043, 0));
		}
	}

	@Test
	public void developerOverrideStillTakesPrecedenceOnHardcoreMainWorlds() throws Exception
	{
		Fixture f = new Fixture();
		f.worlds.add(WorldType.HARDCORE_MAIN);
		set(f.plugin, "developerMode", true);
		set(f.plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public TestingAccountType testingAccountTypeOverride()
			{
				return TestingAccountType.NON_HARDCORE;
			}
		});
		f.refresh();
		assertEquals(HardcoreType.NON_HARDCORE, PluginTestSupport.account(f.plugin).getAccountType());
		assertFalse(PluginTestSupport.account(f.plugin).isHardcoreAccountType());
	}

	@Test
	public void hardcoreMainTestingOverrideAppliesSamePolicyOnOrdinaryWorlds() throws Exception
	{
		Fixture f = new Fixture();
		f.rejectAccountVarbit = true;
		set(f.plugin, "developerMode", true);
		set(f.plugin, "config", new EscapeCrystalNotifyConfig()
		{
			@Override public TestingAccountType testingAccountTypeOverride()
			{
				return TestingAccountType.HARDCORE_MAIN;
			}
		});
		f.refresh();
		assertEquals(HardcoreType.HARDCORE_MAIN, PluginTestSupport.account(f.plugin).getAccountType());
		assertTrue(PluginTestSupport.account(f.plugin).isHardcoreAccountType());
		assertTrue(PluginTestSupport.account(f.plugin).isAccountTypeEnabled());
		assertFalse(safeAt(f.plugin, 9043, 0));
		Fixture group = new Fixture();
		group.accountVarbit = 5;
		group.refresh();
		assertEquals(policies(group.plugin), policies(f.plugin));
	}

	@Test
	public void regionPoliciesMatchAcrossAllFilterCombinations() throws Exception
	{
		Fixture main = new Fixture();
		main.worlds.add(WorldType.HARDCORE_MAIN);
		main.refresh();
		Fixture group = new Fixture();
		group.accountVarbit = 5;
		group.refresh();
		for (int mask = 0; mask < 512; mask++)
		{
			final int options = mask;
			EscapeCrystalNotifyConfig config = new EscapeCrystalNotifyConfig()
			{
				@Override public boolean displayBosses() { return (options & 1) != 0; }
				@Override public boolean displayRaids() { return (options & 2) != 0; }
				@Override public boolean displayDungeons() { return (options & 4) != 0; }
				@Override public boolean displayMinigames() { return (options & 8) != 0; }
				@Override public boolean displayTeleportDisabled() { return (options & 16) != 0; }
				@Override public boolean excludeSafeForRegularHardcoreRegions() { return (options & 32) != 0; }
				@Override public boolean excludeZulrahWithEliteDiary() { return (options & 64) != 0; }
				@Override public String includeRegionIds() { return (options & 128) != 0 ? "9043,13107,12345" : ""; }
				@Override public String excludeRegionIds() { return (options & 128) != 0 ? "9043,12582" : ""; }
				@Override public boolean displayAreas() { return (options & 256) != 0; }
			};
			for (Fixture f : new Fixture[]{main, group})
			{
				set(f.plugin, "config", config);
				f.plugin.onConfigChanged(null);
				assertEquals("options=" + mask + ", made-up area warns", (options & 256) != 0,
					warnsAt(f.plugin, Places.MADE_UP_AREA_REGION));
			}
			assertEquals("options=" + mask, policies(group.plugin), policies(main.plugin));
		}
	}

	@Test
	public void notificationDecisionsMatchAcrossCrystalAndLocationStates() throws Exception
	{
		Fixture main = new Fixture();
		main.worlds.add(WorldType.HARDCORE_MAIN);
		main.refresh();
		Fixture group = new Fixture();
		group.accountVarbit = 5;
		group.refresh();
		String[] inputs = {"inWarningRegion", "watching", "escapeCrystalWithPlayer",
			"escapeCrystalActive", "escapeCrystalLeftClickTeleportEnabled", "inTimeRemainingThreshold"};
		String[] outputs = {"notifyMissing", "notifyInactive", "notifyTimeRemainingThreshold",
			"notifyNonLeftClickTeleport", "inTimeRemainingThreshold"};
		for (int mask = 0; mask < 256; mask++)
		{
			final int options = mask;
			for (Fixture f : new Fixture[]{main, group})
			{
				set(f.plugin, "config", new EscapeCrystalNotifyConfig()
				{
					@Override public boolean requireHardcoreAccountType() { return (options & 64) != 0; }
				});
				for (int i = 0; i < inputs.length; i++) CrystalTestSupport.set(f.plugin, inputs[i], (mask & (1 << i)) != 0);
				for (String flag : new String[]{"notifyMissing", "notifyInactive", "notifyTimeRemainingThreshold",
					"notifyNonLeftClickTeleport"}) set(f.plugin, flag, false);
				set(f.plugin, "timeRemainingThresholdTicks", 10);
				CrystalTestSupport.set(f.plugin, "expectedTicksUntilTeleport", (mask & 128) != 0 ? 5 : 20);
				PluginTestSupport.component(f.plugin, com.escapecrystalnotify.notification.NotificationMonitor.class).update();
			}
			for (String output : outputs)
			{
				assertEquals("state=" + mask + ", " + output, get(group.plugin, output), get(main.plugin, output));
			}
			assertEquals(PluginTestSupport.account(group.plugin).isAccountTypeEnabled(), PluginTestSupport.account(main.plugin).isAccountTypeEnabled());
		}
	}

	@Test
	public void everySafeguardModeTreatsBothAsHardcore() throws Exception
	{
		for (HardcoreType account : new HardcoreType[]{
			HardcoreType.GROUP_HARDCORE, HardcoreType.HARDCORE_MAIN}) {
			Fixture f = new Fixture();
			f.accountVarbit = 5;
			if (account == HardcoreType.HARDCORE_MAIN) f.worlds.add(WorldType.HARDCORE_MAIN);
			f.refresh();
			for (EscapeCrystalNotifyConfig.SafeguardAccountType mode : EscapeCrystalNotifyConfig.SafeguardAccountType.values())
			{
				set(f.plugin, "config", new EscapeCrystalNotifyConfig()
				{
					@Override public SafeguardAccountType leviathanLogoutSafeguardMode() { return mode; }
					@Override public SafeguardAccountType doomLogoutSafeguardMode() { return mode; }
					@Override public SafeguardAccountType leviathanSixHourMode() { return mode; }
					@Override public SafeguardAccountType doomSixHourMode() { return mode; }
				});
				boolean expected = mode != EscapeCrystalNotifyConfig.SafeguardAccountType.DISABLED;
				assertEquals(expected, PluginTestSupport.safeguard(f.plugin).isSafeguardEnabled(LEVIATHAN));
				assertEquals(expected, PluginTestSupport.safeguard(f.plugin).isSafeguardEnabled(DOOM));
				assertEquals(expected, PluginTestSupport.safeguard(f.plugin).isSixHourWarningEnabled(LEVIATHAN));
				assertEquals(expected, PluginTestSupport.safeguard(f.plugin).isSixHourWarningEnabled(DOOM));
			}
		}
	}

	private static Object invoke(EscapeCrystalNotifyPlugin target, String name) throws Exception
	{
		return PluginTestSupport.invoke(target, name);
	}

	private static class Fixture
	{
		final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		final EnumSet<WorldType> worlds = EnumSet.noneOf(WorldType.class);
		int accountVarbit;
		boolean rejectAccountVarbit;

		Fixture() throws Exception
		{
			set(plugin, "config", new EscapeCrystalNotifyConfig() {});
			PluginTestSupport.useTable(plugin, TABLE);
			Player player = answering(Player.class, (name, a) -> name.equals("getHealthScale") ? -1 : null);
			set(plugin, "client", PluginTestSupport.fakeClient((p, m, a) ->
			{
					switch (m.getName())
					{
						case "getLocalPlayer": return player;
						case "getWorldType": return worlds;
						case "getVarbitValue":
							if ((int) a[0] == VarbitID.IRONMAN)
						{
								if (rejectAccountVarbit) fail("Hardcore Main must not read the account type varbit");
								return accountVarbit;
							}
							return 0;
						default: return null;
					}
				}));
			plugin.onConfigChanged(null);
		}

		void refresh() throws Exception
		{
			PluginTestSupport.invoke(plugin, "updateAccount");
		}
	}

	/** True where the middle of this region, on the ground floor, warns for the plugin's account. */
	private static boolean warnsAt(EscapeCrystalNotifyPlugin plugin, int region)
	{
		return PluginTestSupport.location(plugin).stateAt(Places.centre(region), 0).isInWarningRegion();
	}

	/** True where the middle of this region, on this floor, is safe for the plugin's account. */
	private static boolean safeAt(EscapeCrystalNotifyPlugin plugin, int region, int plane)
	{
		WorldPoint centre = Places.centre(region);
		return PluginTestSupport.location(plugin).stateAt(new WorldPoint(centre.getX(), centre.getY(), plane), 0).isInSafeRegion();
	}

	/** Whether each floor of the middle of every region in {@link #TABLE} warns, is safe or warns at its entrance. */
	private static List<String> policies(EscapeCrystalNotifyPlugin plugin)
	{
		List<String> policies = new ArrayList<>();
		for (int region : new TreeSet<>(TABLE.getDefinitions().stream()
			.flatMap(area -> area.getRegionIdSet().stream()).collect(Collectors.toSet())))
		{
			for (int plane = 0; plane < 4; plane++)
			{
				WorldPoint centre = Places.centre(region);
				LocationState state = PluginTestSupport.location(plugin).stateAt(new WorldPoint(centre.getX(), centre.getY(), plane), 0);
				policies.add(region + "/" + plane + ": warning=" + state.isInWarningRegion() + " safe=" + state.isInSafeRegion()
					+ " entrance=" + state.isInEntranceRegion());
			}
		}
		return policies;
	}
}
