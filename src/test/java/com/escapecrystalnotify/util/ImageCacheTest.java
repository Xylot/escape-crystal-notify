package com.escapecrystalnotify.util;

import com.escapecrystalnotify.CrystalTestSupport;
import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.PluginTestSupport;
import com.escapecrystalnotify.crystal.overlays.widget.ActiveCrystalOverlay;
import com.escapecrystalnotify.crystal.overlays.widget.InactiveCrystalOverlay;
import com.escapecrystalnotify.util.ImageCache;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.util.AsyncBufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;

public class ImageCacheTest
{
	@Test
	public void widgetsKeepTheirScaledCopyUntilTheSizeChanges()
	{
		ImageCache cache = new ImageCache();
		BufferedImage size4 = cache.getWidget(true, 4);
		assertSame(size4, cache.getWidget(true, 4));
		assertEquals((int) (0.8 * ImageCache.ACTIVE_CRYSTAL.getHeight()), size4.getHeight());
		BufferedImage size2 = cache.getWidget(true, 2);
		assertNotSame(size4, size2);
		assertNotSame("Active and inactive keep separate copies", size2, cache.getWidget(false, 2));
		assertSame(size2, cache.getWidget(true, 2));
		assertEquals("Sizes below 1 draw at size 1", cache.getWidget(true, 1).getHeight(), cache.getWidget(true, 0).getHeight());
	}

	@Test
	public void scalingMatchesTheOverlaysPreviousCodePixelForPixel()
	{
		for (double scale : new double[]{0.1, 0.2, 0.8, 1, 1.5})
		{
			BufferedImage expected = previousScaleImage(ImageCache.ACTIVE_CRYSTAL, scale);
			BufferedImage actual = ImageCache.scale(ImageCache.ACTIVE_CRYSTAL, scale);
			assertNotSame("A copy even at scale 1", ImageCache.ACTIVE_CRYSTAL, actual);
			assertEquals(BufferedImage.TYPE_INT_ARGB, actual.getType());
			assertEquals(expected.getWidth(), actual.getWidth());
			assertEquals(expected.getHeight(), actual.getHeight());
			for (int x = 0; x < expected.getWidth(); x++)
				for (int y = 0; y < expected.getHeight(); y++)
					assertEquals("scale " + scale, expected.getRGB(x, y), actual.getRGB(x, y));
		}
	}

	@Test
	public void entranceIconsWaitForTheirItemImagesToLoad() throws Exception
	{
		FakeItems items = new FakeItems();
		ImageCache cache = new ImageCache();
		field(ImageCache.class, "itemManager").set(cache, items.manager);

		assertNull(cache.getEntranceIcon(1));
		assertNull(cache.getSixHourIcon(1));
		items.load(ItemID.TOB_TELEPORT, Color.RED);
		assertNull("The bank filler is still loading", cache.getEntranceIcon(1));
		items.load(ItemID.BANK_FILLER, Color.BLUE);
		items.load(ItemID.GIANT_STOPWATCH, Color.GREEN);

		BufferedImage icon = cache.getEntranceIcon(1);
		assertNotNull(icon);
		assertNotEquals("Not blank", 0, icon.getRGB(5, 5) >>> 24);
		assertSame(icon, cache.getEntranceIcon(1));
		assertEquals(18, cache.getEntranceIcon(0.5).getWidth());
		assertEquals(Color.GREEN.getRGB(), cache.getSixHourIcon(1).getRGB(5, 5));
		assertEquals(72, cache.getSixHourIcon(2).getWidth());
	}

	@Test
	public void bothWidgetsRenderAtEverySize() throws Exception
	{
		EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
		int[] size = {1};
		EscapeCrystalNotifyConfig config = new EscapeCrystalNotifyConfig()
		{
			@Override public boolean alwaysDisplayOnScreenWidget() { return true; }
			@Override public boolean requireHardcoreAccountType() { return false; }
			@Override public int activeCrystalWidgetScale() { return size[0]; }
			@Override public int inactiveCrystalWidgetScale() { return size[0]; }
		};
		PluginTestSupport.set(plugin, "config", config);
		ImageCache images = PluginTestSupport.images(plugin);
		ActiveCrystalOverlay active = construct(ActiveCrystalOverlay.class, plugin, config, PluginTestSupport.crystal(plugin),
			PluginTestSupport.visibility(plugin), PluginTestSupport.statusText(plugin), images);
		InactiveCrystalOverlay inactive = construct(InactiveCrystalOverlay.class, plugin, config, PluginTestSupport.crystal(plugin),
			PluginTestSupport.visibility(plugin), images);
		for (size[0] = 1; size[0] <= 6; size[0]++)
		{
			int expectedHeight = (int) (size[0] / 5.0 * ImageCache.ACTIVE_CRYSTAL.getHeight());
			CrystalTestSupport.updateState(plugin, s -> s.withPlayer(true).active(true).inactivityTicks(100).expectedTicksUntilTeleport(50));
			assertEquals("active size " + size[0], expectedHeight, render(active).height);
			CrystalTestSupport.updateState(plugin, s -> s.active(false));
			assertEquals("inactive size " + size[0], expectedHeight, render(inactive).height);
		}
	}

	/**
	 * A real ItemManager, built without its constructor (which needs a running client), whose image
	 * cache hands out item images that stay blank until the test marks them loaded, like RuneLite's.
	 */
	private static final class FakeItems
	{
		final Map<Integer, AsyncBufferedImage> images = new HashMap<>();
		final ItemManager manager;

		FakeItems() throws Exception
		{
			manager = allocate(ItemManager.class);
			LoadingCache<Object, AsyncBufferedImage> cache = CacheBuilder.newBuilder().build(new CacheLoader<Object, AsyncBufferedImage>()
			{
				@Override
				public AsyncBufferedImage load(Object key) throws Exception
				{
					return image(field(key.getClass(), "itemId").getInt(key));
				}
			});
			field(ItemManager.class, "itemImages").set(manager, cache);
		}

		AsyncBufferedImage image(int itemId)
		{
			return images.computeIfAbsent(itemId, id -> new AsyncBufferedImage(null, 36, 32, BufferedImage.TYPE_INT_ARGB));
		}

		void load(int itemId, Color color)
		{
			AsyncBufferedImage image = image(itemId);
			Graphics2D graphics = image.createGraphics();
			graphics.setColor(color);
			graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
			graphics.dispose();
			image.loaded();
		}
	}

	private static Dimension render(Overlay overlay)
	{
		Graphics2D graphics = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB).createGraphics();
		try
		{
			Dimension size = overlay.render(graphics);
			assertNotNull(size);
			return size;
		}
		finally
		{
			graphics.dispose();
		}
	}

	private static <T> T construct(Class<T> type, Object... arguments) throws Exception
	{
		Constructor<?> constructor = type.getDeclaredConstructors()[0];
		constructor.setAccessible(true);
		return type.cast(constructor.newInstance(arguments));
	}

	/** Builds a test double without running ItemManager's constructor, which needs a running client. */
	private static <T> T allocate(Class<T> type) throws Exception
	{
		Field unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		unsafeField.setAccessible(true);
		Object unsafe = unsafeField.get(null);
		return type.cast(unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, type));
	}

	private static Field field(Class<?> type, String name) throws Exception
	{
		Field field = type.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}

	/** The scaling code the four overlays each had before they shared the image cache. */
	private static BufferedImage previousScaleImage(BufferedImage image, double scale)
	{
		BufferedImage scaledImage = new BufferedImage((int) (scale * image.getWidth()), (int) (scale * image.getHeight()),
			BufferedImage.TYPE_INT_ARGB);
		AffineTransform at = new AffineTransform();
		at.scale(scale, scale);
		return new AffineTransformOp(at, AffineTransformOp.TYPE_BILINEAR).filter(image, scaledImage);
	}
}
