package com.escapecrystalnotify.location.regions;

import lombok.Getter;


/** Chunks inside listed regions that never warn, such as basements below a boss region. */
public enum RegionChunkExclusions {

    LUMBRIDGE_BASEMENT(822449, 822450, 822451, 824497, 824498), // In region 12950.
    EVIL_DAVE_BASEMENT(787666, 787667, 787668, 787669, 789714, 789715, 789716, 789717); // In region 12442.

    @Getter
    private final int[] chunkIds;

    RegionChunkExclusions(int... chunkIds) {
        this.chunkIds = chunkIds;
    }

}
