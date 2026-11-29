package com.escapecrystalnotify.util;

import java.awt.FontMetrics;
import org.apache.commons.lang3.StringUtils;

/** Text helpers for RuneLite overlay panels, whose line components can only align left or right. */
public final class PanelText
{
	private PanelText() {}

	/** Pads the text with spaces on both sides so it sits centred in a panel this many pixels wide. */
	public static String centered(String text, FontMetrics metrics, int panelWidth)
	{
		int requiredSpaces = (panelWidth - metrics.stringWidth(text)) / metrics.stringWidth(" ");
		return StringUtils.center(text, text.length() + requiredSpaces);
	}
}
