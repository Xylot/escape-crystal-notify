package com.escapecrystalnotify.recorder;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Keybind;

@ConfigGroup(ClientRecorderConfig.GROUP)
public interface ClientRecorderConfig extends Config
{
	String GROUP = "escapecrystalrecorder";
	String RECORDING = "recording";
	String NAME = "name";
	String BUFFER_SECONDS = "bufferSeconds";

	@ConfigItem(
		keyName = RECORDING,
		name = "Recording",
		description = "Turn on to start a recording and off to stop it. Works on the login screen too, so a login can be recorded.",
		position = 0
	)
	default boolean recording()
	{
		return false;
	}

	@ConfigItem(
		keyName = NAME,
		name = "Recording name",
		description = "What the action being recorded is, such as hop or teleport-to-zulrah. Starts the file name.",
		position = 1
	)
	default String name()
	{
		return "recording";
	}

	@ConfigItem(
		keyName = "radius",
		name = "Object radius",
		description = "Scene objects this many tiles or fewer from the player are written one per line; the rest are only counted.",
		position = 2
	)
	default int radius()
	{
		return 3;
	}

	@ConfigItem(
		keyName = "watchedIds",
		name = "Watched object IDs",
		description = "Comma-separated object IDs always written one per line, wherever they are, such as an entrance's ID.",
		position = 3
	)
	default String watchedIds()
	{
		return "";
	}

	@ConfigItem(
		keyName = "watchedVarbits",
		name = "Extra varbits",
		description = "Comma-separated varbit IDs to write as they change, besides the ones the plugin reads.",
		position = 4
	)
	default String watchedVarbits()
	{
		return "";
	}

	@ConfigItem(
		keyName = "allVarbits",
		name = "Every varbit",
		description = "Write every varbit and varp change rather than counting the ones the plugin doesn't read. Logins send thousands.",
		position = 5
	)
	default boolean allVarbits()
	{
		return false;
	}

	@ConfigItem(
		keyName = BUFFER_SECONDS,
		name = "Rolling buffer (seconds)",
		description = "Keep this many seconds of events in memory all the time, to save after something unexpected. 0 turns it off.",
		position = 6
	)
	default int bufferSeconds()
	{
		return 60;
	}

	@ConfigItem(
		keyName = "saveBufferHotkey",
		name = "Save buffer hotkey",
		description = "Saves the rolling buffer to a file, named after the recording name. ::rec save <name> does the same.",
		position = 7
	)
	default Keybind saveBufferHotkey()
	{
		return Keybind.NOT_SET;
	}
}
