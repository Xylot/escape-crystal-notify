package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.Locale;
import javax.inject.Inject;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.LineComponent;

/**
 * The developer-mode overlay listing what each monitor currently knows, in sections chosen in the debug settings.
 * The debug panel shows the same sections and more; both are built by {@link DebugReport}.
 */
public class DebugOverlay extends OverlayPanel
{
	private static final Font FONT = FontManager.getRunescapeSmallFont();
	private static final Font HEADER_FONT = FontManager.getRunescapeFont();
	private static final int WIDTH = 400;

	private final EscapeCrystalNotifyConfig config;
	@Inject
	private DebugMode debugMode;
	@Inject
	private DebugReport report;

	@Inject
	public DebugOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config) throws PluginInstantiationException
	{
		super(plugin);
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		setPriority(OverlayPriority.HIGH);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!debugMode.isEnabled() || !config.showDebugOverlay()) return null;

		panelComponent.getChildren().clear();
		// Only the width matters; the panel works out its own height.
		panelComponent.setPreferredSize(new Dimension(WIDTH, 0));
		for (DebugTopic topic : DebugTopic.values())
		{
			if (topic.isShownOnOverlay(config)) renderSection(report.section(topic));
		}
		return panelComponent.render(graphics);
	}

	private void renderSection(DebugSection section)
	{
		panelComponent.getChildren().add(LineComponent.builder().left(section.getTitle().toUpperCase(Locale.ROOT))
			.leftFont(HEADER_FONT).leftColor(JagexColors.YELLOW_INTERFACE_TEXT).build());
		for (DebugLine line : section.getLines())
		{
			if (!line.isOnOverlay()) continue;
			LineComponent.LineComponentBuilder component = LineComponent.builder().left(line.getLabel()).leftFont(FONT);
			if (line.isNote())
			{
				component.leftColor(line.getColor());
			}
			else
			{
				component.leftColor(java.awt.Color.WHITE).right(line.getValue()).rightFont(FONT).rightColor(line.getColor());
			}
			panelComponent.getChildren().add(component.build());
		}
	}
}
