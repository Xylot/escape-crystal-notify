package com.escapecrystalnotify.account.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.debug.DebugMode;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.VarbitID;

/** Tracks which account rules apply: hardcore status and quests. */
@Singleton
public class AccountMonitor
{
	private static final int STANDARD_HARDCORE_ACCOUNT_TYPE_VARBIT_VALUE = 3;
	private static final int GROUP_HARDCORE_ACCOUNT_TYPE_VARBIT_VALUE = 5;

	@Inject
	private Client client;

	@Inject
	private EscapeCrystalNotifyConfig config;

	@Inject
	private DebugMode debugMode;

	@Getter
	private HardcoreType accountType = HardcoreType.NON_HARDCORE;
	/** The quests whose completion matters, given once at startup by {@link #watchQuests}. */
	private Set<Quest> watchedQuests = Set.of();
	/** The watched quests the account has completed, as of the last read. */
	@Getter
	private Set<Quest> completedQuests = Set.of();
	/** True when the watched quests should be read at the next update: after a login or a completed quest. */
	private boolean questsDue = true;

	/** Sets the quests to keep track of, and reads them at the next update. */
	public void watchQuests(Set<Quest> quests)
	{
		this.watchedQuests = Set.copyOf(quests);
		this.questsDue = true;
	}

	/** Reads the watched quests again at the next update, such as after a login or when a quest is completed. */
	public void readQuestsSoon()
	{
		this.questsDue = true;
	}

	/**
	 * Runs once per game tick. Returns true when the account type or the completed watched quests changed.
	 * Quests are only read when due, and once there is a local player, as reading one runs a client script.
	 */
	public boolean update()
	{
		HardcoreType previousAccountType = this.accountType;
		this.accountType = determineAccountType();
		boolean questsChanged = questsDue && client.getLocalPlayer() != null && readQuests();
		return this.accountType != previousAccountType || questsChanged;
	}

	/** Reads the watched quests; returns true when the completed ones changed. */
	private boolean readQuests()
	{
		questsDue = false;
		Set<Quest> completed = watchedQuests.stream().filter(this::isQuestCompleted).collect(Collectors.toUnmodifiableSet());
		if (completed.equals(completedQuests)) return false;
		completedQuests = completed;
		return true;
	}

	private HardcoreType determineAccountType()
	{
		HardcoreType override = debugMode.accountTypeOverride();
		if (override != null) return override;

		// Hardcore Main uses the same death rules as HCGIM, but is identified by world type.
		if (client.getWorldType().contains(WorldType.HARDCORE_MAIN))
		{
			return HardcoreType.HARDCORE_MAIN;
		}

		switch (client.getVarbitValue(VarbitID.IRONMAN))
		{
			case STANDARD_HARDCORE_ACCOUNT_TYPE_VARBIT_VALUE: return HardcoreType.STANDARD_HARDCORE;
			case GROUP_HARDCORE_ACCOUNT_TYPE_VARBIT_VALUE: return HardcoreType.GROUP_HARDCORE;
			default: return HardcoreType.NON_HARDCORE;
		}
	}

	public boolean isHardcoreAccountType()
	{
		return accountType.isHardcore();
	}

	/** False when the plugin is limited to hardcore accounts and this one is not hardcore. */
	public boolean isAccountTypeEnabled()
	{
		if (config.requireHardcoreAccountType())
		{
			return isHardcoreAccountType();
		}
		return true;
	}

	/** Applies a per-feature account mode such as "always" or "hardcore only". */
	public boolean isModeEnabled(EscapeCrystalNotifyConfig.SafeguardAccountType mode)
	{
		switch (mode)
		{
			case ALWAYS:
				return true;
			case HC_ONLY:
				return isHardcoreAccountType();
			case DISABLED:
			default:
				return false;
		}
	}

	public boolean isQuestCompleted(Quest quest)
	{
		if (client != null && quest != null)
		{
			return quest.getState(client) == QuestState.FINISHED;
		}
		return false;
	}
}
