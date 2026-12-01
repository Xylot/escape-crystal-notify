package com.escapecrystalnotify.location.regions;

import com.escapecrystalnotify.account.HardcoreType;

/** Whose status a death in a region costs. */
public enum RegionDeathType {
    /** Every hardcore account's. */
    UNSAFE,
    /** Only group hardcore and Hardcore Main accounts': a regular hardcore account keeps its status. */
    UNSAFE_HCGIM;

    /** True when a death here costs this account type its status, so its regions and entrances count. */
    public boolean countsFor(HardcoreType accountType) {
        return this == UNSAFE || accountType.isAtRiskInGroupHardcoreRegions();
    }
}
