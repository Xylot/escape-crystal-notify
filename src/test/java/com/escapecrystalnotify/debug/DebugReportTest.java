package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.testing.Reflect;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class DebugReportTest
{
	/**
	 * The crystal section shows every fact of the crystal's state, some of which nothing else shows: whether the
	 * game holds the player's items and a crystal among them, the ring of life, the client's idle cycles, the server's expected inactivity in seconds and the movement hold.
	 */
	@Test
	public void theCrystalSectionShowsEveryFactOfTheCrystalsState() throws Exception
	{
		CrystalState state = CrystalState.builder()
			.withPlayer(true)
			.itemsStored(true)
			.crystalStored(true)
			.active(false)
			.ringOfLifeActive(true)
			.leftClickTeleportEnabled(false)
			.inactivityTicks(10)
			.clientIdleCycles(37)
			.expectedServerInactivityTicks(5)
			.moving(true)
			.teleportHoldTicks(2)
			.teleportLeadTicks(3)
			.expectedTicksUntilTeleport(0)
			.build();

		Map<String, String> expected = new LinkedHashMap<>();
		expected.put("With Player", "true");
		expected.put("Items Stored", "true");
		expected.put("Crystal Stored", "true");
		expected.put("Active", "false");
		expected.put("Ring of Life", "true");
		expected.put("Left Click Teleport", "false");
		expected.put("Inactivity Ticks", "10");
		expected.put("Inactivity Seconds", "6");
		expected.put("Expected Ticks Until Teleport", "0");
		expected.put("Expected Seconds Until Teleport", "0");
		expected.put("Displayed Ticks", "0");
		expected.put("Client Idle Cycles", "37");
		expected.put("Expected Server Inactivity", "5");
		expected.put("Expected Server Inactivity Seconds", "3");
		expected.put("Moving", "true");
		expected.put("Teleport Hold Ticks", "2");
		expected.put("Teleport Lead Ticks", "3");
		expected.put("Inactivity Teleport Active", "false");
		expected.put("Teleport Pending", "false");
		expected.put("Time Expired", "true");
		assertEquals(expected, rows(state));
	}

	/** The crystal section's rows, by label, for a crystal in this state. */
	private static Map<String, String> rows(CrystalState state) throws Exception
	{
		CrystalMonitor crystal = new CrystalMonitor(null, null, null, (group, key) -> null, () -> CrystalMonitor.TELEPORT_LEAD_TICKS);
		Reflect.field(CrystalMonitor.class, "state").set(crystal, state);
		DebugReport report = new DebugReport();
		Reflect.field(DebugReport.class, "crystal").set(report, crystal);
		Map<String, String> rows = new LinkedHashMap<>();
		for (DebugLine line : report.section(DebugTopic.ESCAPE_CRYSTAL).getLines())
		{
			rows.put(line.getPlainLabel(), line.getValue());
		}
		return rows;
	}
}
