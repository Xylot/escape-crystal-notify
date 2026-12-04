package com.escapecrystalnotify;

import com.escapecrystalnotify.recorder.ClientRecorderPlugin;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class EscapeCrystalNotifyPluginTest
{
	public static void main(String[] args) throws Exception
	{
		// The recorder writes nothing to disk until asked; see docs/differential-tests.md, "Recording the real client".
		ExternalPluginManager.loadBuiltin(EscapeCrystalNotifyPlugin.class, ClientRecorderPlugin.class);
		RuneLite.main(args);
	}
}
