package com.escapecrystalnotify.crystal.overlays.widget;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import com.escapecrystalnotify.testing.Canvas;
import com.escapecrystalnotify.testing.Reflect;
import com.escapecrystalnotify.util.ImageCache;
import java.awt.Color;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The active widget's "NO LEFT CLICK" warning, drawn in red when Menu Entry Swapper has the crystal's left-click swapped. */
public class ActiveCrystalOverlayTest
{
	private static final int RED = Color.RED.getRGB();

	private boolean warningSetting = true;
	private final EscapeCrystalNotifyConfig config = new EscapeCrystalNotifyConfig()
	{
		@Override public boolean displayDisabledLeftClickTeleportText() { return warningSetting; }
	};
	private final CrystalMonitor crystal = new CrystalMonitor(null, null, null, (group, key) -> null);
	private final ActiveCrystalOverlay overlay;

	public ActiveCrystalOverlayTest() throws Exception
	{
		CrystalVisibility visibility = mock(CrystalVisibility.class);
		when(visibility.isShown(any(), anyBoolean(), anyBoolean())).thenReturn(true);
		// No time text, in white, so the warning is the only red drawn on a blank widget.
		CrystalStatusText statusText = mock(CrystalStatusText.class);
		when(statusText.getItemModelDisplayText(any(), any(), any())).thenReturn("");
		when(statusText.getItemModelDisplayTextColor(any())).thenReturn(Color.WHITE);
		ImageCache images = mock(ImageCache.class);
		when(images.getWidget(anyBoolean(), anyInt())).thenReturn(new BufferedImage(120, 120, BufferedImage.TYPE_INT_ARGB));
		overlay = new ActiveCrystalOverlay(null, config, crystal, visibility, statusText, images);
		state(true);
	}

	@Test
	public void theWarningShowsOnlyWhileLeftClickIsSwappedAndTheSettingIsOn() throws Exception
	{
		assertEquals("Left-click teleports", 0, redPixels());

		state(false);
		assertTrue("Left-click swapped", redPixels() > 0);

		warningSetting = false;
		assertEquals("The warning switched off", 0, redPixels());

		warningSetting = true;
		assertTrue("Switched on again, the kept image is redrawn", redPixels() > 0);
		state(true);
		assertEquals("Left-click restored", 0, redPixels());
	}

	private void state(boolean leftClickTeleport) throws ReflectiveOperationException
	{
		Reflect.set(crystal, "state", CrystalState.INITIAL.toBuilder().inactivityTicks(100)
			.leftClickTeleportEnabled(leftClickTeleport).build());
	}

	private int redPixels() throws Exception
	{
		BufferedImage image = Canvas.paint(120, 120, overlay::render);
		int red = 0;
		for (int x = 0; x < image.getWidth(); x++)
		{
			for (int y = 0; y < image.getHeight(); y++)
			{
				if (image.getRGB(x, y) == RED) red++;
			}
		}
		return red;
	}
}
