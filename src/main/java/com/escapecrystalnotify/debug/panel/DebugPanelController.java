package com.escapecrystalnotify.debug.panel;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.debug.DebugChangeLog;
import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.debug.DebugReport;
import com.escapecrystalnotify.debug.DebugSnapshot;
import com.escapecrystalnotify.util.ImageCache;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;

/**
 * Adds the debug panel's toolbar button while debug mode and the panel setting are on, and feeds the panel a
 * snapshot each game tick. Snapshots are taken on the client thread; the panel is only touched on the Swing thread.
 */
@Singleton
public class DebugPanelController
{
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private DebugMode debugMode;
	@Inject
	private ClientToolbar clientToolbar;
	@Inject
	private DebugReport report;
	// DELETE BEFORE MERGE: the doc screenshot sweep.
	@Inject
	private com.escapecrystalnotify.debug.screenshots.DocScreenshotSweep docScreenshots;
	@Inject
	private net.runelite.client.callback.ClientThread clientThread;

	private final DebugChangeLog changeLog = new DebugChangeLog();
	/** True while the panel is wanted; read on the client thread. */
	private volatile boolean enabled;
	/** Swing thread only. */
	private DebugPanel panel;
	private NavigationButton navigation;

	public void startUp()
	{
		refreshNavigation();
	}

	public void shutDown()
	{
		enabled = false;
		changeLog.reset();
		changeLog.clear();
		SwingUtilities.invokeLater(() ->
		{
			if (navigation != null) clientToolbar.removeNavigation(navigation);
			navigation = null;
			panel = null;
		});
	}

	/** Shows or hides the toolbar button to match debug mode and the "show debug panel" setting. */
	public void refreshNavigation()
	{
		boolean wanted = debugMode.isEnabled() && config.showDebugPanel();
		enabled = wanted;
		// Rows seen before the panel was hidden would otherwise all look changed when it comes back.
		if (!wanted) changeLog.reset();
		SwingUtilities.invokeLater(() -> showNavigation(wanted));
	}

	/**
	 * Runs once per game tick, after every monitor has updated and before notifications are sent, so a
	 * notification that is about to go out still shows as pending.
	 */
	public void onGameTick()
	{
		if (!enabled) return;
		DebugSnapshot snapshot = report.snapshot();
		List<DebugChangeLog.Change> changes = changeLog.record(snapshot);
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null) panel.update(snapshot, changes);
		});
	}

	private void showNavigation(boolean wanted)
	{
		if (!wanted)
		{
			if (navigation != null) clientToolbar.removeNavigation(navigation);
			return;
		}
		if (navigation == null)
		{
			panel = new DebugPanel(changeLog::getChanges, changeLog::clear,
				() -> clientThread.invoke(() -> docScreenshots.toggle(false)),
				() -> clientThread.invoke(() -> docScreenshots.toggle(true)));
			navigation = NavigationButton.builder().tooltip("Escape Crystal Notify Debug")
				.icon(ImageUtil.resizeCanvas(ImageUtil.resizeImage(ImageCache.INACTIVE_CRYSTAL, 16, 16, true), 16, 16))
				.priority(5).panel(panel).build(); // Same as the main panel, so the two buttons sit together (sorted by tooltip).
		}
		clientToolbar.addNavigation(navigation);
	}
}
