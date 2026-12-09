package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.location.areas.AreaResult;
import com.escapecrystalnotify.location.areas.AreaSelection;
import com.escapecrystalnotify.location.areas.AreaType;
import com.escapecrystalnotify.location.areas.Places;
import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Each "display" setting adds exactly its own kind of region to the warning regions. Teleport-disabled areas are
 * dungeons, selected by either the dungeon or the teleport disabled setting. {@code SupportedAreas} has no area of the
 * {@code AREA} type yet, so the table here adds a made-up one.
 */
public class AreaTypeSettingsTest
{
	private static final int BOSS = 4883;          // Cerberus
	private static final int RAID = 12611;         // Theatre of Blood
	private static final int DUNGEON = 6483;       // Ancient Cavern
	private static final int MINIGAME = 10536;     // Pest Control, group hardcore only
	private static final int TELEPORT_DISABLED = 7247; // Lunar Dreams, a dungeon marked teleportDisabled()
	private static final int AREA = Places.MADE_UP_AREA_REGION;

	private final Settings settings = new Settings();
	private final SelectedRegions selectedRegions = new SelectedRegions();

	private static final class Settings implements EscapeCrystalNotifyConfig
	{
		boolean bosses = true, raids = true, dungeons = true, minigames = true, areas = true, teleportDisabled = true;

		@Override public boolean displayBosses() { return bosses; }
		@Override public boolean displayRaids() { return raids; }
		@Override public boolean displayDungeons() { return dungeons; }
		@Override public boolean displayMinigames() { return minigames; }
		@Override public boolean displayAreas() { return areas; }
		@Override public boolean displayTeleportDisabled() { return teleportDisabled; }
	}

	public AreaTypeSettingsTest() throws ReflectiveOperationException
	{
		Field config = SelectedRegions.class.getDeclaredField("config");
		config.setAccessible(true);
		config.set(selectedRegions, settings);
		Field table = SelectedRegions.class.getDeclaredField("table");
		table.setAccessible(true);
		table.set(selectedRegions, Places.supportedWithMadeUpArea());
	}

	/** The made-up area's region is one no supported area covers, so only the made-up area decides it. */
	@Test
	public void theMadeUpAreaHasARegionOfItsOwn()
	{
		AreaSelection everything = new AreaSelection(EnumSet.allOf(AreaType.class), true, HardcoreType.GROUP_HARDCORE, Set.of());
		assertEquals(AreaResult.NONE, Places.result(AREA, everything));
	}

	@Test
	public void everyTypeIsIncludedByDefault()
	{
		assertTargets(Map.of(BOSS, true, RAID, true, DUNGEON, true, MINIGAME, true, AREA, true, TELEPORT_DISABLED, true));
	}

	@Test
	public void eachSettingRemovesOnlyItsOwnType()
	{
		settings.bosses = false;
		assertTargets(Map.of(BOSS, false, RAID, true, DUNGEON, true, MINIGAME, true, AREA, true, TELEPORT_DISABLED, true));
		settings.bosses = true;
		settings.raids = false;
		assertTargets(Map.of(BOSS, true, RAID, false, DUNGEON, true, MINIGAME, true, AREA, true, TELEPORT_DISABLED, true));
		settings.raids = true;
		settings.dungeons = false;
		assertTargets(Map.of(BOSS, true, RAID, true, DUNGEON, false, MINIGAME, true, AREA, true, TELEPORT_DISABLED, true));
		settings.dungeons = true;
		settings.minigames = false;
		assertTargets(Map.of(BOSS, true, RAID, true, DUNGEON, true, MINIGAME, false, AREA, true, TELEPORT_DISABLED, true));
		settings.minigames = true;
		settings.areas = false;
		assertTargets(Map.of(BOSS, true, RAID, true, DUNGEON, true, MINIGAME, true, AREA, false, TELEPORT_DISABLED, true));
		settings.areas = true;
		settings.teleportDisabled = false;
		assertTargets(Map.of(BOSS, true, RAID, true, DUNGEON, true, MINIGAME, true, AREA, true, TELEPORT_DISABLED, true));
	}

	@Test
	public void eitherTheDungeonOrTheTeleportDisabledSettingSelectsATeleportDisabledDungeon()
	{
		settings.dungeons = false;
		assertTargets(Map.of(DUNGEON, false, TELEPORT_DISABLED, true));
		settings.teleportDisabled = false;
		assertTargets(Map.of(DUNGEON, false, TELEPORT_DISABLED, false));
		settings.dungeons = true;
		assertTargets(Map.of(DUNGEON, true, TELEPORT_DISABLED, true));
	}

	private void assertTargets(Map<Integer, Boolean> expected)
	{
		selectedRegions.refresh(HardcoreType.GROUP_HARDCORE, Set.of());
		expected.forEach((region, included) ->
			assertEquals("Region " + region, included,
				selectedRegions.match(Places.place(region)).getResult() == AreaResult.DANGEROUS));
	}
}
