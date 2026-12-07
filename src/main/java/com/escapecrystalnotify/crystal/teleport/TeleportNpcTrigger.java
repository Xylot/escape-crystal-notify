package com.escapecrystalnotify.crystal.teleport;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.crystal.monitors.CrystalMonitor;
import com.escapecrystalnotify.debug.DebugMode;
import java.util.Arrays;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Animation;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.gameval.AnimationID;

/**
 * Spawns the teleport NPC hidden when the player starts a teleport animation, and shows it only
 * once the crystal count drops, so it appears for Escape Crystal teleports and not for others.
 */
@Singleton
public class TeleportNpcTrigger
{
	@Inject
	private Client client;
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Inject
	private CrystalMonitor crystal;
	@Inject
	private TeleportNpc teleportNpc;
	@Inject
	private DebugMode debugMode;

	/** Length of the teleport animation in client cycles, loaded the first time it plays. */
	private int teleportDuration;

	public void onClientTick()
	{
		if (crystal.pollCrystalCountDecrease())
		{
			teleportNpc.show();
		}
		teleportNpc.tick();
	}

	public void onAnimationChanged(AnimationChanged event)
	{
		if (!config.enableTeleportNpc() || event.getActor() != client.getLocalPlayer()) return;
		Player player = client.getLocalPlayer();
		if (player == null) return;
		if (player.getAnimation() != AnimationID.HUMAN_CASTTELEPORT)
		{
			teleportNpc.reset();
			return;
		}
		if (teleportDuration == 0)
		{
			Animation animation = client.loadAnimation(AnimationID.HUMAN_CASTTELEPORT);
			if (animation == null) return;
			teleportDuration = animation.isMayaAnim() ? animation.getNumFrames()
				: Arrays.stream(animation.getFrameLengths()).sum();
		}
		teleportNpc.spawnHidden(player, client.getGameCycle() + teleportDuration);
		if (debugMode.isEnabled() && config.debugTeleportNpcOnAnyTeleport()) teleportNpc.show();
	}
}
