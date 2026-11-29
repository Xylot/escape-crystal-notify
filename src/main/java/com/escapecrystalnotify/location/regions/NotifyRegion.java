package com.escapecrystalnotify.location.regions;

import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.entrance.RegionEntrance;
import com.escapecrystalnotify.entrance.RegionEntranceDirection;
import com.escapecrystalnotify.entrance.RegionEntranceObjectType;
import com.escapecrystalnotify.entrance.RegionEntranceOverlayType;
import com.escapecrystalnotify.entrance.RegionEntrancePlaneLevel;
import lombok.Getter;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarbitID;

import java.util.*;
import java.util.stream.Collectors;

public enum NotifyRegion {

    /*
    Credit to the 'discord' Runelite plugin for many of the region IDs:

    https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/discord/DiscordGameEventType.java
     */

    BOSS_BRUTUS("Brutus", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(833947), RegionEntranceObjectType.GAME_OBJECT, ObjectID.FENCEGATE_R_COWBOSS_START, ObjectID.FENCEGATE_L_COWBOSS_START).withInstancedBoss(), List.of(829849, 829850, 829851, 829852, 831894, 831895, 831896, 831897, 831898, 831899, 831900, 833942, 833943, 833944, 833945, 833946, 833947, 833948, 835990, 835991, 835992, 835993, 835994, 835995, 835996), 12850, 12851, 13106, 13107),
    BOSS_SHELLBANE_GRYPHON("Shellbane Gryphon", RegionType.BOSSES, RegionDeathType.UNSAFE, 12682),
    BOSS_SHELLBANE_GRYPHON_ENTRANCE("Shellbane Gryphon Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, null, RegionEntranceObjectType.GAME_OBJECT, 58439), false, 12582),
    BOSS_MAGGOT_KING("Maggot King", RegionType.BOSSES, RegionDeathType.UNSAFE, 11645),
    BOSS_MAGGOT_KING_ENTRANCE("Maggot King Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(685013), RegionEntranceObjectType.GAME_OBJECT, ObjectID.DARKWOOD_TREE_DOORWAY01_4X3), List.of(685013), 10618),
    BOSS_MAD_ANGEL("Mad Angel", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.WESTWARD, List.of(649492, 649493), RegionEntranceObjectType.GAME_OBJECT, 62250), 10018),
    BOSS_ABYSSAL_SIRE("Abyssal Sire", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.PRIORITIZED_WITH_HIGHLIGHT, List.of(774740, 774742, 780884, 780886), RegionEntranceObjectType.GAME_OBJECT, ObjectID.NEXUS_EYE_YELLOW_MIDDLE, ObjectID.NEXUS_EYE_YELLOW_LEFT, ObjectID.NEXUS_EYE_YELLOW_RIGHT, ObjectID.NEXUS_EYE_GREEN_MIDDLE, ObjectID.NEXUS_EYE_GREEN_LEFT, ObjectID.NEXUS_EYE_GREEN_RIGHT), 11851, 11850, 12106, 12363, 12362),
    BOSS_AMOXLIATL("Amoxliatl", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(410803, 410804), RegionEntranceObjectType.GAME_OBJECT, ObjectID.VMQ3_RUINS_DOOR_MULTI), 5446, 6294, 6550),
    BOSS_ARAXXOR("Araxxor", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(935114, 935115, 937162, 937163), RegionEntranceObjectType.GAME_OBJECT, ObjectID.ARAXXOR_BOSS_TUNNEL_MULTI), 14489, 14745),
    BOSS_ARTIO("Artio", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.PRIORITIZED_WITH_HIGHLIGHT, List.of(797131), RegionEntranceObjectType.GAME_OBJECT, ObjectID.WILD_CALLISTO_SINGLES_ENTRANCE01), 7092, 12345),
    BOSS_BARROWS("Barrows", RegionType.BOSSES, RegionDeathType.UNSAFE, 14131, 14231),
    BOSS_BRYOPHYTA("Bryophyta", RegionType.BOSSES, RegionDeathType.UNSAFE, 12955),
    BOSS_BRYOPHYTA_ENTRANCE("Bryophyta Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(812245), RegionEntranceObjectType.GAME_OBJECT, ObjectID.GB_MOSS_DOOR_IN), List.of(812245), 12698),
    BOSS_CALVARION("Calvar'ion", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.PRIORITIZED_WITH_HIGHLIGHT, List.of(813516), RegionEntranceObjectType.GAME_OBJECT, ObjectID.WILD_VETION_SINGLES_ENTRANCE01), 7604, 12601),
    BOSS_CERBERUS("Cerberus", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(329884, 333982, 340124), RegionEntranceObjectType.GAME_OBJECT, ObjectID.HELLHOUND_WINCH), 4883, 5139, 5140, 5395),
    BOSS_COMMANDER_ZILYANA("Commander Zilyana", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.WESTWARD_INCLUSIVE, List.of(744082), RegionEntranceObjectType.GAME_OBJECT, ObjectID.GODWARS_DUNGEON_DOOR_SARADOMIN), 11601, 11602, 11858),
    BOSS_CORP("Corporeal Beast", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.EASTWARD, List.of(760339, 760340), RegionEntranceObjectType.GAME_OBJECT, ObjectID.CORP_BEAST_ENTRANCE), 11842, 11844),
    BOSS_CRAZY_ARCHAEOLOGIST("Crazy Archaeologist", RegionType.BOSSES, RegionDeathType.UNSAFE, 11833),
    BOSS_DERANGED_ARCHAEOLOGIST("Deranged Archaeologist", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.SOUTHWARD, List.of(942544), RegionEntranceObjectType.GAME_OBJECT, ObjectID.FOSSIL_FLORA_SWAMP_FALLEN_TRUNK), 14650, 14649),
    BOSS_DKS("Dagannoth Kings", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(487969), RegionEntranceObjectType.GAME_OBJECT, ObjectID.DAGEXP_BOSSROOMLADDER_DOWN), 7492, 11588, 11589),
    BOSS_DOOM_OF_MOKHAIOTL("Doom of Mokhaiotl", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(335018, 337066), false, true, RegionEntranceObjectType.GAME_OBJECT, ObjectID.DOM_ENTRANCE), 5268, 5269, 13668, 14180),
    BOSS_DUKE_SUCELLUS("Duke Sucellus", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.NORTHWARD, List.of(776996), RegionEntranceObjectType.GAME_OBJECT, ObjectID.DT2_GHORROCK_GATE_BOSS), 12132),
    BOSS_GAUNTLET_LOBBY("The Gauntlet Lobby", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(776958), RegionEntranceObjectType.GAME_OBJECT, ObjectID.GAUNTLET_ENTRANCE_HM_ENABLED, ObjectID.GAUNTLET_ENTRANCE), 12127),
    BOSS_GAUNTLET("The Gauntlet", RegionType.BOSSES, RegionDeathType.UNSAFE, 7512),
    BOSS_CORRUPTED_GAUNTLET("Corrupted Gauntlet", RegionType.BOSSES, RegionDeathType.UNSAFE, 7768),
    BOSS_FORTIS_COLOSSEUM("Fortis Colosseum", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(464036), RegionEntranceObjectType.GAME_OBJECT, ObjectID.COLOSSEUM_ENTRANCE), 7216, 7316),
    BOSS_GENERAL_GRAARDOR("General Graardor", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.EASTWARD_INCLUSIVE, List.of(731805), RegionEntranceObjectType.GAME_OBJECT, ObjectID.GODWARS_DUNGEON_DOOR_BANDOS), 11347),
    BOSS_GIANT_MOLE("Giant Mole", RegionType.BOSSES, RegionDeathType.UNSAFE, 6993, 6992),
    BOSS_GROTESQUE_GUARDIANS("Grotesque Guardians", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(876986, 876987), RegionEntrancePlaneLevel.SECOND_FLOOR, RegionEntranceObjectType.GAME_OBJECT, ObjectID.SLAYER_ROOF_ENTRANCE_UNLOCKED, ObjectID.SLAYER_ROOF_ENTRANCE), 6727, 13623),
    BOSS_HESPORI("Hespori", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(318700, 318701, 320748, 320749), RegionEntranceObjectType.GAME_OBJECT, ObjectID.HESPORI_PLANT_FULLYGROWN, ObjectID.HESPORI_PATCH), 5021),
    BOSS_HUEYCOATL("The Hueycoatl", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.SOUTHWARD, List.of(389530, 391578), RegionEntranceObjectType.GAME_OBJECT, ObjectID.HUEY_FIGHT_ENTRANCE_OUTAREA, ObjectID.HUEY_FIGHT_ENTRANCE), List.of(383384, 383385, 383386, 383387, 383388, 385432, 385433, 385434, 385435, 385436, 387480, 387481, 387482, 387483, 387484, 389528, 389529, 389530, 389531, 389532, 391576, 391577, 391578, 391579, 391580), 5939),
    BOSS_HYDRA("Alchemical Hydra", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.EASTWARD, null, RegionEntranceObjectType.GAME_OBJECT, ObjectID.KARUULM_HYDRA_ROOM_DOOR, ObjectID.KARUULM_HYDRA_ROOM_DOOR_M), 5536),
    BOSS_INFERNO("The Inferno", RegionType.BOSSES, RegionDeathType.UNSAFE_HCGIM, 9043),
    BOSS_INFERNO_ENTRANCE("The Inferno Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE_HCGIM, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(637567, 637568, 637569, 639615, 639616, 639617), RegionEntranceObjectType.GAME_OBJECT, ObjectID.INFERNO_ENTRANCE_OP, ObjectID.INFERNO_ENTRANCE), 9807, 9808, 10063, 10064),
    BOSS_KING_BLACK_DRAGON("King Black Dragon", RegionType.BOSSES, RegionDeathType.UNSAFE, 9033, 12448),
    BOSS_KING_BLACK_DRAGON_ENTRANCE("King Black Dragon Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.PRIORITIZED_WITH_HIGHLIGHT, List.of(785665), RegionEntranceObjectType.GAME_OBJECT, ObjectID.DRAGONKINGINLEVER), List.of(785665, 785666), 12192),
    BOSS_KQ("Kalphite Queen", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(898211), RegionEntranceObjectType.GAME_OBJECT, ObjectID.KALPHITE_CHAMBER_ENTRANCE_UPDATE, ObjectID.KALPHITE_CHAMBER_ENTRANCE_WITHROPE_NORMAL), 13972),
    BOSS_KRAKEN("Kraken", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.NORTHWARD, List.of(584932), RegionEntranceObjectType.GAME_OBJECT, ObjectID.SLAYER_CAVE_KRAKEN_BOSS_ENTRANCE), 9116),
    BOSS_KREEARRA("Kree'arra", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.NORTHWARD_INCLUSIVE, List.of(725653), RegionEntranceObjectType.GAME_OBJECT, ObjectID.GODWARS_DUNGEON_DOOR_ARMADYL), 11346),
    BOSS_KRIL_TSUTSAROTH("K'ril Tsutsaroth", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.SOUTHWARD_INCLUSIVE, List.of(748186), RegionEntranceObjectType.GAME_OBJECT, ObjectID.GODWARS_DUNGEON_DOOR_ZAMORAK), 11603),
    BOSS_MIMIC("The Mimic", RegionType.BOSSES, RegionDeathType.UNSAFE, 10819),
    BOSS_MIMIC_ENTRANCE("The Mimic Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(420286), RegionEntrancePlaneLevel.FIRST_FLOOR, RegionEntranceObjectType.GAME_OBJECT, ObjectID.TRAIL_MIMIC_ENABLER), false, List.of(420286), 6455),
    BOSS_MYSTERIOUS_FIGURE("Mysterious Figure", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, null, true, RegionEntranceObjectType.GAME_OBJECT, ObjectID.DT2_HIDEOUT_ALTAR_OP), 12432),
    BOSS_NEX("Nex", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.EASTWARD, List.of(744074), RegionEntranceObjectType.GAME_OBJECT, ObjectID.NEX_FIGHT_BARRIER, ObjectID.NEX_FIGHT_BARRIER_BUSY), 11344, 11345, 11600, 11601),
    BOSS_NIGHTMARE("Nightmare of Ashihama", RegionType.BOSSES, RegionDeathType.UNSAFE, 15515),
    BOSS_NIGHTMARE_ENTRANCE("Nightmare of Ashihama Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(974019, 974020, 974022, 976067, 976068, 976070), RegionEntranceObjectType.ANY, NpcID.NIGHTMARE_ENTRY_READY, NpcID.NIGHTMARE_ENTRY_OPEN, NpcID.NIGHTMARE_ENTRY_CLOSED_01, NpcID.NIGHTMARE_ENTRY_CLOSED_02, NpcID.NIGHTMARE_ENTRY_CLOSED_03, ObjectID.NIGHTMARE_CHALLENGE_PORTAL), 15256),
    BOSS_OBOR("Obor", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(791757), RegionEntranceObjectType.GAME_OBJECT, ObjectID.HILLGIANT_BOSS_ENTRANCE_R, ObjectID.HILLGIANT_BOSS_ENTRANCE_L), 12441),
    BOSS_PERILOUS_MOONS("Perilous Moons", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(361652, 369847, 375988), RegionEntrancePlaneLevel.GROUND, RegionEntranceObjectType.GAME_OBJECT, ObjectID.PMOON_ENTRY_STATUE_BLOOD, ObjectID.PMOON_ENTRY_STATUE_BLUE, ObjectID.PMOON_ENTRY_STATUE_ECLIPSE), 5525, 5526, 5527, 5528, 5782, 5783, 6037, 6038, 6039),
    BOSS_PHANTOM_MUSPAH("Phantom Muspah", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(744713), RegionEntranceObjectType.GAME_OBJECT, ObjectID.GHORROCK_DUNGEON_CAVE_ENTRY), 11330, 11681),
    BOSS_PRIFDDINAS_RABBIT("Prifddinas Rabbit", RegionType.BOSSES, RegionDeathType.UNSAFE, 13252),
    BOSS_PRIFDDINAS_RABBIT_ENTRANCE("Prifddinas Rabbit Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(580011), RegionEntranceObjectType.GAME_OBJECT, ObjectID.PRIF_RABBIT_CAVE_ENTRANCE), false, List.of(577962, 577963, 580011), 9013),
    BOSS_ROYAL_TITANS("Royal Titans", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(754860), RegionEntranceObjectType.GAME_OBJECT, ObjectID.ROYAL_TITANS_ENTRANCE), 11669, 11925),
    BOSS_SARACHNIS("Sarachnis", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.SOUTHWARD, List.of(472279), RegionEntranceObjectType.GAME_OBJECT, ObjectID.HOSDUN_SARACHNIS_ENTRANCE), 7322),
    BOSS_SCURRIUS("Scurrius", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.EASTWARD, List.of(840913), RegionEntranceObjectType.GAME_OBJECT, ObjectID.RAT_BOSS_ENTRANCE), 13210),
    BOSS_SKOTIZO("Skotizo", RegionType.BOSSES, RegionDeathType.UNSAFE, 9048),
    BOSS_SPINDEL("Spindel", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.PRIORITIZED_WITH_HIGHLIGHT, List.of(815572), RegionEntranceObjectType.GAME_OBJECT, ObjectID.WILD_VENENATIS_SINGLES_ENTRANCE01), 6580, 12602),
    BOSS_SMOKE_DEVIL("Thermonuclear smoke devil", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.PRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.WESTWARD, List.of(609437), RegionEntranceObjectType.GAME_OBJECT, ObjectID.SLAYER_CAVE_SMOKEDEVIL_BOSS_ENTRANCE), 9363, 9619),
    BOSS_THE_LEVIATHAN("The Leviathan", RegionType.BOSSES, RegionDeathType.UNSAFE, 8291),
    BOSS_THE_LEVIATHAN_ENTRANCE("The Leviathan Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(529188), false, true, RegionEntranceObjectType.GAME_OBJECT, ObjectID.DT2_SCAR_BOAT_CAMP), 8292),
    BOSS_THE_WHISPERER("The Whisperer", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, null, RegionEntranceObjectType.NPC, NpcID.WHISPERER_SPAWN), 10595),
    BOSS_TZHAAR_FIGHT_CAVES("Tzhaar Fight Caves", RegionType.BOSSES, RegionDeathType.UNSAFE_HCGIM, 9551),
    BOSS_TZHAAR_FIGHT_CAVES_ENTRANCE("Tzhaar Fight Caves Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE_HCGIM, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(623237), true, RegionEntranceObjectType.GAME_OBJECT, ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE), 9808),
    BOSS_VARDORVIS("Vardorvis", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(285100), RegionEntranceObjectType.GAME_OBJECT, ObjectID.DT2_STRANGLEWOOD_BOSS_ENTRY_OP, ObjectID.DT2_STRANGLEWOOD_BOSS_ENTRY), 4405, 4661),
    BOSS_VORKATH("Vorkath", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.NORTHWARD, List.of(582138), RegionEntranceObjectType.GAME_OBJECT, ObjectID.UNGAEL_CRATER_ENTRANCE), 9023),
    BOSS_WINTERTODT("Wintertodt", RegionType.BOSSES, RegionDeathType.UNSAFE, 6462),
    BOSS_WINTERTODT_ENTRANCE("Wintertodt Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.PRIORITIZED_WITH_HIGHLIGHT, List.of(416239, 418287), RegionEntranceObjectType.GAME_OBJECT, ObjectID.WINT_DOOR), List.of(416238, 416239, 418287, 418287), 6461),
    BOSS_YAMA("Yama", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(367851, 367852, 369899, 369900, 384237), RegionEntranceObjectType.NPC, NpcID.YAMA_THRONE_OCCUPIED, NpcID.VOICE_OF_YAMA_3OP), 5789, 6045),
    BOSS_ZALCANO("Zalcano", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, RegionEntranceDirection.SOUTHWARD, List.of(776949), RegionEntranceObjectType.GAME_OBJECT, ObjectID.ZALCANO_BARRIER), 12126),
    BOSS_ZULRAH("Zulrah", RegionType.BOSSES, RegionDeathType.UNSAFE, 9007, 9008),
    BOSS_ZULRAH_ENTRANCE("Zulrah Entrance", RegionType.BOSSES, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(565630, 567678), RegionEntranceObjectType.GAME_OBJECT, ObjectID.SNAKEBOSS_BOAT, ObjectID.SNAKEBOSS_BOAT_2OPS), List.of(561533, 561534, 563581, 563582, 565630, 567678),8751),
    DUNGEON_ANCIENT_CAVERN("Ancient Cavern", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 6483, 6995),
    DUNGEON_ANCIENT_GUTHIXIAN_TEMPLE("Ancient Guthixian Temple", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 15943, 16199, 16455, 16196, 16197, 16452, 16453),
    DUNGEON_APE_ATOLL("Ape Atoll Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11150, 10894),
    DUNGEON_ASGARNIAN_ICE_CAVES("Asgarnian Ice Caves", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11925, 12181),
    DUNGEON_BRIMHAVEN("Brimhaven Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10901, 10900, 10899, 10645, 10644, 10643),
    DUNGEON_BRINE_RAT_CAVERN("Brine Rat Cavern", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10910),
    DUNGEON_CATACOMBS_OF_KOUREND("Catacombs of Kourend", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 6557, 6556, 6813, 6812),
    DUNGEON_CHAMPIONS_CHALLENGE("Champions' Challenge", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 12696),
    DUNGEON_CHASM_OF_FIRE("Chasm of Fire", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 5789),
    DUNGEON_CORSAIR_COVE("Corsair Cove Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 8076, 8332),
    DUNGEON_CRANDOR("Crandor Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11414),
    DUNGEON_CRASH_SITE_CAVERN("Crash Site Cavern", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 8280, 8536),
    DUNGEON_DARKMEYER("Darkmeyer", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 14388),
    DUNGEON_DORGESHKAAN("Dorgesh-Kaan South Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10833),
    DUNGEON_DORGESHUUN_MINES("Dorgeshuun Mines", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 12950, 13206),
    DUNGEON_EDGEVILLE("Edgeville Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 12441, 12442, 12443, 12698),
    DUNGEON_ELEMENTAL_WORKSHOP("Elemental Workshop", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10906, 7760),
    DUNGEON_ELVEN_RABBIT_CAVE("Elven rabbit cave", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 13252),
    DUNGEON_EVIL_CHICKENS_LAIR("Evil Chicken's Lair", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9796),
    DUNGEON_EXPERIMENT_CAVE("Experiment Cave", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 14235, 13979),
    DUNGEON_FORTHOS("Forthos Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 7323),
    DUNGEON_FREMENNIK_SLAYER("Fremennik Slayer Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10907, 10908, 11164),
    DUNGEON_FREMENNIK_ISLES("Fremennik Isles", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9276, 9532),
    DUNGEON_GIANTS_DEN("Giant's Den", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 5785),
    DUNGEON_GLARIALS_TOMB("Glarial's Tomb", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10137),
    DUNGEON_GOD_WARS("God Wars Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11578),
    DUNGEON_HEROES_GUILD("Heroes' Guild Mine", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11674),
    DUNGEON_IORWERTH("Iorwerth Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 12737, 12738, 12993, 12994),
    DUNGEON_ISLE_OF_SOULS("Isle of Souls Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 8593),
    DUNGEON_JATIZSO_MINES("Jatizso Mines", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9631),
    DUNGEON_JIGGIG_BURIAL_TOMB("Jiggig Burial Tomb", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9875, 9874),
    DUNGEON_JOGRE("Jogre Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11412),
    DUNGEON_KARAMJA("Karamja Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11413),
    DUNGEON_KARUULM("Karuulm Slayer Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 5280, 5279, 5278, 5023, 5535, 5022, 4766, 4510, 4511, 4767, 4768, 4512),
    DUNGEON_KRUK("Kruk's Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9358, 9359, 9360, 9615, 9616, 9871, 10125, 10126, 10127, 10128, 10381, 10382, 10383, 10384, 10637, 10638, 10639, 10640),
    DUNGEON_LEGENDS_GUILD("Legends' Guild Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10904),
    DUNGEON_LIGHTHOUSE("Lighthouse", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10140),
    DUNGEON_LITHKREN("Lithkren", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 6223),
    DUNGEON_LIZARDMAN_CAVES("Lizardman Caves", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 5275),
    DUNGEON_LIZARDMAN_TEMPLE("Lizardman Temple", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 5277),
    DUNGEON_LUMBRIDGE_SWAMP_CAVES("Lumbridge Swamp Caves", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 12693, 12949),
    DUNGEON_LUNAR_ISLE_MINE("Lunar Isle Mine", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9377),
    DUNGEON_MOS_LE_HARMLESS_CAVES("Mos Le'Harmless Caves", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 14994, 14995, 15251),
    DUNGEON_MOURNER_TUNNELS("Mourner Tunnels", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 7752, 8008),
    DUNGEON_MYREDITCH_LABORATORIES("Myreditch Laboratories", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 14232, 14233, 14487, 14488),
    DUNGEON_MYTHS_GUILD("Myths' Guild Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 7564, 7820, 7821),
    DUNGEON_OBSERVATORY("Observatory Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9362),
    DUNGEON_OGRE_ENCLAVE("Ogre Enclave", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10387),
    DUNGEON_OURANIA("Ourania Cave", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 12119),
    DUNGEON_RASHILIYIAS_TOMB("Rashiliyta's Tomb", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11668),
    DUNGEON_SHADE_CATACOMBS("Shade Catacombs", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 13975),
    DUNGEON_SHADOW("Shadow Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10575, 10831),
    DUNGEON_SHAYZIEN_CRYPTS("Shayzien Crypts", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 6043),
    DUNGEON_SISTERHOOD_SANCTUARY("Sisterhood Sanctuary", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 14999, 15000, 15001, 15255, 15256, 15257, 15511, 15512, 15513),
    DUNGEON_SLAYER_TOWER("Slayer Tower", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 13623, 13723),
    DUNGEON_SMOKE("Smoke Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 12690, 12946, 13202),
    DUNGEON_SOPHANEM("Sophanem Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 13200),
    DUNGEON_SOURHOG_CAVE("Sourhog Cave", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 12695),
    DUNGEON_STRONGHOLD_SECURITY("Stronghold of Security", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 7505, 8017, 8530, 9297),
    DUNGEON_STRONGHOLD_SLAYER("Stronghold Slayer Cave", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9624, 9625, 9880, 9881),
    DUNGEON_TARNS_LAIR("Tarn's Lair", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 12616, 12615),
    DUNGEON_TAVERLEY("Taverley Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11416, 11417, 11671, 11672, 11673, 11928, 11929),
    DUNGEON_TEMPLE_OF_IKOV("Temple of Ikov", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10649, 10905, 10650),
    DUNGEON_TEMPLE_OF_LIGHT("Temple of Light", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 7496),
    DUNGEON_TEMPLE_OF_MARIMBO("Temple of Marimbo", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11151),
    DUNGEON_TOLNA("Dungeon of Tolna", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 13209),
    DUNGEON_UNDERGROUND_PASS("Underground Pass", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9369, 9370),
    DUNGEON_VIYELDI_CAVES("Viyeldi Caves", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9545, 11153),
    DUNGEON_WARRIORS_GUILD("Warriors' Guild Basement", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11675),
    DUNGEON_WATERBIRTH("Waterbirth Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 9886, 10142, 7492, 7748),
    DUNGEON_WATERFALL("Waterfall Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10394),
    DUNGEON_WHITE_WOLF_MOUNTAIN_CAVES("White Wolf Mountain Caves", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 11418, 11419),
    DUNGEON_WITCHAVEN_SHRINE("Witchhaven Shrine Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10903),
    DUNGEON_WOODCUTTING_GUILD("Woodcutting Guild Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 6298),
    DUNGEON_WYVERN_CAVE("Wyvern Cave", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 14495, 14496),
    DUNGEON_YANILLE_AGILITY("Yanille Agility Dungeon", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 10388),
    DUNGEON_ZEMOUREGALS_BASE("Zemouregal's Base", RegionType.DUNGEONS, RegionDeathType.UNSAFE, 14151, 14407),
    RAIDS_CHAMBERS_OF_XERIC("Chambers of Xeric", RegionType.RAIDS, RegionDeathType.UNSAFE_HCGIM, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, null, RegionEntranceObjectType.GAME_OBJECT, ObjectID.RAIDS_DOORWAY).withClosest().withVarbitConstraints(List.of(Map.of(VarbitID.RAIDS_CLIENT_PROGRESS, value -> value == 0), Map.of(VarbitID.RAIDS_TIMER, value -> value == 0))), 12889, 13136, 13137, 13138, 13139, 13140, 13141, 13145, 13393, 13394, 13395, 13396, 13397, 13401),
    RAIDS_THEATRE_OF_BLOOD("Theatre of Blood", RegionType.RAIDS, RegionDeathType.UNSAFE, 12611, 12612, 12613, 12867, 12869, 13122, 13123, 13125, 13379),
    RAIDS_THEATRE_OF_BLOOD_ENTRANCE("Theatre of Blood Entrance", RegionType.RAIDS, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(940434), RegionEntranceObjectType.GAME_OBJECT, ObjectID.TOB_SURFACE_RAID_ENTRANCE), List.of(938385, 938386, 938387, 940433, 940434, 940435), 14642),
    RAIDS_TOMBS_OF_AMASCUT("Tombs of Amascut", RegionType.RAIDS, RegionDeathType.UNSAFE, 14160, 14162, 14164, 14674, 14676, 15184, 15186, 15188, 15696, 15698, 15700),
    RAIDS_TOMBS_OF_AMASCUT_ENTRANCE("Tombs of Amascut Entrance", RegionType.RAIDS, RegionDeathType.UNSAFE, new RegionEntrance(RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, List.of(859251, 861299), RegionEntranceObjectType.GAME_OBJECT, ObjectID.TOA_LOBBY_RAID_ENTRY), 13454),
    RAIDS_OSMUMTENS_BURIAL_CHAMBER("Osmumten's Burial Chamber", RegionType.RAIDS, RegionDeathType.UNSAFE, 14672),
    MG_BARBARIAN_ASSAULT("Barbarian Assault", RegionType.MINIGAMES, RegionDeathType.UNSAFE_HCGIM, 7508, 7509, 10322),
    MG_NIGHTMARE_ZONE("Nightmare Zone", RegionType.MINIGAMES, RegionDeathType.UNSAFE_HCGIM, 9033),
    MG_PEST_CONTROL("Pest Control", RegionType.MINIGAMES, RegionDeathType.UNSAFE_HCGIM, 10536),
    MG_PYRAMID_PLUNDER("Pyramid Plunder", RegionType.MINIGAMES, RegionDeathType.UNSAFE, 7749),
    MG_TEMPLE_TREKKING("Temple Trekking", RegionType.MINIGAMES, RegionDeathType.UNSAFE, 8014, 8270, 8256, 8782, 9038, 9294, 9550, 9806),
    MG_VOLCANIC_MINE("Volcanic Mine", RegionType.MINIGAMES, RegionDeathType.UNSAFE, 15263, 15262),
    TD_DONTKNOWWHAT_FIGHT("Making Friends WIth My Arm Don't Know What Fight", RegionType.TELEPORT_DISABLED, RegionDeathType.UNSAFE, Quest.MAKING_FRIENDS_WITH_MY_ARM, 11425),
    TD_EMISSARY_ENFORCER("Emissary Enforcer", RegionType.TELEPORT_DISABLED, RegionDeathType.UNSAFE, Quest.THE_FINAL_DAWN, 6807),
    TD_LUNAR_DREAMS("Lunar Dreams", RegionType.TELEPORT_DISABLED, RegionDeathType.UNSAFE, 7247, 7248),
    TD_MOVARIOS_BASE("Movario's Base", RegionType.TELEPORT_DISABLED, RegionDeathType.UNSAFE, 16461, 16717);

    @Getter
    private final String regionName;
    @Getter
    private final RegionType regionType;
    @Getter
    private final int[] regionIds;
    @Getter
    private final List<Integer> chunkIds;
    @Getter
    private final RegionDeathType regionDeathType;
    @Getter
    private final RegionEntrance regionEntrance;
    @Getter
    private final Quest questNotCompleted;
    @Getter
    private final boolean notifyRegion;

    private static final Map<Integer, NotifyRegion[]> ENTRANCES_BY_ID = buildEntranceIndex();

    NotifyRegion(String regionName, RegionType regionType, RegionDeathType regionDeathType, int... regionIds) {
        this.regionName = regionName;
        this.regionType = regionType;
        this.regionDeathType = regionDeathType;
        this.regionEntrance = null;
        this.questNotCompleted = null;
        this.regionIds = regionIds;
        this.chunkIds = null;
        this.notifyRegion = true;
    }

    NotifyRegion(String regionName, RegionType regionType, RegionDeathType regionDeathType, List<Integer> chunkIds, int... regionIds) {
        this.regionName = regionName;
        this.regionType = regionType;
        this.regionDeathType = regionDeathType;
        this.regionEntrance = null;
        this.questNotCompleted = null;
        this.regionIds = regionIds;
        this.chunkIds = chunkIds;
        this.notifyRegion = true;
    }

    NotifyRegion(String regionName, RegionType regionType, RegionDeathType regionDeathType, RegionEntrance regionEntrance, int... regionIds) {
        this(regionName, regionType, regionDeathType, regionEntrance, true, regionIds);
    }

    NotifyRegion(String regionName, RegionType regionType, RegionDeathType regionDeathType, RegionEntrance regionEntrance, boolean notifyRegion, int... regionIds) {
        this(regionName, regionType, regionDeathType, regionEntrance, notifyRegion, null, regionIds);
    }

    NotifyRegion(String regionName, RegionType regionType, RegionDeathType regionDeathType, RegionEntrance regionEntrance, List<Integer> chunkIds, int... regionIds) {
        this(regionName, regionType, regionDeathType, regionEntrance, true, chunkIds, regionIds);
    }

    NotifyRegion(String regionName, RegionType regionType, RegionDeathType regionDeathType, RegionEntrance regionEntrance, boolean notifyRegion, List<Integer> chunkIds, int... regionIds) {
        this.regionName = regionName;
        this.regionType = regionType;
        this.regionDeathType = regionDeathType;
        this.regionEntrance = regionEntrance;
        this.questNotCompleted = null;
        this.regionIds = regionIds;
        this.chunkIds = chunkIds;
        this.notifyRegion = notifyRegion;
    }

    NotifyRegion(String regionName, RegionType regionType, RegionDeathType regionDeathType, Quest questNotCompleted, int... regionIds) {
        this.regionName = regionName;
        this.regionType = regionType;
        this.regionDeathType = regionDeathType;
        this.regionEntrance = null;
        this.questNotCompleted = questNotCompleted;
        this.regionIds = regionIds;
        this.chunkIds = null;
        this.notifyRegion = true;
    }

    public static List<Integer> getAllRegionIds() {
        return Arrays.stream(NotifyRegion.values())
                .flatMap(regionType -> Arrays.stream(regionType.getRegionIds()).boxed())
                .collect(Collectors.toList());
    }

    public static List<Integer> getAllEntranceIds() {
        return Arrays.stream(NotifyRegion.values())
                .map(NotifyRegion::getRegionEntrance)
                .filter(Objects::nonNull)
                .flatMap(entrance -> Arrays.stream(entrance.getEntranceIds()).boxed())
                .collect(Collectors.toList());
    }

    public static List<Integer> getEntranceIdsFromTypes(List<RegionEntranceObjectType> selectedEntranceTypes, List<RegionDeathType> selectedRegionDeathTypes) {
        return Arrays.stream(NotifyRegion.values())
                .filter(region -> selectedRegionDeathTypes.contains(region.getRegionDeathType()))
                .map(NotifyRegion::getRegionEntrance)
                .filter(Objects::nonNull)
                .filter(entrance -> selectedEntranceTypes.contains(entrance.getObjectType()))
                .flatMap(entrance -> Arrays.stream(entrance.getEntranceIds()).boxed())
                .collect(Collectors.toList());
    }

    public static List<Integer> getRegionIdsFromTypes(List<RegionType> selectedRegionTypes, List<RegionDeathType> selectedRegionDeathTypes) {
        return Arrays.stream(NotifyRegion.values())
                .filter(NotifyRegion::isNotifyRegion)
                .filter(region -> selectedRegionTypes.contains(region.getRegionType()))
                .filter(region -> selectedRegionDeathTypes.contains(region.getRegionDeathType()))
                .flatMap(region -> Arrays.stream(region.getRegionIds()).boxed())
                .collect(Collectors.toList());
    }

    public static Set<Integer> getEntranceOnlyRegionIdsFromTypes(List<RegionType> selectedRegionTypes, List<RegionDeathType> selectedRegionDeathTypes) {
        return Arrays.stream(values())
                .filter(region -> region.regionEntrance != null
                    && (!region.notifyRegion || region.regionEntrance.isBossInstanced()))
                .filter(region -> selectedRegionTypes.contains(region.regionType))
                .filter(region -> selectedRegionDeathTypes.contains(region.regionDeathType))
                .flatMap(region -> Arrays.stream(region.regionIds).boxed())
                .collect(Collectors.toSet());
    }

    public static List<Integer> getRegionIdsFromRegions(List<NotifyRegion> selectedRegions) {
        return selectedRegions.stream()
                .flatMap(subRegionType -> Arrays.stream(subRegionType.getRegionIds()).boxed())
                .collect(Collectors.toList());
    }

    public static Set<Integer> getInstancedOnlyRegionIdsFromTypes(List<RegionType> types, List<RegionDeathType> deaths) {
        Set<Integer> instanced = new HashSet<>();
        Set<Integer> unrestricted = new HashSet<>();
        for (NotifyRegion region : values()) {
            if (!region.notifyRegion || !types.contains(region.regionType) || !deaths.contains(region.regionDeathType)) continue;
            Set<Integer> destination = region.regionEntrance != null && region.regionEntrance.isBossInstanced()
                ? instanced : unrestricted;
            Arrays.stream(region.regionIds).forEach(destination::add);
        }
        // Another enabled encounter may still make the ordinary region dangerous.
        instanced.removeAll(unrestricted);
        return instanced;
    }

    public static Map<Integer, RegionEntrance> getRegionEntranceMap() {
        Map<Integer, RegionEntrance> regionEntranceMap = new HashMap<>();
        for (NotifyRegion e : values()) {
            for (int regionId : e.regionIds) {
                if (e.regionEntrance != null) {
                    regionEntranceMap.put(regionId, e.regionEntrance);
                }
            }
        }
        return regionEntranceMap;
    }

    public static Map<Integer, List<Integer>> getRegionChunkRequirementsMap() {
        Map<Integer, List<Integer>> regionChunkRequirementsMap = new HashMap<>();
        for (NotifyRegion e : values()) {
            for (int regionId : e.regionIds) {
                if (e.chunkIds != null) {
                    regionChunkRequirementsMap.put(regionId, e.chunkIds);
                }
            }
        }
        return regionChunkRequirementsMap;
    }

    public Set<Integer> getRegionIdSet() {
        Set<Integer> ids = new HashSet<>();
        for (int id : regionIds) ids.add(id);
        return ids;
    }

    public static RegionEntrance findEntrance(int id, WorldPoint location, RegionEntranceObjectType type) {
        NotifyRegion[] candidates = ENTRANCES_BY_ID.get(id);
        if (candidates == null) return null;
        int chunkId = LocatedEntrance.computeChunkIdFromWorldPoint(location);
        int regionId = location.getRegionID();
        for (NotifyRegion region : candidates) {
            RegionEntrance entrance = region.regionEntrance;
            if (entrance.getObjectType() != type
                && entrance.getObjectType() != RegionEntranceObjectType.ANY) continue;

            if (entrance.getChunkIds() != null) {
                if (entrance.getChunkIds().contains(chunkId)) return entrance;
            } else {
                for (int allowedRegionId : region.regionIds) {
                    if (allowedRegionId == regionId) return entrance;
                }
            }
        }
        return null;
    }

    private static Map<Integer, NotifyRegion[]> buildEntranceIndex() {
        Map<Integer, List<NotifyRegion>> candidates = new HashMap<>();
        for (NotifyRegion region : values()) {
            if (region.regionEntrance == null) continue;
            for (int id : region.regionEntrance.getEntranceIds()) {
                candidates.computeIfAbsent(id, key -> new ArrayList<>()).add(region);
            }
        }
        // Keep every candidate in declaration order, including entrances which share an ID.
        Map<Integer, NotifyRegion[]> index = new HashMap<>();
        candidates.forEach((id, regions) -> index.put(id, regions.toArray(new NotifyRegion[0])));
        return Collections.unmodifiableMap(index);
    }

    public static Set<Integer> getTeleportDisabledRegionIds() {
        return Arrays.stream(NotifyRegion.values())
                .filter(region -> region.getRegionType() == RegionType.TELEPORT_DISABLED)
                .flatMap(region -> Arrays.stream(region.getRegionIds()).boxed())
                .collect(Collectors.toSet());
    }

    public static Set<Integer> getSafeForRegularHardcoreRegionIds() {
        return Arrays.stream(NotifyRegion.values())
                .filter(region -> region.getRegionDeathType() == RegionDeathType.UNSAFE_HCGIM)
                .flatMap(region -> Arrays.stream(region.getRegionIds()).boxed())
                .collect(Collectors.toSet());
    }
}
