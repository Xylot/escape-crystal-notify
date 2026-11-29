package com.escapecrystalnotify.entrance;

import lombok.Getter;

import java.util.*;
import java.util.function.IntPredicate;

@Getter
public class RegionEntrance {
    public RegionEntranceOverlayType overlayType;
    public List<Integer> chunkIds;
    public RegionEntranceDirection entranceDirection;
    public int[] entranceIds;
    public RegionEntrancePlaneLevel planeLevel;
    public boolean escapeCrystalDisabled;
    public boolean logoutBugPossible;
    public RegionEntranceObjectType objectType;
    public boolean isDebug;
    public boolean bossInstanced;
    public boolean closest;
    public Map<Integer, IntPredicate> varbitConstraints;

    public RegionEntrance withClosest() {
        this.closest = true;
        return this;
    }

    public RegionEntrance withInstancedBoss() {
        this.bossInstanced = true;
        return this;
    }

    public RegionEntrance withVarbitConstraints(List<Map<Integer, IntPredicate>> constraints) {
        Map<Integer, IntPredicate> combined = new HashMap<>();

        for (Map<Integer, IntPredicate> map : constraints) {
            combined.putAll(map);
        }

        this.varbitConstraints = combined;

        return this;
    }

    public RegionEntrance(int entranceId, boolean isDebug) {
        this(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, null,
            RegionEntranceObjectType.ANY, entranceId);
        this.isDebug = isDebug;
    }

    public RegionEntrance(RegionEntranceOverlayType overlayType, List<Integer> chunkIds, RegionEntranceObjectType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = null;
        this.entranceIds = entranceIds;
        this.planeLevel = RegionEntrancePlaneLevel.ANY;
        this.escapeCrystalDisabled = false;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public RegionEntrance(RegionEntranceOverlayType overlayType, RegionEntranceDirection entranceDirection, List<Integer> chunkIds, RegionEntranceObjectType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = entranceDirection;
        this.entranceIds = entranceIds;
        this.planeLevel = RegionEntrancePlaneLevel.ANY;
        this.escapeCrystalDisabled = false;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public RegionEntrance(RegionEntranceOverlayType overlayType, List<Integer> chunkIds, RegionEntrancePlaneLevel planeLevel, RegionEntranceObjectType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = null;
        this.entranceIds = entranceIds;
        this.planeLevel = planeLevel;
        this.escapeCrystalDisabled = false;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public RegionEntrance(RegionEntranceOverlayType overlayType, RegionEntranceDirection entranceDirection, List<Integer> chunkIds, RegionEntrancePlaneLevel planeLevel, RegionEntranceObjectType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = entranceDirection;
        this.entranceIds = entranceIds;
        this.planeLevel = planeLevel;
        this.escapeCrystalDisabled = false;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public RegionEntrance(RegionEntranceOverlayType overlayType, List<Integer> chunkIds, boolean escapeCrystalDisabled, RegionEntranceObjectType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = null;
        this.entranceIds = entranceIds;
        this.planeLevel = RegionEntrancePlaneLevel.ANY;
        this.escapeCrystalDisabled = escapeCrystalDisabled;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public RegionEntrance(RegionEntranceOverlayType overlayType, RegionEntranceDirection entranceDirection, List<Integer> chunkIds, boolean escapeCrystalDisabled, RegionEntranceObjectType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = entranceDirection;
        this.entranceIds = entranceIds;
        this.planeLevel = RegionEntrancePlaneLevel.ANY;
        this.escapeCrystalDisabled = escapeCrystalDisabled;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public RegionEntrance(RegionEntranceOverlayType overlayType, List<Integer> chunkIds, RegionEntrancePlaneLevel planeLevel, boolean escapeCrystalDisabled, RegionEntranceObjectType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = null;
        this.entranceIds = entranceIds;
        this.planeLevel = planeLevel;
        this.escapeCrystalDisabled = escapeCrystalDisabled;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public RegionEntrance(RegionEntranceOverlayType overlayType, RegionEntranceDirection entranceDirection, List<Integer> chunkIds, RegionEntrancePlaneLevel planeLevel, boolean escapeCrystalDisabled, RegionEntranceObjectType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = entranceDirection;
        this.entranceIds = entranceIds;
        this.planeLevel = planeLevel;
        this.escapeCrystalDisabled = escapeCrystalDisabled;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public RegionEntrance(RegionEntranceOverlayType overlayType, List<Integer> chunkIds, boolean escapeCrystalDisabled, boolean logoutBugPossible, RegionEntranceObjectType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = null;
        this.entranceIds = entranceIds;
        this.planeLevel = RegionEntrancePlaneLevel.ANY;
        this.escapeCrystalDisabled = escapeCrystalDisabled;
        this.logoutBugPossible = logoutBugPossible;
        this.objectType = objectType;
    }

    public Set<Integer> getConstraintVarbitIds() {
        if (this.varbitConstraints == null) return new HashSet<>();
        return this.varbitConstraints.keySet();
    }
}
