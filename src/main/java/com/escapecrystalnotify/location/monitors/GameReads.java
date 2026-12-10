package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.location.areas.LiveReads;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;

/** The varbits the area and entrance rules read, straight from the game as they are checked. */
@Singleton
public class GameReads implements LiveReads
{
	@Inject
	private Client client;

	@Override
	public int varbit(int varbitId)
	{
		return client.getVarbitValue(varbitId);
	}
}
