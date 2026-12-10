package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.EscapeCrystalNotifyPlugin;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.Locale;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import net.runelite.client.ui.overlay.components.LineComponent;

/**
 * The developer-mode overlay listing what each monitor currently knows, in sections chosen in the debug settings.
 * The debug panel shows the same sections and more; both are built by {@link DebugReport}. What the monitors know
 * changes once per game tick, so the sections are built once per tick, or when the sections chosen change.
 */
@Singleton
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
	private Client client;

	private int sectionsTick = -1;
	private int sectionsTopicMask = -1;

	@Inject
	public DebugOverlay(EscapeCrystalNotifyPlugin plugin, EscapeCrystalNotifyConfig config)
	{
		super(plugin);
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		setPriority(OverlayPriority.HIGH);
		// Only the width matters; the panel works out its own height.
		panelComponent.setPreferredSize(new Dimension(WIDTH, 0));
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!debugMode.isEnabled() || !config.showDebugOverlay()) return null;

		int topicMask = 0;
		DebugTopic[] topics = DebugTopic.values();
		for (int i = 0; i < topics.length; i++)
		{
			if (topics[i].isShownOnOverlay(config)) topicMask |= 1 << i;
		}
		int tick = client.getTickCount();
		if (tick != sectionsTick || topicMask != sectionsTopicMask)
		{
			panelComponent.getChildren().clear();
			for (int i = 0; i < topics.length; i++)
			{
				if ((topicMask & (1 << i)) != 0) renderSection(report.section(topics[i]));
			}
			sectionsTick = tick;
			sectionsTopicMask = topicMask;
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
