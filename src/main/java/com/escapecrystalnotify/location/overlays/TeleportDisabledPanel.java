package com.escapecrystalnotify.location.overlays;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import com.escapecrystalnotify.util.PanelText;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.LineComponent;

/**
 * The "escape crystal does not work here" warning, shown where it cannot teleport when its setting is on, for an
 * account the "hardcore only" setting leaves on.
 */
@Singleton
public class TeleportDisabledPanel extends OverlayPanel
{
	private static final Font OVERLAY_PANEL_FONT = FontManager.getRunescapeFont();
	private static final int OVERLAY_PANEL_WIDTH = 185;
	private static final int OVERLAY_PANEL_HEIGHT = 40;
	private static final String TELEPORT_DISABLED_WARNING_TEXT = "WARNING: THE ESCAPE CRYSTAL DOES NOT WORK HERE";

	@Inject
	private Client client;
	private final LocationMonitor location;
	private final AccountMonitor account;
	private final EscapeCrystalNotifyConfig config;
	/** The warning padded to sit centred, worked out on the first draw: its text, font and width never change. */
	private String centeredText;

	@Inject
	TeleportDisabledPanel(EscapeCrystalNotifyPlugin plugin, LocationMonitor location, AccountMonitor account,
		EscapeCrystalNotifyConfig config)
		throws PluginInstantiationException
	{
		super(plugin);

		setPosition(OverlayPosition.TOP_RIGHT);
		setPriority(OverlayPriority.HIGH);

		this.location = location;
		this.account = account;
		this.config = config;
	}

	/** True where the crystal cannot teleport the player out, with the Teleport Disabled setting on and the account on. */
	public boolean isWarningShown()
	{
		if (client != null)
		{
			GameState state = client.getGameState();
			if (state != null && state != GameState.LOGGED_IN && state != GameState.LOADING) return false;
		}
		return location.getState().isInTeleportDisabledRegion() && config.displayTeleportDisabled()
			&& account.isAccountTypeEnabled();
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!isWarningShown()) return null;

		if (centeredText == null)
		{
			FontMetrics metrics = graphics.getFontMetrics(OVERLAY_PANEL_FONT);
			centeredText = PanelText.centered(TELEPORT_DISABLED_WARNING_TEXT, metrics, OVERLAY_PANEL_WIDTH);
		}

		panelComponent.setPreferredSize(new Dimension(OVERLAY_PANEL_WIDTH, OVERLAY_PANEL_HEIGHT));
		panelComponent.getChildren().clear();

		panelComponent.getChildren().add(LineComponent.builder()
				.left(centeredText)
				.leftFont(OVERLAY_PANEL_FONT)
				.leftColor(JagexColors.CHAT_FC_TEXT_TRANSPARENT_BACKGROUND)
				.build());

		return panelComponent.render(graphics);
	}
}
