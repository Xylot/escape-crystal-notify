package com.escapecrystalnotify.util;

import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.ImageUtil;

/**
 * Every image the overlays and info box draw, unscaled or at the size a setting asks for. Images are
 * built the first time they are needed, and each keeps its most recent scaled copy until the scale changes.
 */
@Singleton
public class ImageCache
{
	/** The widget artwork, five times the size of a size-1 widget. Also drawn on the ground circle. */
	public static final BufferedImage ACTIVE_CRYSTAL = ImageUtil.loadImageResource(EscapeCrystalNotifyPlugin.class, "/escape-crystal-active.png");
	public static final BufferedImage INACTIVE_CRYSTAL = ImageUtil.loadImageResource(EscapeCrystalNotifyPlugin.class, "/escape-crystal-inactive.png");
	private static final double WIDGET_ARTWORK_SIZE = 5;

	private static final int MAX_SCALED_DIMENSION = 2048;

	@Inject
	private ItemManager itemManager;

	private volatile BufferedImage inactiveCrystalItem;
	private volatile AsyncBufferedImage activeCrystalItem;
	private volatile BufferedImage entranceIcon;
	/** Item images requested for copying or combining; usable only once their ID is in {@link #loaded}. */
	private final Map<Integer, AsyncBufferedImage> requested = new ConcurrentHashMap<>();
	private final Set<Integer> loaded = ConcurrentHashMap.newKeySet();
	/** The latest scaled copy of each image, by name. */
	private final Map<String, Scaled> scaled = new ConcurrentHashMap<>();

	/** The info box image while the crystal is switched off. RuneLite repaints it once it loads. */
	public BufferedImage getInactiveCrystalItem()
	{
		if (inactiveCrystalItem == null) inactiveCrystalItem = itemManager.getImage(ItemID.GAUNTLET_ESCAPE_CRYSTAL_HM);
		return inactiveCrystalItem;
	}

	/** The info box image while the crystal is switched on. RuneLite repaints it once it loads. */
	public AsyncBufferedImage getActiveCrystalItem()
	{
		if (activeCrystalItem == null) activeCrystalItem = itemManager.getImage(ItemID.TOB_TELEPORT);
		return activeCrystalItem;
	}

	/** The on-screen widget at a widget size setting, where 5 is the artwork's own size. */
	public BufferedImage getWidget(boolean active, int size)
	{
		return scaled(active ? "activeWidget" : "inactiveWidget", active ? ACTIVE_CRYSTAL : INACTIVE_CRYSTAL,
			Math.max(size, 1) / WIDGET_ARTWORK_SIZE);
	}

	/** The crystal-and-bank-filler entrance icon at this scale, or null while its item images load. */
	public BufferedImage getEntranceIcon(double scale)
	{
		if (entranceIcon == null)
		{
			BufferedImage crystal = loadedItem(ItemID.TOB_TELEPORT);
			BufferedImage filler = loadedItem(ItemID.BANK_FILLER);
			if (crystal == null || filler == null) return null;
			entranceIcon = combine(crystal, filler);
		}
		return scaled("entranceIcon", entranceIcon, scale);
	}

	/** The stopwatch shown on entrances near the six-hour logout, or null while it loads. */
	public BufferedImage getSixHourIcon(double scale)
	{
		BufferedImage stopwatch = loadedItem(ItemID.GIANT_STOPWATCH);
		return stopwatch == null ? null : scaled("sixHourIcon", stopwatch, scale);
	}

	private BufferedImage scaled(String name, BufferedImage source, double scale)
	{
		Scaled current = scaled.get(name);
		if (current == null || current.source != source || current.scale != scale)
		{
			current = new Scaled(source, scale, scale(source, scale));
			scaled.put(name, current);
		}
		return current.image;
	}

	/**
	 * Item images load in the background and stay blank until then. Anything copied from a blank
	 * image stays blank, so images built from items wait until loading has finished.
	 */
	private BufferedImage loadedItem(int itemId)
	{
		AsyncBufferedImage image = requested.computeIfAbsent(itemId, id ->
		{
			AsyncBufferedImage async = itemManager.getImage(id);
			async.onLoaded(() -> loaded.add(id));
			return async;
		});
		return loaded.contains(itemId) ? image : null;
	}

	/**
	 * Returns a bilinear-scaled ARGB copy, even at scale 1: the active widget draws its text onto a copy
	 * of the same type, and a loaded resource's own type can be one that new images cannot use.
	 */
	static BufferedImage scale(BufferedImage image, double scale)
	{
		double safeScale = Math.max(0.01, scale);
		int width = Math.max(1, Math.min(MAX_SCALED_DIMENSION, (int) (safeScale * image.getWidth())));
		int height = Math.max(1, Math.min(MAX_SCALED_DIMENSION, (int) (safeScale * image.getHeight())));
		double scaleX = width / (double) image.getWidth();
		double scaleY = height / (double) image.getHeight();
		// Preserve exact scale factors when unclamped so pixel output matches AffineTransformOp directly.
		boolean clamped = width != (int) (safeScale * image.getWidth()) || height != (int) (safeScale * image.getHeight());
		BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		AffineTransformOp scaleOp = new AffineTransformOp(
			AffineTransform.getScaleInstance(clamped ? scaleX : safeScale, clamped ? scaleY : safeScale),
			AffineTransformOp.TYPE_BILINEAR);
		return scaleOp.filter(image, result);
	}

	private static BufferedImage combine(BufferedImage background, BufferedImage overlay)
	{
		BufferedImage result = new BufferedImage(background.getWidth(), background.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = result.createGraphics();
		graphics.setComposite(AlphaComposite.SrcOver);
		graphics.drawImage(background, 0, 0, null);
		graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.7f));
		graphics.drawImage(overlay, 0, 0, null);
		graphics.dispose();
		return result;
	}

	@RequiredArgsConstructor
	private static final class Scaled
	{
		final BufferedImage source;
		final double scale;
		final BufferedImage image;

	}
}
