package com.escapecrystalnotify.crystal.overlays.infobox;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import com.escapecrystalnotify.util.ImageCache;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;

/** Adds, swaps and removes the crystal info box each game tick. */
@Singleton
public class InfoBoxController
{
	@Inject
	private EscapeCrystalNotifyPlugin plugin;
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private InfoBoxManager infoBoxManager;
	@Inject
	private ImageCache images;
	@Inject
	private CrystalStatusText statusText;
	@Inject
	private CrystalMonitor crystal;
	@Inject
	private AccountMonitor account;
	@Inject
	private CrystalVisibility visibility;

	private CrystalInfoBox activeInfoBox;

	/**
	 * Keeps the info box registered while it is switched on for this account. Where it shows is the box's own
	 * check, made each frame, so it can hide outside warning regions without being removed and added again.
	 */
	public void update()
	{
		if (config.enableInfoBox() && account.isAccountTypeEnabled())
		{
			createInfoBox();
		}
		else
		{
			removeInfoBoxes();
		}
	}

	private void createInfoBox()
	{
		boolean active = crystal.getState().isInactivityTeleportActive();
		int imageId = active ? ItemID.TOB_TELEPORT : ItemID.GAUNTLET_ESCAPE_CRYSTAL_HM;
		BufferedImage image = active ? images.getActiveCrystalItem() : images.getInactiveCrystalItem();

		if (infoBoxManager.getInfoBoxes().contains(this.activeInfoBox))
		{
			if (this.activeInfoBox.imageId != imageId)
			{
				this.activeInfoBox.setImage(image);
				this.activeInfoBox.imageId = imageId;
				infoBoxManager.updateInfoBoxImage(this.activeInfoBox);
			}
			return;
		}

		this.activeInfoBox = new CrystalInfoBox(imageId, image, plugin, config, statusText, visibility);
		infoBoxManager.addInfoBox(this.activeInfoBox);
	}

	public void removeInfoBoxes()
	{
		infoBoxManager.removeIf(b -> b instanceof CrystalInfoBox);
		this.activeInfoBox = null;
	}
}
