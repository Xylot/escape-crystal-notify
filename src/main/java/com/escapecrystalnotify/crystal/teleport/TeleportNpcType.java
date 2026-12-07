package com.escapecrystalnotify.crystal.teleport;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;

@RequiredArgsConstructor
public enum TeleportNpcType
{
	DEATH("Death", NpcID.HALLOWEEN_DEATH, AnimationID.HUMAN_SCYTHE_SWEEP, AnimationID.HUMAN_READY_SCYTHE),
	WISE_OLD_MAN("Wise Old Man", NpcID.WISE_OLD_MAN, AnimationID.EMOTE_CHEER, -1),
	AGS_MERCENARY("Mercenary", NpcID.MYQ4_MELEE_MERCENARY_VISIBLE,
		AnimationID.AGS_SPECIAL_PLAYER, AnimationID.DH_SWORD_UPDATE_READY);

	private final String displayName;
	@Getter(AccessLevel.PACKAGE)
	private final int npcId;
	@Getter(AccessLevel.PACKAGE)
	private final int animationId;
	@Getter(AccessLevel.PACKAGE)
	private final int idleAnimationId;

	@Override
	public String toString() { return displayName; }
}
