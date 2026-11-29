package com.escapecrystalnotify;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;

/** Item images used by the info box and entrance overlays, loaded the first time they are needed. */
@Singleton
public class ItemImages
{
	@Inject
	private ItemManager itemManager;

	private BufferedImage inactiveEscapeCrystalImage;
	private BufferedImage activeEscapeCrystalImage;
	private BufferedImage bankFillerImage;
	private BufferedImage giantStopwatchImage;
	private BufferedImage entranceOverlayImage;
	private BufferedImage entranceSixHourOverlayImage;

	public BufferedImage getInactiveEscapeCrystalImage()
	{
		if (inactiveEscapeCrystalImage == null)
		{
			inactiveEscapeCrystalImage = itemManager.getImage(ItemID.GAUNTLET_ESCAPE_CRYSTAL_HM);
		}
		return inactiveEscapeCrystalImage;
	}

	public BufferedImage getActiveEscapeCrystalImage()
	{
		if (activeEscapeCrystalImage == null)
		{
			activeEscapeCrystalImage = itemManager.getImage(ItemID.TOB_TELEPORT);
		}
		return activeEscapeCrystalImage;
	}

	private BufferedImage getBankFillerImage()
	{
		if (bankFillerImage == null)
		{
			bankFillerImage = itemManager.getImage(ItemID.BANK_FILLER);
		}
		return bankFillerImage;
	}

	private BufferedImage getGiantStopwatchImage()
	{
		if (giantStopwatchImage == null)
		{
			giantStopwatchImage = itemManager.getImage(ItemID.GIANT_STOPWATCH);
		}
		return giantStopwatchImage;
	}

	public BufferedImage getEntranceOverlayImage()
	{
		if (entranceOverlayImage == null)
		{
			entranceOverlayImage = combineItemImages(getActiveEscapeCrystalImage(), getBankFillerImage());
		}
		return entranceOverlayImage;
	}

	public BufferedImage getEntranceSixHourOverlayImage()
	{
		if (entranceSixHourOverlayImage == null)
		{
			entranceSixHourOverlayImage = getGiantStopwatchImage();
		}
		return entranceSixHourOverlayImage;
	}

	private static BufferedImage combineItemImages(BufferedImage... images)
	{
		BufferedImage backgroundImage = images[0];
		BufferedImage result = new BufferedImage(backgroundImage.getWidth(), backgroundImage.getHeight(), BufferedImage.TYPE_INT_ARGB);

		Graphics2D graphics = result.createGraphics();
		graphics.setComposite(AlphaComposite.SrcOver);
		graphics.drawImage(backgroundImage, 0, 0, null);

		for (int i = 1; i < images.length; i++)
		{
			graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.7f));
			graphics.drawImage(images[i], 0, 0, null);
		}

		graphics.dispose();

		return result;
	}
}
