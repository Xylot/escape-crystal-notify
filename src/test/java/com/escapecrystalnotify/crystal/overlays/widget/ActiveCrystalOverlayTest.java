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
	private String pendingTextSetting = "●";
	private final EscapeCrystalNotifyConfig config = new EscapeCrystalNotifyConfig()
	{
		@Override public boolean displayDisabledLeftClickTeleportText() { return warningSetting; }
		@Override public String onScreenWidgetPendingTeleportText() { return pendingTextSetting; }
	};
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
		when(statusText.getItemModelDisplayText(any(), any(), any(), any())).thenReturn("");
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
		when(statusText.getLongestRemainingText(any())).thenReturn("300s");
		for (String text : new String[]{"Tele", "●", "12s", "300s"})
		{
			when(statusText.getItemModelDisplayText(any(), any(), any(), any())).thenReturn(text);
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
	public void theWidthIsTheSettingPendingOrExpiredTextWhicheverIsWidest() throws Exception
	{
		when(images.getWidget(anyBoolean(), anyInt())).thenReturn(new BufferedImage(40, 120, BufferedImage.TYPE_INT_ARGB));
		when(statusText.getLongestRemainingText(any())).thenReturn("300s");
		int widest = Math.max(Math.max(ActiveCrystalOverlay.textWidth("300s", 4), ActiveCrystalOverlay.textWidth("Tele", 4)),
			ActiveCrystalOverlay.textWidth("●", 4));
		for (String text : new String[]{"300s", "100s", "99s", "9s", "●", "Tele"})
		{
			when(statusText.getItemModelDisplayText(any(), any(), any(), any())).thenReturn(text);
			Dimension[] size = new Dimension[1];
			Canvas.paint(400, 120, g -> size[0] = overlay.render(g));
			assertEquals(text, widest, size[0].width);
			assertTrue(text + " is never wider", ActiveCrystalOverlay.textWidth(text, 4) <= widest);
		}

		// A wider custom pending text widens the widget to fit without jumping.
		pendingTextSetting = "Pending";
		when(statusText.getItemModelDisplayText(any(), any(), any(), any())).thenReturn("Pending");
		Dimension[] size = new Dimension[1];
		Canvas.paint(400, 120, g -> size[0] = overlay.render(g));
		assertEquals(ActiveCrystalOverlay.textWidth("Pending", 4), size[0].width);
	}

	@Test
	public void textsAreMeasuredOnlyWhenTheSettingChanges() throws Exception
	{
		when(statusText.getLongestRemainingText(any())).thenReturn("60s");
		when(statusText.getItemModelDisplayText(any(), any(), any(), any())).thenReturn("12s");
		Canvas.paint(400, 120, g -> overlay.render(g));
		assertEquals("The setting, pending and expired text", 3, overlay.measurements);
		for (int frame = 0; frame < 5; frame++) Canvas.paint(400, 120, g -> overlay.render(g));
		when(statusText.getItemModelDisplayText(any(), any(), any(), any())).thenReturn("11s");
		Canvas.paint(400, 120, g -> overlay.render(g));
		assertEquals("Not again for new frames or a new countdown number", 3, overlay.measurements);

		Reflect.set(crystal, "state", crystal.getState().toBuilder().inactivityTicks(50).build());
		Canvas.paint(400, 120, g -> overlay.render(g));
		assertEquals("Again for a new setting", 6, overlay.measurements);
	}

	@Test
	public void expiredAndPendingTextsArePassedInTheRightOrder() throws Exception
	{
		pendingTextSetting = "Pending";
		when(statusText.getItemModelDisplayText(
			EscapeCrystalNotifyConfig.OverlayDisplayType.REMAINING_TIME,
			EscapeCrystalNotifyConfig.InactivityTimeFormat.SECONDS,
			"Tele",
			"Pending")).thenReturn("Pending");
		when(statusText.getItemModelDisplayTextColor(any())).thenReturn(Color.ORANGE);
		BufferedImage image = Canvas.paint(120, 120, overlay::render);
		int orange = 0;
		for (int x = 0; x < image.getWidth(); x++)
			for (int y = 0; y < image.getHeight(); y++)
				if (image.getRGB(x, y) == Color.ORANGE.getRGB()) orange++;
		assertTrue("Pending text was rendered using the configured pending text argument", orange > 0);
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
