package com.escapecrystalnotify.crystal;

import java.awt.event.KeyEvent;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.input.KeyListener;

/**
 * Estimates how many game ticks the server has counted as inactive.
 */
final class EscapeCrystalNotifyActivityMonitor implements KeyListener
{
	private static final int CLIENT_CYCLES_PER_GAME_TICK = Constants.GAME_TICK_LENGTH / Constants.CLIENT_TICK_LENGTH;

	private final Client client;
	// Keys currently held, written on the AWT event thread and read once per game tick. RuneLite's
	// KeyManager only delivers keys aimed at the game canvas, so typing in the sidebar is not counted.
	private final Set<Long> heldKeys = Collections.synchronizedSet(new HashSet<>());
	private boolean sampled;
	private int previousGameCycle;
	private int previousZoomFixed;
	private int previousZoomResizable;
	private boolean previousCutscene;
	@Getter
	private int clientInactivityTicks;
	@Getter
	private int expectedServerInactivityTicks;

	EscapeCrystalNotifyActivityMonitor(Client client)
	{
		this.client = client;
	}

	/**
	 * Samples input once per game tick and updates the expected server inactivity in game ticks.
	 */
	void update()
	{
		int idleCycles = Math.min(client.getKeyboardIdleTicks(), client.getMouseIdleTicks());
		int gameCycle = client.getGameCycle();
		int zoomFixed = client.getVarcIntValue(VarClientID.CAMERA_ZOOM_SMALL);
		int zoomResizable = client.getVarcIntValue(VarClientID.CAMERA_ZOOM_BIG);
		boolean keyHeld = !heldKeys.isEmpty();
		boolean cutscene = client.getVarbitValue(VarbitID.CUTSCENE_STATUS) == 1;

		if (!sampled)
		{
			// The server's count may already be running, so start from the time since the last input.
			expectedServerInactivityTicks = keyHeld ? 0 : idleCycles / CLIENT_CYCLES_PER_GAME_TICK;
		}
		else
		{
			// Input happened since the previous sample when the last input is newer than that sample.
			int elapsedCycles = gameCycle - previousGameCycle;
			boolean inputSinceSample = idleCycles < elapsedCycles;
			// A cutscene moves the camera itself. Its first and last tick are skipped too, because the game
			// can set or restore the zoom on the same tick the flag changes.
			boolean zoomChanged = !cutscene && !previousCutscene
				&& (zoomFixed != previousZoomFixed || zoomResizable != previousZoomResizable);
			expectedServerInactivityTicks = inputSinceSample || keyHeld || zoomChanged ? 0 : expectedServerInactivityTicks + 1;
		}

		sampled = true;
		previousGameCycle = gameCycle;
		previousZoomFixed = zoomFixed;
		previousZoomResizable = zoomResizable;
		previousCutscene = cutscene;
		clientInactivityTicks = idleCycles;
	}

	/**
	 * Forgets every sample so the next update starts a new estimate. Called when leaving the game.
	 */
	void reset()
	{
		heldKeys.clear();
		sampled = false;
		clientInactivityTicks = 0;
		expectedServerInactivityTicks = 0;
	}

	/**
	 * Records every key press RuneLite delivers, including numpad digits with Num Lock on. The game
	 * discards those presses itself but still types the character, so they count as held input here.
	 */
	@Override
	public void keyPressed(KeyEvent event)
	{
		heldKeys.add(heldKeyId(event));
	}

	@Override
	public void keyReleased(KeyEvent event)
	{
		heldKeys.remove(heldKeyId(event));
	}

	@Override
	public void keyTyped(KeyEvent event)
	{
	}

	@Override
	public void focusLost()
	{
		// The window no longer receives releases, so nothing can still be held.
		heldKeys.clear();
	}

	private static long heldKeyId(KeyEvent event)
	{
		// Key location keeps the left and right copies of a modifier independent.
		return ((long) event.getKeyCode() << 32) | event.getKeyLocation();
	}
}
