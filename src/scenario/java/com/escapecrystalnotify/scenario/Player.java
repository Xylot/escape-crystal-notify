package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.differential.FakeGame;
import com.escapecrystalnotify.differential.Settings;
import com.escapecrystalnotify.location.AreaTable;
import net.runelite.api.Quest;
import net.runelite.api.gameval.VarbitID;

/**
 * A test player: account type, escape crystal, quest and diary progress, and whether they are fighting. Immutable;
 * the {@code with...} methods return a changed copy. Named profiles cover the common cases.
 */
public final class Player
{
	/** Quests that remove an area once completed. */
	public enum Quests { NONE, ALL }

	/** The Western Provinces elite diary, whose free revive makes Zulrah safe until it is used. */
	public enum Diary { NO_ELITE, ELITE_REVIVE_UNUSED, ELITE_REVIVE_USED }

	/** Notifications are only sent in combat by default; the health bar showing is what the plugin reads. */
	public enum Combat { IN_COMBAT, OUT_OF_COMBAT }

	public static final Player HC_NO_CRYSTAL = of(Account.HARDCORE).with(Crystal.MISSING);
	public static final Player HC_NO_CRYSTAL_ALL_QUESTS = HC_NO_CRYSTAL.with(Quests.ALL);
	public static final Player HC_ACTIVE_NO_QUESTS = of(Account.HARDCORE).with(Crystal.ACTIVE);
	public static final Player HCGIM_NO_CRYSTAL = of(Account.GROUP_HARDCORE).with(Crystal.MISSING);
	public static final Player HC_MAIN_NO_CRYSTAL = of(Account.HARDCORE_MAIN).with(Crystal.MISSING);
	public static final Player MAIN_NO_CRYSTAL = of(Account.REGULAR).with(Crystal.MISSING);

	final Account account;
	final Crystal crystal;
	final Quests quests;
	final Diary diary;
	final Combat combat;

	private Player(Account account, Crystal crystal, Quests quests, Diary diary, Combat combat)
	{
		this.account = account;
		this.crystal = crystal;
		this.quests = quests;
		this.diary = diary;
		this.combat = combat;
	}

	/** This account with an active crystal, no quests or diary, fighting. */
	public static Player of(Account account)
	{
		return new Player(account, Crystal.ACTIVE, Quests.NONE, Diary.NO_ELITE, Combat.IN_COMBAT);
	}

	public Player with(Crystal crystal) { return new Player(account, crystal, quests, diary, combat); }
	public Player with(Quests quests) { return new Player(account, crystal, quests, diary, combat); }
	public Player with(Diary diary) { return new Player(account, crystal, quests, diary, combat); }
	public Player with(Combat combat) { return new Player(account, crystal, quests, diary, combat); }

	/** Sets up the game and the other plugins' settings for this player, before the plugin starts. */
	void applyTo(FakeGame game, Settings settings)
	{
		account.applyTo(game);
		crystal.applyTo(game, settings);
		for (Quest quest : AreaTable.supported().getAreas().getAreaQuests())
		{
			// The quest state script answers 2 for finished and 1 for not started.
			game.setQuestState(quest.getId(), quests == Quests.ALL ? 2 : 1);
		}
		game.setVarbit(VarbitID.WESTERN_DIARY_ELITE_COMPLETE, diary == Diary.NO_ELITE ? 0 : 1);
		game.setVarbit(VarbitID.ZULRAH_REVIVE, diary == Diary.ELITE_REVIVE_USED ? 1 : 0);
		game.setHealthScale(combat == Combat.IN_COMBAT ? 30 : -1);
	}

	@Override
	public String toString()
	{
		return account.label + " / " + crystal + " / quests " + quests + " / " + diary + " / " + combat;
	}
}
