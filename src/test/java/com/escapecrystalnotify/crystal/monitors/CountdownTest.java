package com.escapecrystalnotify.crystal.monitors;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The tick countdown: the time until "Tele", lead included, and the stages the overlays show. */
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
	public void theCountdownStartsStraightAwayShowsZeroThenPendingThenExpired()
	{
		CrystalState base = CrystalState.INITIAL.toBuilder().inactivityTicks(16).teleportLeadTicks(LEAD).build();
		String[] stages = new String[16 + LEAD + 1];
		for (int idle = 0; idle <= 16 + LEAD; idle++)
		{
			CrystalState state = base.toBuilder().expectedTicksUntilTeleport(CrystalMonitor.countdown(16, idle, LEAD)).build();
			stages[idle] = state.isTimeExpired() ? "red"
				: state.isTeleportPending() ? "amber"
				: Integer.toString(state.getDisplayedTicksUntilTeleport());
		}
		assertEquals("[16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0, amber, red]", Arrays.toString(stages));
	}

	@Test
	public void withNoLeadThereIsNoShownZeroOrPendingStage()
	{
		CrystalState oneLeft = CrystalState.INITIAL.toBuilder().inactivityTicks(16).teleportLeadTicks(0)
			.expectedTicksUntilTeleport(1).build();
		assertEquals(1, oneLeft.getDisplayedTicksUntilTeleport());
		assertFalse(oneLeft.isTeleportPending());
		assertFalse(oneLeft.isTimeExpired());

		CrystalState done = oneLeft.toBuilder().expectedTicksUntilTeleport(0).build();
		assertEquals(0, done.getDisplayedTicksUntilTeleport());
		assertFalse(done.isTeleportPending());
		assertTrue(done.isTimeExpired());
	}

	@Test
	public void withOneTickLeadZeroGoesStraightToExpired()
	{
		CrystalState atZero = CrystalState.INITIAL.toBuilder().inactivityTicks(16).teleportLeadTicks(1)
			.expectedTicksUntilTeleport(1).build();
		assertEquals(0, atZero.getDisplayedTicksUntilTeleport());
		assertFalse(atZero.isTeleportPending());
		assertFalse(atZero.isTimeExpired());

		CrystalState expired = atZero.toBuilder().expectedTicksUntilTeleport(0).build();
		assertFalse(expired.isTeleportPending());
		assertTrue(expired.isTimeExpired());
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
	public void aMovementHoldStaysAtZeroThenPendingThenExpired()
	{
		// Due, but held 2 ticks after the last step: 0 while moving, amber 1 tick after stopping, red "Tele" at 0.
		CrystalState held = CrystalState.INITIAL.toBuilder().inactivityTicks(16).teleportLeadTicks(LEAD)
			.teleportHoldTicks(2).expectedTicksUntilTeleport(2).build();
		assertEquals(0, held.getDisplayedTicksUntilTeleport());
		assertFalse(held.isTeleportPending());
		assertFalse(held.isTimeExpired());

		CrystalState oneLeft = held.toBuilder().expectedTicksUntilTeleport(1).build();
		assertEquals(0, oneLeft.getDisplayedTicksUntilTeleport());
		assertTrue(oneLeft.isTeleportPending());
		assertFalse(oneLeft.isTimeExpired());

		CrystalState expired = held.toBuilder().expectedTicksUntilTeleport(0).build();
		assertFalse(expired.isTeleportPending());
		assertTrue(expired.isTimeExpired());
	}

	@Test
	public void noDelayIsAlwaysDue()
	{
		assertEquals(0, CrystalMonitor.countdown(0, 0, LEAD));
	}
}
