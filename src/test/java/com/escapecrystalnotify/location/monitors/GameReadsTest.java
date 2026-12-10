package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.testing.Reflect;
import net.runelite.api.Client;
import org.junit.Before;
import org.junit.Test;
import static com.escapecrystalnotify.testing.Stubs.answering;
import static org.junit.Assert.assertEquals;

/** The varbits the area and entrance rules read from the game. */
public class GameReadsTest
{
	private final GameReads reads = new GameReads();

	@Before
	public void setUp() throws Exception
	{
		Reflect.set(reads, "client", answering(Client.class, (name, args) -> {
			switch (name)
			{
				case "getVarbitValue": return (int) args[0] * 2;
				default: return null;
			}
		}));
	}

	@Test
	public void varbitsAreReadFromTheGame()
	{
		assertEquals(14, reads.varbit(7));
	}
}
