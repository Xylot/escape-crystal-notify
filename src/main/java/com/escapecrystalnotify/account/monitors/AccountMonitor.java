package com.escapecrystalnotify.account.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.VarbitID;

/** Tracks which account rules apply: hardcore status, the Western elite diary, Zulrah deaths and quests. */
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
	@Named("developerMode")
	private boolean developerMode;

	@Getter
	private HardcoreType accountType = HardcoreType.NON_HARDCORE;
	@Getter
	private boolean hardcoreAccountType = false;
	@Getter
	private boolean completedWesternEliteDiary = false;

	/** Runs once per game tick. Returns true when the account type changed. */
	public boolean computeAccountTypeMetrics()
	{
		HardcoreType previousAccountType = this.accountType;
		this.accountType = determineAccountType();
		this.hardcoreAccountType = this.accountType != HardcoreType.NON_HARDCORE;
		this.completedWesternEliteDiary = client.getVarbitValue(VarbitID.WESTERN_DIARY_ELITE_COMPLETE) == 1;
		return this.accountType != previousAccountType;
	}

	private HardcoreType determineAccountType()
	{
		if (developerMode && config.testingAccountTypeOverride() != EscapeCrystalNotifyConfig.TestingAccountType.DEFAULT)
		{
			switch (config.testingAccountTypeOverride())
			{
				case NON_HARDCORE: return HardcoreType.NON_HARDCORE;
				case STANDARD_HARDCORE: return HardcoreType.STANDARD_HARDCORE;
				case GROUP_HARDCORE: return HardcoreType.GROUP_HARDCORE;
				case HARDCORE_MAIN: return HardcoreType.HARDCORE_MAIN;
				default: break;
			}
		}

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

	/** False when the plugin is limited to hardcore accounts and this one is not hardcore. */
	public boolean isAccountTypeEnabled()
	{
		if (config.requireHardcoreAccountType())
		{
			return hardcoreAccountType;
		}
		return true;
	}

	/** True when the player is limited to hardcore accounts and this one is not. */
	public boolean isExcludedByHardcoreRequirement()
	{
		return config.requireHardcoreAccountType() && !hardcoreAccountType;
	}

	/** Applies a per-feature account mode such as "always" or "hardcore only". */
	public boolean isModeEnabled(EscapeCrystalNotifyConfig.SafeguardAccountType mode)
	{
		switch (mode)
		{
			case ALWAYS:
				return true;
			case HC_ONLY:
				return hardcoreAccountType;
			case DISABLED:
			default:
				return false;
		}
	}

	public boolean hasDiedAtZulrah()
	{
		return client.getVarbitValue(VarbitID.ZULRAH_REVIVE) == 1;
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
