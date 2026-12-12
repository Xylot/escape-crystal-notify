package com.escapecrystalnotify.crystal.overlays.inventory;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.CrystalStatusText;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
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
	// Visual center cached for the last rendered text so TextLayout is not allocated every frame.
	private String measuredText;
	private Font measuredFont;
	private FontRenderContext measuredFrc;
	private double measuredVisualCenter;
	/** Texts measured so far, for tests. */
	int textMeasurements;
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
		String infoText = statusText.getItemModelDisplayText(format, config.inventoryInactivityTimeFormat(),
			config.inventoryTimeExpiredText(), config.inventoryPendingTeleportText());
		if (infoText == null || infoText.isEmpty()) return;
		Color color = statusText.getItemModelDisplayTextColor(format);
		if (color.getAlpha() == 0) return;

		Font font = graphics.getFont();
		FontMetrics metrics = graphics.getFontMetrics(font);
		double visualCenter = visualCenter(infoText, font, graphics.getFontRenderContext(), metrics);
		int textAscent = metrics.getAscent();
		int textDescent = metrics.getDescent();

		// Center the rendered glyph (including its 1px shadow) on the crystal sprite, which sits slightly left of the slot center.
		int xDrawLocation = modelBounds.x + (int) Math.round(modelBounds.getWidth() / 2.0 - 3.0 - visualCenter);
		int yDrawLocation = modelBounds.y + (int) (modelBounds.getHeight() - (textAscent + (modelBounds.getHeight() - (textAscent + textDescent))) / 3);
		renderText(graphics, infoText, color, xDrawLocation, yDrawLocation);
	}

	private double visualCenter(String text, Font font, FontRenderContext frc, FontMetrics metrics)
	{
		if (!text.equals(measuredText) || !font.equals(measuredFont) || !frc.equals(measuredFrc))
		{
			Rectangle2D textBounds = new TextLayout(text, font, frc).getBounds();
			measuredVisualCenter = textBounds.getWidth() > 0
				? textBounds.getX() + textBounds.getWidth() / 2.0
				: metrics.stringWidth(text) / 2.0;
			measuredText = text;
			measuredFont = font;
			measuredFrc = frc;
			textMeasurements++;
		}
		return measuredVisualCenter;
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
