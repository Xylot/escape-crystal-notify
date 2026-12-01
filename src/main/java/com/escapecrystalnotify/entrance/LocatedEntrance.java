package com.escapecrystalnotify.entrance;

import com.escapecrystalnotify.location.regions.EntranceDefinition;
import com.escapecrystalnotify.location.regions.EntranceWarningMode;
import com.escapecrystalnotify.util.Chunks;
import lombok.Getter;
import net.runelite.api.coords.WorldPoint;

/** An entrance definition matched to the object or NPC that spawned, with where and as what it first appeared. */
@Getter
public class LocatedEntrance {
    private final EntranceTarget target;
    private final EntranceDefinition definition;
    private final WorldPoint initialWorldPoint;
    private final int initialTargetId;


    public LocatedEntrance(EntranceTarget target, EntranceDefinition definition, WorldPoint initialWorldPoint, int initialTargetId) {
        this.target = target;
        this.definition = definition;
        this.initialWorldPoint = initialWorldPoint;
        this.initialTargetId = initialTargetId;
    }

    public boolean hasMoved() {
        return Chunks.id(this.target.getWorldLocation()) != Chunks.id(initialWorldPoint);
    }

    public boolean hasChangedTargetId() {
        return this.target.getId() != this.initialTargetId;
    }

    public boolean isChunkless() {
        return this.definition.getChunkIds() == null;
    }

    public boolean isEntranceInValidChunk() {
        if (this.isChunkless()) return true;
        return this.definition.getChunkIds().contains(Chunks.id(this.target.getWorldLocation()));
    }

    public boolean canHighlight() {
        return this.definition.getOverlayType().canHighlight();
    }

    public boolean canDeprioritize() {
        return this.definition.getOverlayType().canDeprioritize() && !this.definition.isEscapeCrystalDisabled();
    }

    public boolean shouldDeprioritizeForLogoutBug() {
        return this.definition.isLogoutBugPossible() && !this.definition.isEscapeCrystalDisabled();
    }

    public boolean isPrioritized() {
        return this.definition.getOverlayType() == EntranceWarningMode.PRIORITIZED_WITH_HIGHLIGHT;
    }

    public boolean matchesPlayerPlane(int playerPlane) {
        return this.definition.getPlaneLevel().matchesPlane(playerPlane);
    }

    public boolean isPlayerPastEntrance(WorldPoint playerWorldPoint) {
        if (this.definition.getEntranceDirection() == null) return false;

        int entranceTileX = this.target.getWorldLocation().getX();
        int entranceTileY = this.target.getWorldLocation().getY();
        int playerTileX = playerWorldPoint.getX();
        int playerTileY = playerWorldPoint.getY();

        switch (this.definition.getEntranceDirection()) {
            case NORTHWARD:
                return playerTileY > entranceTileY;
            case NORTHWARD_INCLUSIVE:
                return playerTileY >= entranceTileY;
            case SOUTHWARD:
                return playerTileY < entranceTileY;
            case SOUTHWARD_INCLUSIVE:
                return playerTileY <= entranceTileY;
            case EASTWARD:
                return playerTileX > entranceTileX;
            case EASTWARD_INCLUSIVE:
                return playerTileX >= entranceTileX;
            case WESTWARD:
                return playerTileX < entranceTileX;
            case WESTWARD_INCLUSIVE:
                return playerTileX <= entranceTileX;
            default:
                return false;
        }
    }
}
