package com.escapecrystalnotify;

import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.crystal.overlays.model.Crystal3d;
import java.awt.Canvas;
import java.awt.event.KeyEvent;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.FocusChanged;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.input.KeyManager;
import org.junit.Test;

import static com.escapecrystalnotify.testing.Stubs.answering;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class InactivityTest
{
	@Test
	public void crystalMetricsUseLiveSettingsAndStoredItemsReportPossession() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.menuSwap = "1";
		fixture.crystal.startUp();
		fixture.crystalActive = true;
		fixture.equipmentHasCrystal = true;
		fixture.tick(0, 0);
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isActive());
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isWithPlayer());
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isRingOfLifeActive());
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isLeftClickTeleportEnabled());

		fixture.crystalActive = false;
		fixture.ringOfLifeActive = true;
		fixture.itemsStored = true;
		fixture.storedItemsHaveCrystal = true;
		fixture.equipmentHasCrystal = false;
		fixture.tick(0, 0);
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isActive());
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isRingOfLifeActive());
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isWithPlayer());

		// The stored items decide possession, even when the crystal was carried before storage.
		fixture.storedItemsHaveCrystal = false;
		fixture.equipmentHasCrystal = true;
		fixture.tick(0, 0);
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isWithPlayer());

		fixture.itemsStored = false;
		fixture.tick(0, 0);
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isWithPlayer());

		fixture.equipmentHasCrystal = false;
		fixture.tick(0, 0);
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isWithPlayer());
	}

	@Test
	public void possessionIsKeptUntilTheContainersLoad() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.crystal.startUp();

		// Just after login neither container has loaded, which must not read as a missing crystal.
		fixture.containersLoaded = false;
		fixture.tick(0, 0);
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isWithPlayer());

		fixture.containersLoaded = true;
		fixture.tick(0, 0);
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isWithPlayer());

		// A known absence is kept while the containers are missing again.
		fixture.containersLoaded = false;
		fixture.tick(0, 0);
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isWithPlayer());

		// Leaving the game forgets it, so the next login starts from possession again.
		fixture.gameState(GameState.LOGIN_SCREEN);
		fixture.tick(0, 0);
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isWithPlayer());
	}

	@Test
	public void leftClickTeleportIsCachedAndRefreshedOnlyByItsOwnSetting() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.crystal.startUp();
		fixture.tick(0, 0);
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isLeftClickTeleportEnabled());
		int reads = fixture.configReads;

		fixture.menuSwap = "1";
		fixture.tick(0, 0);
		fixture.configChanged("menuentryswapper", "item_" + (ItemID.TOB_TELEPORT + 1));
		fixture.configChanged("otherplugin", "item_" + ItemID.TOB_TELEPORT);
		fixture.tick(0, 0);
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isLeftClickTeleportEnabled());
		assertEquals(reads, fixture.configReads);

		fixture.configChanged("menuentryswapper", "item_" + ItemID.TOB_TELEPORT);
		fixture.tick(0, 0);
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isLeftClickTeleportEnabled());

		fixture.menuSwap = null;
		fixture.crystal.onProfileChanged();
		fixture.tick(0, 0);
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isLeftClickTeleportEnabled());
	}

	@Test
	public void holdingAnyKeyKeepsCountdownAtFullUntilReleased() throws Exception
	{
		// Numpad 5 with Num Lock on is discarded by the game but still types, so it counts too.
		for (int keyCode : new int[]{KeyEvent.VK_LEFT, KeyEvent.VK_A, KeyEvent.VK_SPACE, KeyEvent.VK_F1, KeyEvent.VK_NUMPAD5})
		{
			Fixture fixture = new Fixture();
			fixture.crystal.startUp();
			fixture.tick(30, 30);
			assertEquals(9, fixture.ticksUntilTeleport());

			fixture.press(keyCode, KeyEvent.KEY_LOCATION_STANDARD);
			for (int idle = 60; idle <= 120; idle += 30)
			{
				fixture.tick(idle, idle);
				assertEquals(10, fixture.ticksUntilTeleport());
			}

			fixture.release(keyCode, KeyEvent.KEY_LOCATION_STANDARD);
			fixture.tick(150, 150);
			assertEquals(9, fixture.ticksUntilTeleport());
		}
	}

	@Test
	public void keyRepeatAndReleasingOneOfTwoModifiersDoNotDistortTheCountdown() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.crystal.startUp();
		fixture.press(KeyEvent.VK_SHIFT, KeyEvent.KEY_LOCATION_LEFT);
		fixture.press(KeyEvent.VK_SHIFT, KeyEvent.KEY_LOCATION_LEFT);
		fixture.press(KeyEvent.VK_SHIFT, KeyEvent.KEY_LOCATION_RIGHT);
		fixture.release(KeyEvent.VK_SHIFT, KeyEvent.KEY_LOCATION_LEFT);
		fixture.tick(30, 30);
		assertEquals(10, fixture.ticksUntilTeleport());

		fixture.release(KeyEvent.VK_SHIFT, KeyEvent.KEY_LOCATION_RIGHT);
		fixture.tick(60, 60);
		assertEquals(9, fixture.ticksUntilTeleport());
	}

	@Test
	public void releasingOneOfTwoHeldKeysKeepsTheOtherHeld() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.crystal.startUp();
		fixture.press(KeyEvent.VK_W, KeyEvent.KEY_LOCATION_STANDARD);
		fixture.press(KeyEvent.VK_A, KeyEvent.KEY_LOCATION_STANDARD);
		fixture.release(KeyEvent.VK_W, KeyEvent.KEY_LOCATION_STANDARD);
		fixture.tick(30, 30);
		assertEquals("A is still held", 10, fixture.ticksUntilTeleport());

		fixture.release(KeyEvent.VK_A, KeyEvent.KEY_LOCATION_STANDARD);
		fixture.tick(60, 60);
		assertEquals(9, fixture.ticksUntilTeleport());
	}

	@Test
	public void focusLossClearsHeldKeys() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.crystal.startUp();
		fixture.press(KeyEvent.VK_A, KeyEvent.KEY_LOCATION_STANDARD);
		fixture.tick(30, 30);
		assertEquals(10, fixture.ticksUntilTeleport());

		FocusChanged focusChanged = new FocusChanged();
		focusChanged.setFocused(false);
		fixture.eventBus.post(focusChanged);
		fixture.tick(60, 60);
		assertEquals(9, fixture.ticksUntilTeleport());
	}

	@Test
	public void heldKeysStopCountingAfterShutDownAndDoNotCarryAcrossLogin() throws Exception
	{
		Fixture first = new Fixture();
		first.crystal.startUp();
		first.tick(30, 30);
		first.crystal.shutDown();
		first.press(KeyEvent.VK_A, KeyEvent.KEY_LOCATION_STANDARD);
		first.tick(60, 60);
		assertEquals(8, first.ticksUntilTeleport());

		Fixture relog = new Fixture();
		relog.crystal.startUp();
		relog.press(KeyEvent.VK_A, KeyEvent.KEY_LOCATION_STANDARD);
		relog.gameState(GameState.LOGIN_SCREEN);
		relog.gameState(GameState.LOGGED_IN);
		relog.tick(90, 90);
		assertEquals(7, relog.ticksUntilTeleport());
	}

	@Test
	public void inputEarlyInATickCountsEvenWhenIdleTimeGrew() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.tick(10, 10);
		assertEquals(10, fixture.ticksUntilTeleport());

		// The last input landed 25 cycles ago, after the previous sample, so it is new input.
		fixture.tick(25, 25);
		assertEquals(10, fixture.ticksUntilTeleport());

		fixture.tick(55, 55);
		assertEquals(9, fixture.ticksUntilTeleport());
		fixture.tick(85, 85);
		assertEquals(8, fixture.ticksUntilTeleport());
	}

	@Test
	public void mouseAndKeyboardIdleResetsStillRestartCountdown() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.tick(30, 30);
		fixture.tick(0, 60);
		assertEquals(10, fixture.ticksUntilTeleport());
		fixture.tick(30, 90);
		assertEquals(9, fixture.ticksUntilTeleport());
		fixture.tick(60, 0);
		assertEquals(10, fixture.ticksUntilTeleport());
	}

	@Test
	public void firstSampleSeedsFromCurrentIdleTime() throws Exception
	{
		Fixture idle = new Fixture();
		idle.tick(7 * 30 + 12, 9 * 30);
		assertEquals(7, PluginTestSupport.crystalState(idle.plugin).getExpectedServerInactivityTicks());
		assertEquals(3, idle.ticksUntilTeleport());
		idle.tick(8 * 30 + 12, 10 * 30);
		assertEquals(2, idle.ticksUntilTeleport());

		Fixture longIdle = new Fixture();
		longIdle.tick(5000, 5000);
		assertEquals(0, longIdle.ticksUntilTeleport());
		assertTrue(PluginTestSupport.crystalState(longIdle.plugin).isTimeExpired());

		Fixture holding = new Fixture();
		holding.crystal.startUp();
		holding.press(KeyEvent.VK_W, KeyEvent.KEY_LOCATION_STANDARD);
		holding.tick(5000, 5000);
		assertEquals(10, holding.ticksUntilTeleport());
	}

	@Test
	public void leavingTheGameRestartsTheEstimateFromIdleTimeAtLogin() throws Exception
	{
		for (GameState leave : new GameState[]{GameState.LOGIN_SCREEN, GameState.HOPPING, GameState.CONNECTION_LOST})
		{
			Fixture fixture = new Fixture();
			fixture.crystal.startUp();
			for (int idle = 30; idle <= 240; idle += 30) fixture.tick(idle, idle);
			assertEquals(2, fixture.ticksUntilTeleport());

			fixture.gameState(leave);
			fixture.gameState(GameState.LOGGED_IN);
			fixture.tick(15, 15);
			assertEquals(leave.name(), 10, fixture.ticksUntilTeleport());
			assertEquals(15, PluginTestSupport.crystalState(fixture.plugin).getClientIdleCycles());
		}
	}

	@Test
	public void regionLoadingKeepsTheRunningCount() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.crystal.startUp();
		fixture.tick(30, 30);
		fixture.tick(60, 60);
		fixture.gameState(GameState.LOADING);
		fixture.gameState(GameState.LOGGED_IN);
		fixture.tick(90, 90);
		assertEquals(7, fixture.ticksUntilTeleport());
	}

	@Test
	public void zoomChangesCountAsActivity() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.tick(30, 30);
		fixture.tick(60, 60);
		assertEquals(8, fixture.ticksUntilTeleport());

		fixture.zoomResizable = 600;
		fixture.tick(90, 90);
		assertEquals(10, fixture.ticksUntilTeleport());
		fixture.tick(120, 120);
		assertEquals(9, fixture.ticksUntilTeleport());

		fixture.zoomFixed = 300;
		fixture.tick(150, 150);
		assertEquals(10, fixture.ticksUntilTeleport());
	}

	@Test
	public void zoomChangesDuringCutscenesAreIgnored() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.tick(30, 30);
		assertEquals(9, fixture.ticksUntilTeleport());

		// The game zooms on the same tick the cutscene starts, and again during it.
		fixture.cutscene = true;
		fixture.zoomResizable = 300;
		fixture.tick(60, 60);
		assertEquals(8, fixture.ticksUntilTeleport());
		fixture.zoomResizable = 400;
		fixture.tick(90, 90);
		assertEquals(7, fixture.ticksUntilTeleport());

		// The zoom is restored on the tick the cutscene ends.
		fixture.cutscene = false;
		fixture.zoomResizable = 512;
		fixture.tick(120, 120);
		assertEquals(6, fixture.ticksUntilTeleport());

		fixture.zoomResizable = 600;
		fixture.tick(150, 150);
		assertEquals(10, fixture.ticksUntilTeleport());
	}

	@Test
	public void movementHoldsADueTeleportUntilTwoTicksAfterTheLastStep() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.tick(0, 0);
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isMoving());
		assertEquals(0, PluginTestSupport.crystalState(fixture.plugin).getTeleportHoldTicks());

		// The countdown carries on while running from a single click.
		int idle = 0;
		for (int expected = 9; expected >= 2; expected--)
		{
			fixture.step(idle += 30);
			assertTrue(PluginTestSupport.crystalState(fixture.plugin).isMoving());
			assertEquals(expected, fixture.ticksUntilTeleport());
		}
		// Once due, the teleport waits for the hold however long the player keeps moving.
		for (int i = 0; i < 5; i++)
		{
			fixture.step(idle += 30);
			assertEquals(2, PluginTestSupport.crystalState(fixture.plugin).getTeleportHoldTicks());
			assertEquals(2, fixture.ticksUntilTeleport());
			assertFalse(PluginTestSupport.crystalState(fixture.plugin).isTimeExpired());
		}
		assertEquals(13, PluginTestSupport.crystalState(fixture.plugin).getExpectedServerInactivityTicks());

		fixture.tick(idle += 30, idle);
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isMoving());
		assertEquals(1, fixture.ticksUntilTeleport());
		fixture.tick(idle += 30, idle);
		assertEquals(0, fixture.ticksUntilTeleport());
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isTimeExpired());
	}

	@Test
	public void movementOnlyHoldsTheTeleportOnceTheCountdownIsDue() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.tick(0, 0);
		fixture.step(30);
		fixture.tick(60, 60);
		assertEquals(1, PluginTestSupport.crystalState(fixture.plugin).getTeleportHoldTicks());
		assertEquals(8, fixture.ticksUntilTeleport());

		// Input during the hold restarts the countdown.
		Fixture interrupted = new Fixture();
		for (int idle = 0; idle <= 300; idle += 30) interrupted.step(idle);
		assertEquals(2, interrupted.ticksUntilTeleport());
		interrupted.tick(0, 0);
		assertEquals(10, interrupted.ticksUntilTeleport());
	}

	@Test
	public void leavingTheGameForgetsMovement() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.tick(0, 0);
		fixture.step(30);
		fixture.gameState(GameState.LOGIN_SCREEN);
		assertTrue(PluginTestSupport.crystalState(fixture.plugin).isMoving());

		// A different tile on the first tick back is where the player logged in, not a step.
		fixture.location = fixture.location.dx(50);
		fixture.tick(5000, 5000);
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isMoving());
		assertEquals(0, fixture.ticksUntilTeleport());
	}

	@Test
	public void shutDownStopsListeningAndRestoresTheInitialState() throws Exception
	{
		Fixture fixture = new Fixture();
		fixture.crystal.startUp();
		fixture.crystalActive = false;
		fixture.tick(90, 90);
		assertFalse(PluginTestSupport.crystalState(fixture.plugin).isActive());

		fixture.crystal.shutDown();
		assertSame(CrystalState.INITIAL, PluginTestSupport.crystalState(fixture.plugin));
		// Game events stop when RuneLite stops the plugin; keys stop because the listener is removed.
		fixture.press(KeyEvent.VK_A, KeyEvent.KEY_LOCATION_STANDARD);

		fixture.tick(5000, 5000);
		assertEquals(0, fixture.ticksUntilTeleport());
	}

	private static class Fixture
	{
		final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		final EventBus eventBus = new EventBus();
		final CrystalMonitor crystal;
		final KeyManager keyManager;
		final Canvas canvas = new Canvas();
		int keyboardIdleTicks;
		int mouseIdleTicks;
		int gameCycle;
		int zoomFixed = 512;
		int zoomResizable = 512;
		int configReads;
		String menuSwap;
		boolean crystalActive;
		boolean ringOfLifeActive;
		boolean equipmentHasCrystal;
		boolean itemsStored;
		boolean storedItemsHaveCrystal;
		boolean containersLoaded = true;
		boolean cutscene;
		WorldPoint location = new WorldPoint(3200, 3200, 0);
		final Player player = answering(Player.class, (name, args) -> {
			if (name.equals("getWorldLocation")) return location;
			throw new AssertionError(name);
		});

		Fixture() throws Exception
		{
			ItemContainer equipment = answering(ItemContainer.class, (name, args) -> {
					if (name.equals("count")) return equipmentHasCrystal && (int) args[0] == ItemID.TOB_TELEPORT ? 1 : 0;
					throw new AssertionError(name);
				});
			Client client = PluginTestSupport.fakeClient((proxy, method, args) -> {
					switch (method.getName())
					{
						case "getKeyboardIdleTicks": return keyboardIdleTicks;
						case "getMouseIdleTicks": return mouseIdleTicks;
						case "getGameCycle": return gameCycle;
						case "getGameState": return GameState.LOGGED_IN;
						case "getVarcIntValue": return varc((int) args[0]);
						case "getVarbitValue": return varbit((int) args[0]);
						case "getItemContainer": return containersLoaded && args[0] == InventoryID.EQUIPMENT ? equipment : null;
						case "getLocalPlayer": return player;
						default: throw new AssertionError(method.getName());
					}
				});
			ClientThread clientThread = new ClientThread()
			{
				@Override
				public void invoke(Runnable runnable)
				{
					runnable.run();
				}
			};
			keyManager = CrystalTestSupport.createKeyManager(client, eventBus);
			crystal = new CrystalMonitor(client, clientThread, keyManager, (group, key) -> {
				configReads++;
				return "menuentryswapper".equals(group) && ("item_" + ItemID.TOB_TELEPORT).equals(key) ? menuSwap : null;
			}, () -> 0); // These tests are about idle tracking; CountdownTest covers the lead.
			CrystalTestSupport.install(plugin, crystal);
			PluginTestSupport.set(plugin, "crystal3d", new Crystal3d(client, null, null));
		}

		private int varc(int id)
		{
			switch (id)
			{
				case VarClientID.CAMERA_ZOOM_SMALL: return zoomFixed;
				case VarClientID.CAMERA_ZOOM_BIG: return zoomResizable;
				default: throw new AssertionError(id);
			}
		}

		private int varbit(int id)
		{
			switch (id)
			{
				case VarbitID.TELEPORT_CRYSTAL_AFK_DELAY: return 10;
				case VarbitID.TELEPORT_CRYSTAL_AFK_MODE: return crystalActive ? 1 : 0;
				case VarbitID.TELEPORT_CRYSTAL_ROL: return ringOfLifeActive ? 1 : 0;
				case VarbitID.HOLDING_INVENTORY_LOCATION: return itemsStored ? 1 : 0;
				case VarbitID.HOLDING_INVENTORY_CONTAINS_TELEPORT_CRYSTAL: return storedItemsHaveCrystal ? 1 : 0;
				case VarbitID.CUTSCENE_STATUS: return cutscene ? 1 : 0;
				default: throw new AssertionError(id);
			}
		}

		/**
		 * Advances one game tick and samples the given idle times, in client cycles.
		 */
		void tick(int keyboardIdleTicks, int mouseIdleTicks)
		{
			gameCycle += 30;
			this.keyboardIdleTicks = keyboardIdleTicks;
			this.mouseIdleTicks = mouseIdleTicks;
			PluginTestSupport.crystal(plugin).update();
		}

		/** Steps one tile east, then advances one game tick with the given idle time. */
		void step(int idleCycles)
		{
			location = location.dx(1);
			tick(idleCycles, idleCycles);
		}

		int ticksUntilTeleport()
		{
			return PluginTestSupport.crystalState(plugin).getExpectedTicksUntilTeleport();
		}

		void press(int keyCode, int keyLocation)
		{
			KeyEvent event = new KeyEvent(canvas, KeyEvent.KEY_PRESSED, 0, 0, keyCode, KeyEvent.CHAR_UNDEFINED, keyLocation);
			keyManager.processKeyPressed(event);
		}

		void release(int keyCode, int keyLocation)
		{
			KeyEvent event = new KeyEvent(canvas, KeyEvent.KEY_RELEASED, 0, 0, keyCode, KeyEvent.CHAR_UNDEFINED, keyLocation);
			keyManager.processKeyReleased(event);
		}

		void gameState(GameState state)
		{
			crystal.onGameStateChanged(state);
		}

		void configChanged(String group, String key)
		{
			crystal.onConfigChanged(group, key);
		}
	}
}
