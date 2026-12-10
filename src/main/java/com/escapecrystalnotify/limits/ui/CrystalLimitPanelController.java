package com.escapecrystalnotify.limits.ui;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.entrances.monitors.EntranceMonitor;
import com.escapecrystalnotify.util.ImageCache;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.api.Quest;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.ImageUtil;

/**
 * Creates the crystal limit side panel and its toolbar button, and keeps them in step with the settings
 * and the bosses nearby. Every change to the panel happens on the Swing thread.
 */
@Singleton
public class CrystalLimitPanelController
{
	@Inject
	private AreaTable table;
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private ClientToolbar clientToolbar;
	@Inject
	private ItemManager itemManager;
	@Inject
	private ImageCache images;
	@Inject
	private CrystalLimits limits;
	@Inject
	private EntranceMonitor entrance;

	private volatile boolean started;
	private volatile Set<Quest> completedQuests = Set.of();
	private volatile CrystalLimitPanel panel;
	private NavigationButton navigation;

	public void startUp()
	{
		started = true;
		entrance.setNearbyBossesListener(this::showNearbyBosses);
		refreshNavigation();
	}

	public void shutDown()
	{
		started = false;
		entrance.setNearbyBossesListener(null);
		SwingUtilities.invokeLater(() ->
		{
			if (navigation != null) clientToolbar.removeNavigation(navigation);
			panel = null;
			navigation = null;
		});
	}

	/** Shows or hides the toolbar button to match the "show side panel" setting. */
	public void refreshNavigation()
	{
		SwingUtilities.invokeLater(this::updateNavigation);
	}

	/** Redraws the panel after a crystal limit changes, or every limit when the key is null. */
	public void refreshLimits(String key)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null) panel.refresh(key);
		});
	}

	private void updateNavigation()
	{
		if (!started || !config.showSidePanel())
		{
			if (navigation != null) clientToolbar.removeNavigation(navigation);
			return;
		}
		if (navigation != null)
		{
			clientToolbar.addNavigation(navigation);
			return;
		}
		if (panel != null) return;
		CrystalLimitPanel created = new CrystalLimitPanel(limits, table.getAreas().getEncounters(), (id, label) -> itemManager.getImage(id).addTo(label));
		created.setNearbyBosses(entrance.getNearbyBosses());
		created.setCompletedQuests(completedQuests);
		panel = created;
		AsyncBufferedImage crystalIcon = images.getActiveCrystalItem();
		crystalIcon.onLoaded(() -> SwingUtilities.invokeLater(() ->
		{
			if (!started || panel != created) return; // The plugin was stopped or restarted while loading.
			navigation = NavigationButton.builder().tooltip("Escape Crystal Notify")
				.icon(ImageUtil.resizeCanvas(ImageUtil.resizeImage(crystalIcon, 16, 16, true), 16, 16))
				.priority(5).panel(created).build();
			if (config.showSidePanel()) clientToolbar.addNavigation(navigation);
		}));
	}

	/** Hides the bosses and raids whose quest is among these completed ones, and shows the rest again. */
	public void setCompletedQuests(Set<Quest> completedQuests)
	{
		Set<Quest> quests = Set.copyOf(completedQuests);
		this.completedQuests = quests;
		CrystalLimitPanel current = panel;
		if (current == null) return;
		SwingUtilities.invokeLater(() ->
		{
			if (panel == current) current.setCompletedQuests(quests);
		});
	}

	private void showNearbyBosses(Set<AreaDefinition> nearby)
	{
		CrystalLimitPanel current = panel;
		if (current == null) return;
		SwingUtilities.invokeLater(() ->
		{
			if (panel == current) current.setNearbyBosses(nearby);
		});
	}
}
