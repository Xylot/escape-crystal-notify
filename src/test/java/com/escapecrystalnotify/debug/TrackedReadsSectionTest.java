package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.monitors.GameReads;
import com.escapecrystalnotify.testing.Reflect;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static com.escapecrystalnotify.location.areas.AreaBuilder.boss;
import static com.escapecrystalnotify.location.entrances.EntranceDefinition.object;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static org.junit.Assert.assertEquals;

/** The debug panel lists each varbit and item the rules check, with the areas checking it and its value now. */
public class TrackedReadsSectionTest
{
	private static final int ALTAR_ID = 1;

	@Test
	public void eachTrackedVarbitAndItemShowsItsAreasAndValue() throws Exception
	{
		AreaTable table = new AreaTable(List.of(
			boss("Altar Boss").regions(100).build("ALTAR_BOSS",
				object(ALTAR_ID).fromAnyRegion().whenCarrying(ItemID.CATA_TOTEM).whenVarbit(VarbitID.ZULRAH_REVIVE, 0), null),
			boss("Revive Boss").regions(200).safeWhileVarbits(Map.of(VarbitID.ZULRAH_REVIVE, 0))
				.build("REVIVE_BOSS", null, null)));
		ItemContainer inventory = answering(ItemContainer.class, (name, args) -> (int) args[0] == ItemID.CATA_TOTEM);
		Client client = answering(Client.class, (name, args) -> {
			switch (name)
			{
				case "getVarbitValue": return 1;
				case "getItemContainer": return args[0] == InventoryID.INVENTORY ? inventory : null;
				default: return null;
			}
		});
		GameReads reads = new GameReads();
		Reflect.set(reads, "client", client);
		DebugReport report = new DebugReport();
		Reflect.set(report, "table", table);
		Reflect.set(report, "reads", reads);

		Map<String, String> rows = new LinkedHashMap<>();
		for (DebugLine line : report.section(DebugTopic.TRACKED_READS).getLines()) rows.put(line.getPlainLabel(), line.getValue());
		Map<String, String> expected = new LinkedHashMap<>();
		expected.put(VarbitID.ZULRAH_REVIVE + " (Altar Boss, Revive Boss)", "1");
		expected.put(ItemID.CATA_TOTEM + " (Altar Boss)", "true");
		assertEquals(expected, rows);
	}
}
