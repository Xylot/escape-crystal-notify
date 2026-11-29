package com.escapecrystalnotify.location.regions;

import com.escapecrystalnotify.entrance.EntranceDefinition;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.gameval.ItemID;

import static com.escapecrystalnotify.location.regions.RegionDefinition.*;

/**
 * The bosses and raids the side panel lists, each with its icon and default maximum crystal setting.
 * Entrance detection uses the region table directly; this only groups its regions into encounters.
 */
public final class Encounters {
    /** Used when an encounter has not chosen its own default. */
    public static final int DEFAULT_SECONDS = 4;

    private static final Map<RegionDefinition, Encounter> ENCOUNTERS = new EnumMap<>(RegionDefinition.class);
    /** Each region that belongs to an encounter listed under another region, such as its entrance or lobby. */
    private static final Map<RegionDefinition, RegionDefinition> PARTS = new EnumMap<>(RegionDefinition.class);
    static {
        // Encounter, side panel icon, default maximum crystal setting in seconds, then the other regions it covers.
        add(BOSS_ABYSSAL_SIRE, ItemID.ABYSSALSIRE_PET, 2);
        add(BOSS_AMOXLIATL, ItemID.AMOXLIATLPET, 4);
        add(BOSS_ARAXXOR, ItemID.ARAXXORPET, 2);
        add(BOSS_ARTIO, ItemID.CALLISTO_PET, 2);
        add(BOSS_BARROWS, ItemID.BARROWS_DHAROK_HEAD, 5);
        add(BOSS_BRUTUS, ItemID.COWBOSSPET, 5);
        add(BOSS_BRYOPHYTA, ItemID.GB_MOSS_ESSENCE, 4, BOSS_BRYOPHYTA_ENTRANCE);
        add(BOSS_CALVARION, ItemID.VETION_PET, 2);
        add(BOSS_CERBERUS, ItemID.HELL_PET, 2);
        add(BOSS_COMMANDER_ZILYANA, ItemID.SARADOMINPET, 2);
        add(BOSS_CORP, ItemID.COREPET, 2);
        add(BOSS_CRAZY_ARCHAEOLOGIST, ItemID.FEDORA, 2);
        add(BOSS_DERANGED_ARCHAEOLOGIST, ItemID.FEDORA, 2);
        add(BOSS_DKS, ItemID.REXPET, 2);
        add(BOSS_DOOM_OF_MOKHAIOTL, ItemID.DOMPET, 2);
        add(BOSS_DUKE_SUCELLUS, ItemID.DUKESUCELLUSPET, 2);
        add(BOSS_FORTIS_COLOSSEUM, ItemID.SOLHEREDITPET, 2);
        add(BOSS_GAUNTLET, ItemID.GAUNTLETPET, 2, BOSS_GAUNTLET_LOBBY, BOSS_CORRUPTED_GAUNTLET);
        add(BOSS_GENERAL_GRAARDOR, ItemID.BANDOSPET, 2);
        add(BOSS_GIANT_MOLE, ItemID.MOLEPET, 4);
        add(BOSS_GROTESQUE_GUARDIANS, ItemID.DAWNPET, 2);
        add(BOSS_HESPORI, ItemID.HESPORI_SEED, 4);
        add(BOSS_HUEYCOATL, ItemID.HUEYPET, 4);
        add(BOSS_HYDRA, ItemID.HYDRAPET, 2);
        add(BOSS_INFERNO, ItemID.INFERNOPET, 2, BOSS_INFERNO_ENTRANCE);
        add(BOSS_KING_BLACK_DRAGON, ItemID.KBDPET, 2, BOSS_KING_BLACK_DRAGON_ENTRANCE);
        add(BOSS_KQ, ItemID.KQPET_WALKING, 2);
        add(BOSS_KRAKEN, ItemID.KRAKENPET, 4);
        add(BOSS_KREEARRA, ItemID.ARMADYLPET, 2);
        add(BOSS_KRIL_TSUTSAROTH, ItemID.ZAMORAKPET, 2);
        add(BOSS_MAD_ANGEL, ItemID.MADANGELPET, 2);
        add(BOSS_MAGGOT_KING, ItemID.MAGGOTKINGPET, 2, BOSS_MAGGOT_KING_ENTRANCE);
        add(BOSS_MIMIC, ItemID.TRAIL_MIMIC_CASKET, 2, BOSS_MIMIC_ENTRANCE);
        add(BOSS_MYSTERIOUS_FIGURE, ItemID.ANCIENT_ICON, 2);
        add(BOSS_NEX, ItemID.NEXPET, 2);
        add(BOSS_NIGHTMARE, ItemID.NIGHTMAREPET, 2, BOSS_NIGHTMARE_ENTRANCE);
        add(BOSS_OBOR, ItemID.HILLGIANT_BOSS_CLUB, 4);
        add(BOSS_PERILOUS_MOONS, ItemID.DUAL_MACUAHUITL, 3);
        add(BOSS_PHANTOM_MUSPAH, ItemID.MUSPAHPET, 2);
        add(BOSS_PRIFDDINAS_RABBIT, ItemID.HUNTING_RABBIT_FOOT, 2, BOSS_PRIFDDINAS_RABBIT_ENTRANCE);
        add(BOSS_ROYAL_TITANS, ItemID.RTBRANDAPET, 3);
        add(BOSS_SARACHNIS, ItemID.SARACHNISPET, 3);
        add(BOSS_SCURRIUS, ItemID.SCURRIUSPET, 4);
        add(BOSS_SHELLBANE_GRYPHON, ItemID.GRYPHONBOSSPET, 3, BOSS_SHELLBANE_GRYPHON_ENTRANCE);
        add(BOSS_SKOTIZO, ItemID.SKOTIZOPET, 2);
        add(BOSS_SMOKE_DEVIL, ItemID.SMOKEPET, 4);
        add(BOSS_SPINDEL, ItemID.VENENATIS_PET, 2);
        add(BOSS_THE_LEVIATHAN, ItemID.LEVIATHANPET, 2, BOSS_THE_LEVIATHAN_ENTRANCE);
        add(BOSS_THE_WHISPERER, ItemID.WHISPERERPET, 2);
        add(BOSS_TZHAAR_FIGHT_CAVES, ItemID.JAD_PET, 2, BOSS_TZHAAR_FIGHT_CAVES_ENTRANCE);
        add(BOSS_VARDORVIS, ItemID.VARDORVISPET, 2);
        add(BOSS_VORKATH, ItemID.VORKATHPET, 2);
        add(BOSS_WINTERTODT, ItemID.PHOENIXPET, 8, BOSS_WINTERTODT_ENTRANCE);
        add(BOSS_YAMA, ItemID.YAMAPET, 2);
        add(BOSS_ZALCANO, ItemID.ZALCANOPET, 2);
        add(BOSS_ZULRAH, ItemID.SNAKEPET, 2, BOSS_ZULRAH_ENTRANCE);
        add(RAIDS_CHAMBERS_OF_XERIC, ItemID.OLMPET, 2);
        add(RAIDS_THEATRE_OF_BLOOD, ItemID.VERZIKPET, 2, RAIDS_THEATRE_OF_BLOOD_ENTRANCE);
        add(RAIDS_TOMBS_OF_AMASCUT, ItemID.WARDENPET_TUMEKEN, 2, RAIDS_TOMBS_OF_AMASCUT_ENTRANCE, RAIDS_OSMUMTENS_BURIAL_CHAMBER);
    }

    private static final Map<EntranceDefinition, RegionDefinition> ENTRANCES = new IdentityHashMap<>();
    private static final Set<RegionDefinition> WITH_ENTRANCE = EnumSet.noneOf(RegionDefinition.class);
    private static final List<RegionDefinition> ALL = ENCOUNTERS.keySet().stream()
        .sorted(Comparator.comparing(RegionDefinition::getRegionName)).collect(Collectors.toUnmodifiableList());
    static {
        for (RegionDefinition region : RegionDefinition.values()) {
            if (supported(region) && region.getRegionEntrance() != null) {
                ENTRANCES.put(region.getRegionEntrance(), canonical(region));
                if (!region.getRegionEntrance().isEscapeCrystalDisabled() && region.getRegionEntrance().getOverlayType().canHighlight()) {
                    WITH_ENTRANCE.add(canonical(region));
                }
            }
        }
    }

    private Encounters() {}

    private static void add(RegionDefinition encounter, int icon, int defaultSeconds, RegionDefinition... parts) {
        ENCOUNTERS.put(encounter, new Encounter(icon, defaultSeconds));
        for (RegionDefinition part : parts) PARTS.put(part, encounter);
    }

    public static boolean supported(RegionDefinition region) {
        return region.getRegionType() == RegionType.BOSSES
            || region.getRegionType() == RegionType.RAIDS;
    }

    /** The encounter a region belongs to, such as the boss for its entrance region; otherwise the region itself. */
    public static RegionDefinition canonical(RegionDefinition region) {
        return PARTS.getOrDefault(region, region);
    }

    public static List<RegionDefinition> all() {
        return ALL;
    }

    public static RegionDefinition forEntrance(EntranceDefinition entrance) {
        return ENTRANCES.get(entrance);
    }

    public static boolean hasEntrance(RegionDefinition region) {
        return WITH_ENTRANCE.contains(canonical(region));
    }

    public static int icon(RegionDefinition region) {
        Encounter encounter = ENCOUNTERS.get(canonical(region));
        return encounter == null ? ItemID.TOB_TELEPORT : encounter.icon;
    }

    /** The default maximum crystal setting in seconds, used until the player chooses their own. */
    public static int defaultSeconds(RegionDefinition region) {
        Encounter encounter = ENCOUNTERS.get(canonical(region));
        return encounter == null ? DEFAULT_SECONDS : encounter.defaultSeconds;
    }

    private static final class Encounter {
        final int icon;
        final int defaultSeconds;

        Encounter(int icon, int defaultSeconds) {
            this.icon = icon;
            this.defaultSeconds = defaultSeconds;
        }
    }
}
