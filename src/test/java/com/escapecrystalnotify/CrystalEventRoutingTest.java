package com.escapecrystalnotify;

import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.crystal.overlays.model.Crystal3d;
import java.lang.reflect.Proxy;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import org.junit.Test;
import static org.junit.Assert.*;

/** The plugin passes the crystal monitor every event it needs, since the monitor no longer subscribes itself. */
public class CrystalEventRoutingTest
{
	private int crystals = 1;
	private int lookups;
	private final EscapeCrystalNotifyPlugin plugin = new EscapeCrystalNotifyPlugin();
	private final ItemContainer inventory = stub(ItemContainer.class, (name, args) -> crystals);
	private final ItemContainer equipment = stub(ItemContainer.class, (name, args) -> 0);
	private final Client client = stub(Client.class, (name, args) -> {
		switch (name)
		{
			case "getVarbitValue": return 0;
			case "getItemContainer": return args[0] == InventoryID.INVENTORY ? inventory : equipment;
			default: return null;
		}
	});
	private final ClientThread clientThread = new ClientThread()
	{
		@Override
		public void invoke(Runnable runnable)
		{
			runnable.run();
		}
	};
	private final CrystalMonitor crystal = new CrystalMonitor(client, clientThread, null, (group, key) -> {
		lookups++;
		return null;
	});

	public CrystalEventRoutingTest() throws Exception
	{
		CrystalTestSupport.install(plugin, crystal);
		PluginTestSupport.set(plugin, "config", new EscapeCrystalNotifyConfig() {});
		PluginTestSupport.set(plugin, "crystal3d", new Crystal3d(null, null, null));
		PluginTestSupport.set(plugin, "teleportNpc", new com.escapecrystalnotify.crystal.teleport.TeleportNpc(null, null));
	}

	@Test
	public void itemChangesReachTheMonitorAndLeavingTheGameForgetsThem()
	{
		containerChanged();
		crystals = 0;
		containerChanged();
		assertTrue(crystal.pollCrystalCountDecrease());

		crystals = 1;
		containerChanged();
		crystals = 0;
		containerChanged();
		GameStateChanged loginScreen = new GameStateChanged();
		loginScreen.setGameState(GameState.LOGIN_SCREEN);
		plugin.onGameStateChanged(loginScreen);
		assertFalse("Leaving the game forgets the decrease", crystal.pollCrystalCountDecrease());
	}

	@Test
	public void otherPluginsSettingsAndProfileChangesReachTheMonitor()
	{
		ConfigChanged swap = new ConfigChanged();
		swap.setGroup("menuentryswapper");
		swap.setKey("item_" + ItemID.TOB_TELEPORT);
		plugin.onConfigChanged(swap);
		assertEquals("The left-click swap is read again", 1, lookups);

		ConfigChanged unrelated = new ConfigChanged();
		unrelated.setGroup("menuentryswapper");
		unrelated.setKey("somethingElse");
		plugin.onConfigChanged(unrelated);
		assertEquals(1, lookups);

		plugin.onProfileChanged(new ProfileChanged());
		assertEquals(2, lookups);
	}

	private void containerChanged()
	{
		plugin.onItemContainerChanged(new ItemContainerChanged(InventoryID.INVENTORY.getId(), inventory));
	}

	private interface Answer { Object get(String name, Object[] args); }

	private static <T> T stub(Class<T> type, Answer answer)
	{
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
			(proxy, method, args) -> answer.get(method.getName(), args)));
	}
}
