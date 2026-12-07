package com.escapecrystalnotify.account;

public enum HardcoreType
{
	STANDARD_HARDCORE,
	GROUP_HARDCORE,
	HARDCORE_MAIN,
	NON_HARDCORE;

	/** True for every hardcore account: standard, group and Hardcore Main. */
	public boolean isHardcore()
	{
		return this != NON_HARDCORE;
	}

	/**
	 * True for accounts that also lose their status in the regions that are safe for a regular hardcore
	 * account, such as the Fight Caves, because a group hardcore or Hardcore Main death there still counts.
	 */
	public boolean isAtRiskInGroupHardcoreRegions()
	{
		return this == GROUP_HARDCORE || this == HARDCORE_MAIN;
	}
}
