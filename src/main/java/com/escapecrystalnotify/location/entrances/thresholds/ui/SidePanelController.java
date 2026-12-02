package com.escapecrystalnotify.location.entrances.thresholds.ui;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.location.entrances.monitors.EntranceMonitor;
import com.escapecrystalnotify.location.entrances.thresholds.WarningThresholds;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import com.escapecrystalnotify.util.ImageCache;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.ImageUtil;

/**
 * Creates the warning threshold side panel and its toolbar button, and keeps them in step with the settings
 * and the bosses nearby. Every change to the panel happens on the Swing thread.
 */
@Singleton
public class SidePanelController
{
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private ClientToolbar clientToolbar;
	@Inject
	private ItemManager itemManager;
	@Inject
	private ImageCache images;
	@Inject
	private WarningThresholds thresholds;
	@Inject
	private EntranceMonitor entrance;

	private WarningThresholdPanel panel;
	private NavigationButton navigation;

	public void startUp()
	{
		WarningThresholdPanel created = new WarningThresholdPanel(thresholds, (id, label) -> itemManager.getImage(id).addTo(label));
		created.setNearbyBosses(entrance.getNearbyBosses());
		panel = created;
		entrance.setNearbyBossesListener(this::showNearbyBosses);
		AsyncBufferedImage crystalIcon = images.getActiveCrystalItem();
		crystalIcon.onLoaded(() -> SwingUtilities.invokeLater(() ->
		{
			if (panel != created) return; // The plugin was stopped or restarted while loading.
			navigation = NavigationButton.builder().tooltip("Escape Crystal Notify")
				.icon(ImageUtil.resizeCanvas(ImageUtil.resizeImage(crystalIcon, 16, 16, true), 16, 16))
				.priority(5).panel(created).build();
			updateNavigation();
		}));
	}

	public void shutDown()
	{
		entrance.setNearbyBossesListener(null);
		if (navigation != null) clientToolbar.removeNavigation(navigation);
		panel = null;
		navigation = null;
	}

	/** Shows or hides the toolbar button to match the "show side panel" setting. */
	public void refreshNavigation()
	{
		SwingUtilities.invokeLater(this::updateNavigation);
	}

	/** Redraws the panel after a threshold setting changes, or every threshold when the key is null. */
	public void refreshThresholds(String key)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null) panel.refresh(key);
		});
	}

	private void updateNavigation()
	{
		if (navigation == null) return;
		if (config.showSidePanel())
		{
			clientToolbar.addNavigation(navigation);
		}
		else
		{
			clientToolbar.removeNavigation(navigation);
		}
	}

	private void showNearbyBosses(Set<RegionDefinition> nearby)
	{
		WarningThresholdPanel current = panel;
		if (current == null) return;
		SwingUtilities.invokeLater(() ->
		{
			if (panel == current) current.setNearbyBosses(nearby);
		});
	}
}
