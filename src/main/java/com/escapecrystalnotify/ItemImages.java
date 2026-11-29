package com.escapecrystalnotify;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.AsyncBufferedImage;

/** Item images used by the info box and entrance overlays, loaded the first time they are needed. */
@Singleton
public class ItemImages
{
	@Inject
	private ItemManager itemManager;

	private BufferedImage inactiveEscapeCrystalImage;
	private BufferedImage activeEscapeCrystalImage;
	private BufferedImage entranceOverlayImage;
	/** Images requested for copying or combining; usable only once their ID is in {@link #loaded}. */
	private final Map<Integer, AsyncBufferedImage> requested = new ConcurrentHashMap<>();
	private final Set<Integer> loaded = ConcurrentHashMap.newKeySet();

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

	/** The crystal with a faded bank filler over it, or null while either image is still loading. */
	public BufferedImage getEntranceOverlayImage()
	{
		if (entranceOverlayImage == null)
		{
			BufferedImage crystal = loadedImage(ItemID.TOB_TELEPORT);
			BufferedImage filler = loadedImage(ItemID.BANK_FILLER);
			if (crystal == null || filler == null) return null;
			entranceOverlayImage = combineItemImages(crystal, filler);
		}
		return entranceOverlayImage;
	}

	/** The giant stopwatch, or null while it is still loading. */
	public BufferedImage getEntranceSixHourOverlayImage()
	{
		return loadedImage(ItemID.GIANT_STOPWATCH);
	}

	/**
	 * Item images load in the background and stay blank until then. Anything copied from a blank
	 * image stays blank, so callers that copy or combine get null until loading has finished.
	 */
	private BufferedImage loadedImage(int itemId)
	{
		AsyncBufferedImage image = requested.computeIfAbsent(itemId, id ->
		{
			AsyncBufferedImage async = itemManager.getImage(id);
			async.onLoaded(() -> loaded.add(id));
			return async;
		});
		return loaded.contains(itemId) ? image : null;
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
