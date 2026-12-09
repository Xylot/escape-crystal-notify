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
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.util.List;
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
	private static final List<String> POSSIBLE = List.of("Missing", "Tele", "0s", "00s", "000s");
	private final CrystalMonitor crystal = new CrystalMonitor(null, null, null, (group, key) -> null, () -> CrystalMonitor.TELEPORT_LEAD_TICKS);
	private final ActiveCrystalOverlay overlay;
	private final CrystalStatusText statusText;
	private final ImageCache images;

	public ActiveCrystalOverlayTest() throws Exception
	{
		CrystalVisibility visibility = mock(CrystalVisibility.class);
		when(visibility.isShown(any(), anyBoolean(), anyBoolean())).thenReturn(true);
		// No time text, in white, so the warning is the only red drawn on a blank widget.
		statusText = mock(CrystalStatusText.class);
		when(statusText.getItemModelDisplayText(any(), any(), any())).thenReturn("");
		when(statusText.getItemModelDisplayTextColor(any())).thenReturn(Color.WHITE);
		images = mock(ImageCache.class);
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

	@Test
	public void textWiderThanTheCrystalWidensTheWidgetInsteadOfBeingCutOff() throws Exception
	{
		// A crystal narrower than its text, like the real artwork at the default size.
		when(images.getWidget(anyBoolean(), anyInt())).thenReturn(new BufferedImage(40, 120, BufferedImage.TYPE_INT_ARGB));
		when(statusText.getPossibleDisplayTexts(any(), any(), any())).thenReturn(POSSIBLE);
		for (String text : new String[]{"Tele", "12s", "300s", "Missing"})
		{
			when(statusText.getItemModelDisplayText(any(), any(), any())).thenReturn(text);
			Dimension[] size = new Dimension[1];
			BufferedImage image = Canvas.paint(400, 120, g -> size[0] = overlay.render(g));
			int textPixels = 0;
			for (int y = 0; y < 120; y++)
			{
				for (int x = 0; x < 400; x++)
				{
					if ((image.getRGB(x, y) >>> 24) == 0) continue;
					textPixels++;
					assertTrue(text + " reaches the widget's edge at x=" + x, x > 0 && x < size[0].width - 1);
				}
			}
			assertTrue(text + " is drawn", textPixels > 0);
		}
	}

	@Test
	public void theWidthIsTheWidestPossibleTextWhicheverIsShown() throws Exception
	{
		when(images.getWidget(anyBoolean(), anyInt())).thenReturn(new BufferedImage(40, 120, BufferedImage.TYPE_INT_ARGB));
		when(statusText.getPossibleDisplayTexts(any(), any(), any())).thenReturn(POSSIBLE);
		int widest = 0;
		for (String text : POSSIBLE) widest = Math.max(widest, ActiveCrystalOverlay.textWidth(text, 4));
		for (String text : new String[]{"300s", "12s", "9s", "Tele", "Missing"})
		{
			when(statusText.getItemModelDisplayText(any(), any(), any())).thenReturn(text);
			Dimension[] size = new Dimension[1];
			Canvas.paint(400, 120, g -> size[0] = overlay.render(g));
			assertEquals(text, widest, size[0].width);
		}
	}

	@Test
	public void textsAreMeasuredOnlyWhenTheSettingsChange() throws Exception
	{
		when(statusText.getPossibleDisplayTexts(any(), any(), any())).thenReturn(POSSIBLE);
		when(statusText.getItemModelDisplayText(any(), any(), any())).thenReturn("12s");
		Canvas.paint(400, 120, g -> overlay.render(g));
		assertEquals("Each possible text once", POSSIBLE.size(), overlay.measurements);
		for (int frame = 0; frame < 5; frame++) Canvas.paint(400, 120, g -> overlay.render(g));
		when(statusText.getItemModelDisplayText(any(), any(), any())).thenReturn("11s");
		Canvas.paint(400, 120, g -> overlay.render(g));
		assertEquals("Not again for new frames or a new countdown number", POSSIBLE.size(), overlay.measurements);

		when(statusText.getPossibleDisplayTexts(any(), any(), any())).thenReturn(List.of("Missing", "000t", "Tele"));
		Canvas.paint(400, 120, g -> overlay.render(g));
		assertEquals("Again for another format", POSSIBLE.size() + 3, overlay.measurements);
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
