package com.escapecrystalnotify.crystal.monitors;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The tick countdown: the time until "Tele", lead included, and the number the overlays show. */
public class CountdownTest
{
	private static final int LEAD = CrystalMonitor.TELEPORT_LEAD_TICKS;

	@Test
	public void teleComesTheLeadAfterTheSettingRunsOut()
	{
		assertEquals(16 + LEAD, CrystalMonitor.countdown(16, 0, LEAD));
		assertEquals(LEAD, CrystalMonitor.countdown(16, 16, LEAD));
		assertEquals(0, CrystalMonitor.countdown(16, 16 + LEAD, LEAD));
		assertEquals(0, CrystalMonitor.countdown(16, 500, LEAD));
		assertEquals("No lead", 0, CrystalMonitor.countdown(16, 16, 0));
	}

	@Test
	public void theShownNumberHoldsTwoTicksThenCountsDownToZeroForOneTickThenTele()
	{
		CrystalState state = CrystalState.INITIAL.toBuilder().inactivityTicks(16).teleportLeadTicks(LEAD).build();
		int[] shown = new int[16 + LEAD];
		for (int idle = 0; idle < 16 + LEAD; idle++)
		{
			shown[idle] = state.toBuilder().expectedTicksUntilTeleport(CrystalMonitor.countdown(16, idle, LEAD)).build()
				.getDisplayedTicksUntilTeleport();
		}
		assertEquals("[16, 16, 16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0]", java.util.Arrays.toString(shown));
		assertTrue("Then Tele", state.toBuilder().expectedTicksUntilTeleport(CrystalMonitor.countdown(16, 16 + LEAD, LEAD)).build()
			.isTimeExpired());
	}

	@Test
	public void withNoLeadThereIsNoShownZero()
	{
		CrystalState state = CrystalState.INITIAL.toBuilder().inactivityTicks(16).teleportLeadTicks(0)
			.expectedTicksUntilTeleport(1).build();
		assertEquals(1, state.getDisplayedTicksUntilTeleport());
	}

	@Test
	public void theShownNumberIsNeverMoreThanTheSetting()
	{
		for (int delay : new int[]{1, 16, 100})
		{
			for (int idle = 0; idle <= delay + 10; idle++)
			{
				CrystalState state = CrystalState.INITIAL.toBuilder().inactivityTicks(delay).teleportLeadTicks(LEAD)
					.expectedTicksUntilTeleport(CrystalMonitor.countdown(delay, idle, LEAD)).build();
				assertTrue(state.getDisplayedTicksUntilTeleport() <= delay);
			}
		}
	}

	@Test
	public void aMovementHoldCountsOneThenZeroThenTele()
	{
		// Due, but held 2 ticks after the last step: 2 ticks to "Tele".
		CrystalState held = CrystalState.INITIAL.toBuilder().inactivityTicks(16).teleportLeadTicks(LEAD)
			.teleportHoldTicks(2).expectedTicksUntilTeleport(2).build();
		assertEquals(1, held.getDisplayedTicksUntilTeleport());
		assertEquals(0, held.toBuilder().expectedTicksUntilTeleport(1).build().getDisplayedTicksUntilTeleport());
		assertEquals(false, held.isTimeExpired());
	}

	@Test
	public void noDelayIsAlwaysDue()
	{
		assertEquals(0, CrystalMonitor.countdown(0, 0, LEAD));
	}
}
