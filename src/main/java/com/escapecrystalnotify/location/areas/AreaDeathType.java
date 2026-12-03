package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.account.HardcoreType;

/** Whose status a death in the area costs. */
public enum AreaDeathType
{
	/** Every hardcore account's. */
	ALL_HARDCORE,
	/** Only group hardcore and Hardcore Main accounts': a regular hardcore account keeps its status. */
	GROUP_HARDCORE_ONLY;

	/** True when a death here costs this account type its status, so its regions and entrances count. */
	public boolean countsFor(HardcoreType accountType)
	{
		return this == ALL_HARDCORE || accountType.isAtRiskInGroupHardcoreRegions();
	}
}
