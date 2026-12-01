package com.escapecrystalnotify.location.regions;

import lombok.Getter;

@Getter
public enum EntrancePlane {
    ANY(null),
    GROUND(0),
    FIRST_FLOOR(1),
    SECOND_FLOOR(2),
    THIRD_FLOOR(3);

    private final Integer planeLevel;

    EntrancePlane(Integer planeLevel) {
        this.planeLevel = planeLevel;
    }

    public boolean matchesPlane(int playerPlane) {
        return this.planeLevel == null || this.planeLevel == playerPlane;
    }
}
