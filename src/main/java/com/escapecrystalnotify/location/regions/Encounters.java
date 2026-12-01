package com.escapecrystalnotify.location.regions;

import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.gameval.ItemID;

/**
 * The bosses and raids the side panel lists. Each one's icon is on its table entry and its default
 * warning threshold on its entrance, or on the entry itself when it has no entrance.
 */
public final class Encounters {
    /** The usual default, and the fallback for anything without an entrance threshold, such as a debug entrance. */
    public static final int DEFAULT_SECONDS = 4;

    private static final Set<RegionDefinition> WITH_ENTRANCE = EnumSet.noneOf(RegionDefinition.class);
    private static final List<RegionDefinition> ALL = Arrays.stream(RegionDefinition.values())
        .filter(Encounters::supported).sorted(Comparator.comparing(RegionDefinition::getRegionName))
        .collect(Collectors.toUnmodifiableList());
    static {
        for (RegionDefinition region : RegionDefinition.values()) {
            if (supported(region) && region.getRegionEntrance() != null) {
                if (!region.getRegionEntrance().isEscapeCrystalDisabled() && region.getRegionEntrance().getOverlayType().canHighlight()) {
                    WITH_ENTRANCE.add(region);
                }
            }
        }
    }

    private Encounters() {}

    public static boolean supported(RegionDefinition region) {
        return region.getRegionType() == RegionType.BOSSES
            || region.getRegionType() == RegionType.RAIDS;
    }

    public static List<RegionDefinition> all() {
        return ALL;
    }

    /** The boss or raid an entrance belongs to, or null for another entry's entrance or one outside the table. */
    public static RegionDefinition forEntrance(EntranceDefinition entrance) {
        RegionDefinition owner = RegionIndex.owner(entrance);
        return owner != null && supported(owner) ? owner : null;
    }

    public static boolean hasEntrance(RegionDefinition region) {
        return WITH_ENTRANCE.contains(region);
    }

    public static int icon(RegionDefinition region) {
        return supported(region) && region.getIcon() != -1 ? region.getIcon() : ItemID.TOB_TELEPORT;
    }

    /** The default maximum crystal setting in seconds, used until the player chooses their own. */
    public static int defaultSeconds(RegionDefinition region) {
        EntranceDefinition entrance = region.getRegionEntrance();
        if (entrance != null && entrance.getDefaultWarnThreshold() != -1) return entrance.getDefaultWarnThreshold();
        return region.getWarnThreshold() != -1 ? region.getWarnThreshold() : DEFAULT_SECONDS;
    }
}
