package com.escapecrystalnotify.crystal.overlays.inventory;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import javax.inject.Inject;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;
import net.runelite.client.ui.overlay.components.TextComponent;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.ImageUtil;

public class InventoryOverlay extends WidgetItemOverlay
{
	private final EscapeCrystalNotifyConfig config;
	private final CrystalMonitor crystal;
	private final AccountMonitor account;
	private final CrystalVisibility visibility;
	private final CrystalStatusText statusText;
	private final ItemManager itemManager;
	private final Cache<Integer, Image> fillCache;
	private final TextComponent textComponent = new TextComponent();
	private volatile AsyncBufferedImage crystalSprite;
	private volatile boolean crystalSpriteLoaded;

	@Inject
	public InventoryOverlay(ItemManager itemManager, EscapeCrystalNotifyConfig config, CrystalMonitor crystal,
		AccountMonitor account, CrystalVisibility visibility, CrystalStatusText statusText)
	{
		this.itemManager = itemManager;
		this.config = config;
		this.crystal = crystal;
		this.account = account;
		this.visibility = visibility;
		this.statusText = statusText;

		showOnInventory();
		showOnEquipment();

		fillCache = CacheBuilder.newBuilder().concurrencyLevel(1).maximumSize(32).build();
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem widgetItem)
	{
		if (itemId != ItemID.TOB_TELEPORT)
		{
			return;
		}

		// Not isShown: the non-hardcore highlight is for exactly the accounts the hardcore-only setting turns off.
		if (!visibility.isInDisplayArea(CrystalVisibility.Category.ALWAYS_WHEN_EVERYWHERE, config.alwaysDisplayInventory())) return;

		boolean shouldRenderMainDisplay = visibility.isShown(CrystalVisibility.Category.ALWAYS_WHEN_EVERYWHERE, config.enableInventoryDisplay(), true);

		boolean shouldRenderNonHardcoreHighlight = !account.isAccountTypeEnabled() &&
			config.enableNonHardcoreInventoryHighlight() && !account.isHardcoreAccountType();

		if (!shouldRenderMainDisplay && !shouldRenderNonHardcoreHighlight)
		{
			return;
		}

		final Rectangle bounds = widgetItem.getCanvasBounds();

		if (shouldRenderMainDisplay)
		{
			graphics.setFont(FontManager.getRunescapeSmallFont());
			renderHighlight(graphics, bounds, config.inventoryOverlayType(), crystal.getState().isActive()
				? config.inventoryActiveFillColor() : config.inventoryInactiveFillColor());
			renderCrystalModelSubtext(graphics, bounds);
			renderCrystalModelInfoText(graphics, bounds);
		}
		else if (shouldRenderNonHardcoreHighlight)
		{
			renderHighlight(graphics, bounds, config.nonHardcoreInventoryOverlayType(), crystal.getState().isActive()
				? config.nonHardcoreInventoryActiveFillColor() : config.nonHardcoreInventoryInactiveFillColor());
		}
	}

	private void renderCrystalModelSubtext(Graphics2D graphics, Rectangle modelBounds)
	{
		boolean active = crystal.getState().isActive();
		String text = active ? config.inventoryActiveText() : config.inventoryInactiveText();
		if (text.isEmpty()) return;
		renderText(graphics, text, active ? config.inventoryActiveTextColor() : config.inventoryInactiveTextColor(),
			modelBounds.x - 1, modelBounds.y + 35);
	}

	private void renderHighlight(Graphics2D graphics, Rectangle modelBounds,
		EscapeCrystalNotifyConfig.ModelOverlayType type, Color color)
	{
		if (type == EscapeCrystalNotifyConfig.ModelOverlayType.DISABLED || color.getAlpha() == 0) return;
		switch (type)
		{
			case ITEM_FILL:
			{
				Image image = getCrystalFillImage(color);
				if (image != null) graphics.drawImage(image, modelBounds.x, modelBounds.y, null);
				break;
			}
			case BACKGROUND_FILL:
			{
				graphics.setColor(color);
				graphics.fill(modelBounds);
				break;
			}
			default:
		}
	}

	Image getCrystalFillImage(Color color)
	{
		int key = color.getRGB();
		Image image = fillCache.getIfPresent(key);
		if (image == null)
		{
			AsyncBufferedImage sprite = itemManager.getImage(ItemID.TOB_TELEPORT, 1, false);
			if (sprite != crystalSprite)
			{
				crystalSprite = sprite;
				crystalSpriteLoaded = false;
				sprite.onLoaded(() ->
				{
					if (crystalSprite == sprite)
					{
						crystalSpriteLoaded = true;
						fillCache.invalidateAll();
					}
				});
			}
			if (!crystalSpriteLoaded) return null;
			image = ImageUtil.fillImage(sprite, color);
			fillCache.put(key, image);
		}
		return image;
	}

	private void renderCrystalModelInfoText(Graphics2D graphics, Rectangle modelBounds)
	{
		// Avoid flashing "Missing" on top of a crystal picked up before the next game tick updates CrystalState.
		if (!crystal.getState().isWithPlayer()) return;
		EscapeCrystalNotifyConfig.OverlayDisplayType format = config.inventoryDisplayFormat();
		String infoText = statusText.getItemModelDisplayText(format, config.inventoryInactivityTimeFormat(), config.inventoryTimeExpiredText());
		if (infoText.isEmpty()) return;
		Color color = statusText.getItemModelDisplayTextColor(format);
		if (color.getAlpha() == 0) return;

		FontMetrics metrics = graphics.getFontMetrics(graphics.getFont());

		int textWidth = metrics.stringWidth(infoText);
		int textAscent = metrics.getAscent();
		int textDescent = metrics.getDescent();

		int xDrawLocation = modelBounds.x + (int) (modelBounds.getWidth() - textWidth) / 2 - 2;
		int yDrawLocation = modelBounds.y +  (int) (modelBounds.getHeight() - (textAscent + (modelBounds.getHeight() - (textAscent + textDescent))) / 3);
		renderText(graphics, infoText, color, xDrawLocation, yDrawLocation);
	}

	private void renderText(Graphics2D graphics, String text, Color color, int x, int y)
	{
		if (color.getAlpha() == 0) return;
		textComponent.setPosition(x, y);
		textComponent.setText(text);
		textComponent.setColor(color);
		textComponent.render(graphics);
	}
}
