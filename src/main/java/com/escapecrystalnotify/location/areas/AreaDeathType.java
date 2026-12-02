package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.account.HardcoreType;

/** Whose status a death in the area costs. */
public enum AreaDeathType
{
	/** Every hardcore account's. */
	UNSAFE,
	/** Only group hardcore and Hardcore Main accounts': a regular hardcore account keeps its status. */
	UNSAFE_HCGIM;

	/** True when a death here costs this account type its status, so its regions and entrances count. */
	public boolean countsFor(HardcoreType accountType)
	{
		return this == UNSAFE || accountType.isAtRiskInGroupHardcoreRegions();
	}
}
