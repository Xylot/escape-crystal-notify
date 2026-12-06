package com.escapecrystalnotify.crystal.overlays.model;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.crystal.monitors.CrystalState;
import com.escapecrystalnotify.crystal.overlays.CrystalVisibility;
import com.escapecrystalnotify.util.SceneBounds;
import java.awt.Color;
import java.util.Arrays;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.JagexColor;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.Player;
import net.runelite.api.RuneLiteObject;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.gameval.ItemID;
import static com.escapecrystalnotify.crystal.overlays.model.CrystalDefaults.*;

public class Crystal3d
{
	private final Client client;
	private final EscapeCrystalNotifyConfig config;
	private final CrystalVisibility visibility;
	private RuneLiteObject crystal;
	private Model model;
	private CrystalFill crystalFill;
	private int modelSize;
	private short modelColor;
	private long lastFrame;
	private long nextModelAttempt;
	private double rotation;
	private double bobPhase;
	private boolean carried, active;
	private double inactivityFraction = 1, hitpointsFraction = 1, prayerFraction = 1;
	private Color convertedFrom;
	private short convertedColor;
	private final CrystalClearance clearance = new CrystalClearance();

	@Inject
	public Crystal3d(Client client, EscapeCrystalNotifyConfig config, CrystalVisibility visibility)
	{
		this.client = client;
		this.config = config;
		this.visibility = visibility;
	}

	/** Takes the crystal's carried, active and time-left state from this tick's snapshot. */
	public void updateState(CrystalState state)
	{
		updateState(state.isWithPlayer(), state.isActive(), state.getExpectedTicksUntilTeleport(), state.getInactivityTicks());
	}

	public void updateState(boolean carried, boolean active, int remainingTicks, int totalTicks)
	{
		this.carried = carried;
		this.active = active;
		inactivityFraction = CrystalFill.fraction(carried, active, remainingTicks, totalTicks);
		hitpointsFraction = resourceFraction(Skill.HITPOINTS);
		prayerFraction = resourceFraction(Skill.PRAYER);
	}

	private double resourceFraction(Skill skill)
	{
		return CrystalFill.fraction(client.getBoostedSkillLevel(skill), client.getRealSkillLevel(skill));
	}

	private double fillFraction(EscapeCrystalNotifyConfig.Crystal3dFillMode mode)
	{
		switch (mode)
		{
			case INACTIVITY_TIME: return inactivityFraction;
			case HITPOINTS: return hitpointsFraction;
			case PRAYER_POINTS: return prayerFraction;
			default: return 1;
		}
	}

	/**
	 * Places the crystal for this frame. Each step can stop early: reset releases the crystal when it can no
	 * longer be drawn, hide keeps it for when it returns, and a model still loading simply waits.
	 */
	public void update()
	{
		if (client.getGameState() != GameState.LOGGED_IN || !config.enableCrystal3d())
		{
			reset();
			return;
		}
		if (!visibility.isShown(CrystalVisibility.Category.STANDARD, true, config.crystal3dDisplayEverywhere()))
		{
			hide();
			return;
		}
		Player player = client.getLocalPlayer();
		if (player == null)
		{
			reset();
			return;
		}
		LocalPoint location = player.getLocalLocation();
		WorldView worldView = player.getWorldView();
		if (!SceneBounds.contains(location, worldView))
		{
			reset();
			return;
		}

		Placement placement = new Placement(config);
		short color = crystalColor();
		long now = System.nanoTime();
		if (!ensureModel(placement.size, color, now)) return;
		applyFill();

		if (crystal == null)
		{
			crystal = client.createRuneLiteObject();
			crystal.setModel(model);
		}
		// setLocation also sets terrain height, and re-registers when moving between world views.
		crystal.setLocation(location, worldView.getPlane());
		double elapsed = advanceFrame(now);
		int bob = bobOffset(elapsed, placement.bobHeight);
		Integer lift = lift(placement, player, location, worldView, now, elapsed, bob);
		if (lift == null)
		{
			if (crystal.isActive()) crystal.setActive(false);
			return;
		}
		crystal.setZ(crystal.getZ() - lift);
		crystal.setOrientation((int) rotation);
		if (!crystal.isActive())
		{
			crystal.setActive(true);
		}
	}

	/** Size and bob height for the chosen placement. The smaller beside-the-head styles scale both down. */
	private static final class Placement
	{
		final boolean leftOfHead;
		final boolean besideHead;
		final int size;
		final int bobHeight;

		Placement(EscapeCrystalNotifyConfig config)
		{
			EscapeCrystalNotifyConfig.Crystal3dDisplayStyle style = config.crystal3dDisplayStyle();
			leftOfHead = style == EscapeCrystalNotifyConfig.Crystal3dDisplayStyle.LEFT_OF_HEAD;
			besideHead = style != EscapeCrystalNotifyConfig.Crystal3dDisplayStyle.ABOVE_HEAD;
			int requestedSize = !besideHead ? config.crystal3dSize()
				: leftOfHead ? config.crystal3dLeftSize() : config.crystal3dRightSize();
			int requestedBob = config.crystal3dBobHeight();
			size = besideHead ? (int) Math.round(requestedSize * SMALL_STYLE_SCALE) : requestedSize;
			bobHeight = besideHead ? (int) Math.round(requestedBob * SMALL_STYLE_SCALE) : requestedBob;
		}
	}

	/** The model colour for the crystal's state, converted to the game's colour format once per change. */
	private short crystalColor()
	{
		Color color = carried && active ? config.crystal3dActiveColor() : config.crystal3dInactiveColor();
		if (!color.equals(convertedFrom))
		{
			convertedColor = JagexColor.rgbToHSL(color.getRGB(), COLOR_BRIGHTNESS);
			convertedFrom = color;
		}
		return convertedColor;
	}

	/**
	 * Builds a model when there is none or the size or colour changed. Returns false while no model exists yet.
	 * Cache assets can be temporarily unavailable, so a failed build is only retried after a short wait.
	 */
	private boolean ensureModel(int size, short color, long now)
	{
		if (model != null && modelSize == size && modelColor == color) return true;
		if (now >= nextModelAttempt)
		{
			Model replacement = buildModel(size, color);
			if (replacement == null)
			{
				nextModelAttempt = now + MODEL_RETRY_NANOS;
			}
			else
			{
				model = replacement;
				crystalFill = null;
				modelSize = size;
				modelColor = color;
				if (crystal != null) crystal.setModel(model);
				nextModelAttempt = 0;
			}
		}
		// Until a replacement is ready, keep showing the installed model.
		return model != null;
	}

	private void applyFill()
	{
		EscapeCrystalNotifyConfig.Crystal3dFillMode fillMode = config.crystal3dFillMode();
		if (fillMode != EscapeCrystalNotifyConfig.Crystal3dFillMode.DISABLED)
		{
			if (crystalFill == null) crystalFill = new CrystalFill(model);
			crystalFill.apply(fillFraction(fillMode));
		}
		else if (crystalFill != null)
		{
			crystalFill.apply(1);
		}
	}

	/** Seconds since the previous frame, capped so a pause does not jump the motion, and advances the spin. */
	private double advanceFrame(long now)
	{
		double elapsed = lastFrame == 0 ? 0 : Math.min((now - lastFrame) / 1_000_000_000.0, MAX_FRAME_SECONDS);
		lastFrame = now;
		int period = config.crystal3dSpinSeconds();
		if (period > 0)
		{
			rotation = (rotation + elapsed * FULL_TURN / period) % FULL_TURN;
		}
		return elapsed;
	}

	private int bobOffset(double elapsed, int bobHeight)
	{
		if (bobHeight <= 0) return 0;
		bobPhase = (bobPhase + elapsed * Math.PI * 2 / BOB_PERIOD_SECONDS) % (Math.PI * 2);
		return (int) Math.round(Math.sin(bobPhase) * bobHeight);
	}

	/**
	 * How far to raise the crystal above the ground this frame, or null to hide it. Beside the head, this also
	 * moves the crystal to the side. Above the head, it either clears the overheads or uses the manual height.
	 */
	private Integer lift(Placement placement, Player player, LocalPoint location, WorldView worldView, long now,
		double elapsed, int bob)
	{
		if (placement.besideHead)
		{
			clearance.clear();
			// Use the rendered facing direction and the player's ground height, not the camera or offset tile.
			int distance = Math.max(0, Math.min(MAX_SIDE_OFFSET,
				placement.leftOfHead ? config.crystal3dLeftOffset() : config.crystal3dSideOffset()));
			LocalPoint side = CrystalSidePosition.position(location, player.getCurrentOrientation(),
				placement.leftOfHead ? -distance : distance,
				placement.leftOfHead ? config.crystal3dLeftForwardOffset() : config.crystal3dForwardOffset());
			if (!SceneBounds.contains(side, worldView)) return null;
			crystal.setX(side.getX());
			crystal.setY(side.getY());
			return player.getLogicalHeight()
				+ (placement.leftOfHead ? config.crystal3dLeftHeight() : config.crystal3dSideHeight()) + bob;
		}
		if (config.crystal3dAutomaticClearance())
		{
			// Use the installed size while a replacement model is waiting for cache assets.
			int radius = (int) Math.ceil(modelSize * MODEL_WIDTH_RATIO / 2 * Math.sqrt(2));
			int halfHeight = (int) Math.ceil(modelSize / 2.0) + placement.bobHeight;
			int safeLift = clearance.lift(client, player, location, crystal.getZ(), radius, halfHeight,
				config.crystal3dClearancePadding(), now, elapsed);
			// Give game overheads priority when the camera leaves no safe room for the crystal.
			return safeLift < 0 ? null : safeLift + bob;
		}
		clearance.clear();
		// Negative Z is upwards; the centered model needs half its height above the manual gap.
		return player.getLogicalHeight() + config.crystal3dHeight() + modelSize / 2 + bob;
	}

	private void hide()
	{
		if (crystal != null && crystal.isActive()) crystal.setActive(false);
		lastFrame = 0;
		clearance.clear();
	}

	/** DELETE BEFORE MERGE: where the crystal is drawn on the canvas, for the doc screenshot sweep. Client thread. */
	public java.awt.Rectangle canvasBounds()
	{
		Player player = client.getLocalPlayer();
		if (crystal == null || !crystal.isActive() || player == null || crystal.getModel() == null) return null;
		java.awt.Shape box = net.runelite.api.Perspective.getClickbox(client, player.getWorldView(), crystal.getModel(),
			crystal.getOrientation(), crystal.getX(), crystal.getY(), crystal.getZ());
		return box == null ? null : box.getBounds();
	}

	/** Release scene resources; display metrics are refreshed by the next game tick. */
	public void reset()
	{
		hide();
		crystal = null;
		model = null;
		crystalFill = null;
		nextModelAttempt = 0;
		rotation = 0;
		bobPhase = 0;
	}

	private Model buildModel(int size, short color)
	{
		int modelId = client.getItemDefinition(ItemID.TOB_TELEPORT).getInventoryModel();
		ModelData source = client.loadModelData(modelId);
		if (source == null)
		{
			return null;
		}
		// All edited arrays must be private: loadModelData shares its arrays with the game cache.
		ModelData data = source.shallowCopy().cloneVertices().cloneColors();
		normalizeAxis(data.getVerticesX(), data.getVerticesCount(), size * MODEL_WIDTH_RATIO);
		normalizeAxis(data.getVerticesY(), data.getVerticesCount(), size);
		normalizeAxis(data.getVerticesZ(), data.getVerticesCount(), size * MODEL_WIDTH_RATIO);
		Arrays.fill(data.getFaceColors(), color);
		if (data.getFaceTextures() != null)
		{
			// Untextured models have no texture array; RuneLite's cloneTextures requires one.
			data.cloneTextures();
			Arrays.fill(data.getFaceTextures(), (short) -1);
		}
		if (data.getFaceTransparencies() != null)
		{
			data.cloneTransparencies();
			Arrays.fill(data.getFaceTransparencies(), (byte) 0);
		}
		return data.light();
	}

	static void normalizeAxis(float[] vertices, int count, float extent)
	{
		if (count == 0)
		{
			return;
		}
		float min = vertices[0];
		float max = min;
		for (int i = 1; i < count; i++)
		{
			min = Math.min(min, vertices[i]);
			max = Math.max(max, vertices[i]);
		}
		float center = (min + max) / 2;
		float scale = max == min ? 0 : extent / (max - min);
		for (int i = 0; i < count; i++)
		{
			vertices[i] = (vertices[i] - center) * scale;
		}
	}
}
