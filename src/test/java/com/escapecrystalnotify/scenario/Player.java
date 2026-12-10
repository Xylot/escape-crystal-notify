package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.location.areas.LiveReads;
import com.escapecrystalnotify.scenario.simulation.FakeGame;
import com.escapecrystalnotify.scenario.simulation.Settings;
import net.runelite.api.Quest;
import net.runelite.api.gameval.VarbitID;

/**
 * A test player: account type, escape crystal, quest and diary progress, and whether they are fighting. Immutable;
 * the {@code with...} methods return a changed copy. Named profiles cover the common cases.
 */
public final class Player
{
	/** The quests that remove an area once completed, and which of them are done. */
	public enum Quests
	{
		NONE, ARM_ONLY, FINAL_DAWN_ONLY, ALL;

		/** Removes the made-up areas' "own" quest in the synthetic tables. */
		public static final Quest ARM = Quest.MAKING_FRIENDS_WITH_MY_ARM;
		/** The other quest, which must not remove an area that names ARM. */
		public static final Quest FINAL_DAWN = Quest.THE_FINAL_DAWN;

		public boolean done(Quest quest)
		{
			if (quest == ARM) return this == ARM_ONLY || this == ALL;
			if (quest == FINAL_DAWN) return this == FINAL_DAWN_ONLY || this == ALL;
			return false;
		}
	}

	/** The Western Provinces elite diary, whose free revive makes Zulrah safe until it is used. */
	public enum Diary
	{
		NO_ELITE, ELITE_REVIVE_UNUSED, ELITE_REVIVE_USED;

		/** True while the diary's safe rule varbits hold: the diary done and its revive unused. */
		public boolean reviveAvailable()
		{
			return this == ELITE_REVIVE_UNUSED;
		}
	}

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

	public Player with(Account account) { return new Player(account, crystal, quests, diary, combat); }
	public Player with(Crystal crystal) { return new Player(account, crystal, quests, diary, combat); }
	public Player with(Quests quests) { return new Player(account, crystal, quests, diary, combat); }
	public Player with(Diary diary) { return new Player(account, crystal, quests, diary, combat); }
	public Player with(Combat combat) { return new Player(account, crystal, quests, diary, combat); }

	/** The diary varbits as the game would report them, for the tests that call the area rules directly. */
	LiveReads varbits()
	{
		return id ->
		{
			if (id == VarbitID.WESTERN_DIARY_ELITE_COMPLETE) return diary == Diary.NO_ELITE ? 0 : 1;
			if (id == VarbitID.ZULRAH_REVIVE) return diary == Diary.ELITE_REVIVE_USED ? 1 : 0;
			return 0;
		};
	}

	/** Sets up the game and the other plugins' settings for this player, before the plugin starts. */
	void applyTo(FakeGame game, Settings settings)
	{
		account.applyTo(game);
		crystal.applyTo(game, settings);
		for (Quest quest : new Quest[]{Quests.ARM, Quests.FINAL_DAWN})
		{
			// The quest state script answers 2 for finished and 1 for not started.
			game.setQuestState(quest.getId(), quests.done(quest) ? 2 : 1);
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
