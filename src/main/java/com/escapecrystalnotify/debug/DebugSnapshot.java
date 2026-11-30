package com.escapecrystalnotify.debug;

import java.time.Instant;
import java.util.List;
import lombok.Value;

/** Every debug section as it stood on one game tick. Built on the client thread, then read anywhere. */
@Value
public class DebugSnapshot
{
	int tick;
	Instant time;
	List<DebugSection> sections;

	/** The panel's lines as plain text, for pasting into a bug report. */
	public String toText()
	{
		StringBuilder text = new StringBuilder();
		for (DebugSection section : sections)
		{
			text.append("== ").append(section.getTitle()).append(" ==\n");
			for (DebugLine line : section.getLines())
			{
				if (!line.isOnPanel()) continue;
				if (line.isNote())
				{
					text.append(line.getLabel()).append('\n');
				}
				else
				{
					text.append("  ").append(line.getPlainLabel()).append(": ").append(line.getValue()).append('\n');
				}
			}
			text.append('\n');
		}
		return text.toString();
	}
}
