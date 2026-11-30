package com.escapecrystalnotify.debug;

import java.util.List;
import lombok.Value;

/** One section of the debug report, such as the player's location or the valid entrances. */
@Value
public class DebugSection
{
	DebugTopic topic;
	/** The title in title case, such as "Valid Entrances (2)". The overlay shows it in capitals. */
	String title;
	List<DebugLine> lines;
}
