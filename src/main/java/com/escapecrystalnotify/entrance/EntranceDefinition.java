package com.escapecrystalnotify.entrance;

import lombok.Getter;

import java.util.*;
import java.util.function.IntPredicate;

@Getter
public class EntranceDefinition {
    public EntranceWarningMode overlayType;
    public List<Integer> chunkIds;
    public EntranceDirection entranceDirection;
    public int[] entranceIds;
    public EntrancePlane planeLevel;
    public boolean escapeCrystalDisabled;
    public boolean logoutBugPossible;
    public EntranceTargetType objectType;
    public boolean isDebug;
    public boolean bossInstanced;
    public boolean closest;
    public Map<Integer, IntPredicate> varbitConstraints;

    public EntranceDefinition withClosest() {
        this.closest = true;
        return this;
    }

    public EntranceDefinition withInstancedBoss() {
        this.bossInstanced = true;
        return this;
    }

    public EntranceDefinition withVarbitConstraints(List<Map<Integer, IntPredicate>> constraints) {
        Map<Integer, IntPredicate> combined = new HashMap<>();

        for (Map<Integer, IntPredicate> map : constraints) {
            combined.putAll(map);
        }

        this.varbitConstraints = combined;

        return this;
    }

    public EntranceDefinition(int entranceId, boolean isDebug) {
        this(EntranceWarningMode.DEPRIORITIZED_WITH_HIGHLIGHT, null,
            EntranceTargetType.ANY, entranceId);
        this.isDebug = isDebug;
    }

    public EntranceDefinition(EntranceWarningMode overlayType, List<Integer> chunkIds, EntranceTargetType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = null;
        this.entranceIds = entranceIds;
        this.planeLevel = EntrancePlane.ANY;
        this.escapeCrystalDisabled = false;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public EntranceDefinition(EntranceWarningMode overlayType, EntranceDirection entranceDirection, List<Integer> chunkIds, EntranceTargetType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = entranceDirection;
        this.entranceIds = entranceIds;
        this.planeLevel = EntrancePlane.ANY;
        this.escapeCrystalDisabled = false;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public EntranceDefinition(EntranceWarningMode overlayType, List<Integer> chunkIds, EntrancePlane planeLevel, EntranceTargetType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = null;
        this.entranceIds = entranceIds;
        this.planeLevel = planeLevel;
        this.escapeCrystalDisabled = false;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public EntranceDefinition(EntranceWarningMode overlayType, EntranceDirection entranceDirection, List<Integer> chunkIds, EntrancePlane planeLevel, EntranceTargetType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = entranceDirection;
        this.entranceIds = entranceIds;
        this.planeLevel = planeLevel;
        this.escapeCrystalDisabled = false;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public EntranceDefinition(EntranceWarningMode overlayType, List<Integer> chunkIds, boolean escapeCrystalDisabled, EntranceTargetType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = null;
        this.entranceIds = entranceIds;
        this.planeLevel = EntrancePlane.ANY;
        this.escapeCrystalDisabled = escapeCrystalDisabled;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public EntranceDefinition(EntranceWarningMode overlayType, EntranceDirection entranceDirection, List<Integer> chunkIds, boolean escapeCrystalDisabled, EntranceTargetType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = entranceDirection;
        this.entranceIds = entranceIds;
        this.planeLevel = EntrancePlane.ANY;
        this.escapeCrystalDisabled = escapeCrystalDisabled;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public EntranceDefinition(EntranceWarningMode overlayType, List<Integer> chunkIds, EntrancePlane planeLevel, boolean escapeCrystalDisabled, EntranceTargetType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = null;
        this.entranceIds = entranceIds;
        this.planeLevel = planeLevel;
        this.escapeCrystalDisabled = escapeCrystalDisabled;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public EntranceDefinition(EntranceWarningMode overlayType, EntranceDirection entranceDirection, List<Integer> chunkIds, EntrancePlane planeLevel, boolean escapeCrystalDisabled, EntranceTargetType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = entranceDirection;
        this.entranceIds = entranceIds;
        this.planeLevel = planeLevel;
        this.escapeCrystalDisabled = escapeCrystalDisabled;
        this.logoutBugPossible = false;
        this.objectType = objectType;
    }

    public EntranceDefinition(EntranceWarningMode overlayType, List<Integer> chunkIds, boolean escapeCrystalDisabled, boolean logoutBugPossible, EntranceTargetType objectType, int...entranceIds) {
        this.overlayType = overlayType;
        this.chunkIds = chunkIds;
        this.entranceDirection = null;
        this.entranceIds = entranceIds;
        this.planeLevel = EntrancePlane.ANY;
        this.escapeCrystalDisabled = escapeCrystalDisabled;
        this.logoutBugPossible = logoutBugPossible;
        this.objectType = objectType;
    }

    public Set<Integer> getConstraintVarbitIds() {
        if (this.varbitConstraints == null) return new HashSet<>();
        return this.varbitConstraints.keySet();
    }
}
