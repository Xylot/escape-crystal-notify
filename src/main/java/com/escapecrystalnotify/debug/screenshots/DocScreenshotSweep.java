package com.escapecrystalnotify.debug.screenshots;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.infobox.CrystalInfoBox;
import com.escapecrystalnotify.crystal.overlays.inventory.InventoryOverlay;
import com.escapecrystalnotify.crystal.overlays.model.Crystal3d;
import com.escapecrystalnotify.crystal.overlays.player.PlayerOutlineOverlay;
import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.RuneLite;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.infobox.InfoBoxOverlay;

/**
 * DELETE BEFORE MERGE. Steps through {@link DocShots#ALL}: applies each shot's settings and crystal state, waits a
 * few game ticks for every display to catch up, and saves the next frame with where its subject was drawn. Writes
 * a manifest.json beside the frames for scripts/docs-screenshots/crop.py. Puts every setting it touched back when
 * it finishes, is cancelled, or the plugin stops. Runs on the client thread, except the file writes.
 */
@Slf4j
@Singleton
public class DocScreenshotSweep
{
	/** Game ticks to wait after changing settings: the info box and 3D crystal update on the tick. */
	private static final int SETTLE_TICKS = 3;

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private ConfigManager configManager;
	@Inject
	private DrawManager drawManager;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private CrystalMonitor crystal;
	@Inject
	private LocationMonitor location;
	@Inject
	private DebugMode debugMode;

	private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
	private final ExecutorService writer = Executors.newSingleThreadExecutor();

	// The plugin's own overlay instances, which are not singletons.
	private InventoryOverlay inventoryOverlay;
	private Overlay activeWidget;
	private Overlay inactiveWidget;
	private PlayerOutlineOverlay playerOverlay;
	private Crystal3d crystal3d;

	// Client thread only.
	private Map<String, String> savedSettings;
	private File runDir;
	private List<Map<String, Object>> manifest;
	private int index;
	private List<DocShot> shots;
	private int ticksToWait = -1;
	private boolean awaitingFrame;

	public void setOverlays(InventoryOverlay inventoryOverlay, Overlay activeWidget, Overlay inactiveWidget,
		PlayerOutlineOverlay playerOverlay, Crystal3d crystal3d)
	{
		this.inventoryOverlay = inventoryOverlay;
		this.activeWidget = activeWidget;
		this.inactiveWidget = inactiveWidget;
		this.playerOverlay = playerOverlay;
		this.crystal3d = crystal3d;
	}

	public boolean isRunning()
	{
		return savedSettings != null;
	}

	/**
	 * Starts a sweep, or cancels the one running whichever button started it. Equipment takes only the inventory
	 * shots, with the worn equipment tab open and the crystal worn. Call on the client thread.
	 */
	public void toggle(boolean equipment)
	{
		if (isRunning())
		{
			finish("Doc screenshots cancelled after " + manifest.size() + " shots.");
			return;
		}
		if (!debugMode.isDeveloperMode()) return;
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			chat("Log in before taking doc screenshots.");
			return;
		}
		if (location.getState().isInSafeRegion())
		{
			chat("Doc screenshots: stand outside a safe region, or most displays stay hidden.");
			return;
		}
		// The crystal item is cropped to wherever it was drawn last, so the tab it is shown in must be the one open.
		Widget tab = client.getWidget(equipment ? InterfaceID.Wornitems.UNIVERSE : InterfaceID.Inventory.ITEMS);
		if (tab == null || tab.isHidden())
		{
			chat(equipment ? "Open the worn equipment tab, wearing the crystal, before taking the equipment screenshots."
				: "Open the inventory tab, carrying the crystal, before taking the doc screenshots.");
			return;
		}
		shots = equipment ? DocShots.EQUIPMENT : DocShots.ALL;

		runDir = new File(new File(RuneLite.SCREENSHOT_DIR, "escape-crystal-notify-docs"),
			LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")));
		if (!runDir.mkdirs())
		{
			chat("Doc screenshots: could not create " + runDir);
			return;
		}
		savedSettings = new LinkedHashMap<>();
		for (String key : DocShots.touchedKeys(shots))
		{
			savedSettings.put(key, configManager.getConfiguration(EscapeCrystalNotifyConfig.GROUP, key));
		}
		manifest = new ArrayList<>();
		index = 0;
		chat("Taking " + shots.size() + (equipment ? " equipment" : "") + " doc screenshots. Leave the mouse and camera still; press the button again to cancel.");
		applyCurrent();
	}

	/** Called by the plugin each game tick. */
	public void onGameTick()
	{
		if (!isRunning() || awaitingFrame || ticksToWait < 0) return;
		if (ticksToWait-- > 0) return;
		awaitingFrame = true;
		DocShot shot = shots.get(index);
		drawManager.requestNextFrameListener(image -> capture(shot, image));
	}

	/** Puts the settings back when the plugin stops mid-sweep. */
	public void shutDown()
	{
		if (isRunning()) finish(null);
	}

	private void applyCurrent()
	{
		DocShot shot = shots.get(index);
		Map<String, Object> settings = new LinkedHashMap<>(DocShots.BASE_SETTINGS);
		settings.putAll(shot.getSettings());
		settings.forEach(this::set);
		crystal.setStateOverride(DocShots.STATES.get(shot.getState()));
		ticksToWait = SETTLE_TICKS;
	}

	/** Runs on the client thread as the frame is drawn; the image is only valid until this returns. */
	private void capture(DocShot shot, Image frame)
	{
		awaitingFrame = false;
		if (!isRunning()) return;

		BufferedImage copy = new BufferedImage(frame.getWidth(null), frame.getHeight(null), BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = copy.createGraphics();
		graphics.drawImage(frame, 0, 0, null);
		graphics.dispose();

		Rectangle bounds = targetBounds(shot);
		Map<String, Object> entry = new LinkedHashMap<>();
		entry.put("name", shot.getName());
		entry.put("group", shot.getGroup());
		entry.put("target", shot.getTarget().name());
		entry.put("state", shot.getState());
		entry.put("file", shot.getName() + ".png");
		entry.put("bounds", bounds == null ? null : Map.of("x", bounds.x, "y", bounds.y, "width", bounds.width, "height", bounds.height));
		entry.put("canvas", Map.of("width", client.getCanvasWidth(), "height", client.getCanvasHeight()));
		entry.put("image", Map.of("width", copy.getWidth(), "height", copy.getHeight()));
		Map<String, String> settings = new LinkedHashMap<>();
		shot.getSettings().forEach((key, value) -> settings.put(key, asConfigValue(value)));
		entry.put("settings", settings);
		manifest.add(entry);
		if (bounds == null) log.warn("Doc screenshot {}: nothing to crop to", shot.getName());

		File file = new File(runDir, shot.getName() + ".png");
		writer.execute(() -> write(copy, file));

		index++;
		if (index >= shots.size())
		{
			finish("Doc screenshots saved to " + runDir);
			return;
		}
		applyCurrent();
	}

	private Rectangle targetBounds(DocShot shot)
	{
		switch (shot.getTarget())
		{
			case CRYSTAL_ITEM:
				return inventoryOverlay == null ? null : inventoryOverlay.getLastCrystalBounds();
			case WIDGET:
				return union(boundsOf(activeWidget), boundsOf(inactiveWidget));
			case INFO_BOX:
			{
				Rectangle[] found = new Rectangle[1];
				// getOverlays is not public; anyMatch walks the same list.
				overlayManager.anyMatch(overlay ->
				{
					if (overlay instanceof InfoBoxOverlay && ((InfoBoxOverlay) overlay).getInfoBoxes().stream()
						.anyMatch(box -> box instanceof CrystalInfoBox))
					{
						found[0] = boundsOf(overlay);
					}
					return false;
				});
				return found[0];
			}
			case PLAYER:
			{
				Player player = client.getLocalPlayer();
				Shape hull = player == null ? null : player.getConvexHull();
				Rectangle bounds = hull == null ? null : hull.getBounds();
				// Only the display the shot turns on: the others' last bounds are left over from earlier shots.
				if (Boolean.TRUE.equals(shot.getSettings().get("enableCrystal3d")) && crystal3d != null)
				{
					bounds = union(bounds, crystal3d.canvasBounds());
				}
				if (Boolean.TRUE.equals(shot.getSettings().get("enablePlayerCircle")) && playerOverlay != null)
				{
					Rectangle circle = playerOverlay.getLastGroundCircleBounds();
					bounds = union(bounds, circle == null ? null : new Rectangle(circle));
				}
				return bounds;
			}
			default:
				return null;
		}
	}

	private static Rectangle boundsOf(Overlay overlay)
	{
		if (overlay == null) return null;
		Rectangle bounds = overlay.getBounds();
		return bounds == null || bounds.isEmpty() ? null : new Rectangle(bounds);
	}

	private static Rectangle union(Rectangle a, Rectangle b)
	{
		if (a == null) return b;
		if (b == null) return a;
		return a.union(b);
	}

	private void finish(String message)
	{
		crystal.setStateOverride(null);
		savedSettings.forEach((key, value) ->
		{
			if (value == null) configManager.unsetConfiguration(EscapeCrystalNotifyConfig.GROUP, key);
			else configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, key, value);
		});
		savedSettings = null;
		ticksToWait = -1;
		awaitingFrame = false;

		List<Map<String, Object>> entries = manifest;
		File manifestFile = new File(runDir, "manifest.json");
		writer.execute(() ->
		{
			try (Writer out = Files.newBufferedWriter(manifestFile.toPath(), StandardCharsets.UTF_8))
			{
				gson.toJson(entries, out);
			}
			catch (IOException e)
			{
				log.warn("Could not write {}", manifestFile, e);
			}
		});
		if (message != null) chat(message);
	}

	/** Null puts the setting back to its default. */
	private void set(String key, Object value)
	{
		if (value == null) configManager.unsetConfiguration(EscapeCrystalNotifyConfig.GROUP, key);
		else configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, key, asConfigValue(value));
	}

	/** As ConfigManager stores them. */
	private static String asConfigValue(Object value)
	{
		if (value == null) return "(default)";
		if (value instanceof Enum) return ((Enum<?>) value).name();
		if (value instanceof java.awt.Color) return String.valueOf(((java.awt.Color) value).getRGB());
		return String.valueOf(value);
	}

	private static void write(BufferedImage image, File file)
	{
		try
		{
			ImageIO.write(image, "png", file);
		}
		catch (IOException e)
		{
			log.warn("Could not write {}", file, e);
		}
	}

	private void chat(String message)
	{
		client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", message, null);
	}
}
