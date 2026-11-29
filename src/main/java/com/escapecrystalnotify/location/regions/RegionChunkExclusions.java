package com.escapecrystalnotify.location.regions;

import lombok.Getter;

import java.util.Arrays;
import java.util.HashSet;
import java.util.stream.Collectors;

public enum RegionChunkExclusions {

    LUMBRIDGE_BASEMENT(822449, 822450, 822451, 824497, 824498), // In region 12950.
    EVIL_DAVE_BASEMENT(787666, 787667, 787668, 787669, 789714, 789715, 789716, 789717); // In region 12442.

    @Getter
    private final int[] chunkIds;

    RegionChunkExclusions(int... chunkIds) {
        this.chunkIds = chunkIds;
    }

    public static HashSet<Integer> getAllExcludedChunkIds() {
        return Arrays.stream(RegionChunkExclusions.values())
                .flatMap(region -> Arrays.stream(region.getChunkIds()).boxed())
                .collect(Collectors.toCollection(HashSet::new));
    }

}
