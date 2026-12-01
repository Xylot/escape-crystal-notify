package com.escapecrystalnotify.location.regions;

import com.escapecrystalnotify.entrance.LocatedEntrance;
import com.escapecrystalnotify.entrance.EntranceDefinition;
import com.escapecrystalnotify.entrance.EntranceDirection;
import com.escapecrystalnotify.entrance.EntranceTargetType;
import com.escapecrystalnotify.entrance.EntrancePlane;
import lombok.Getter;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarbitID;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.escapecrystalnotify.entrance.EntranceDefinition.npc;
import static com.escapecrystalnotify.entrance.EntranceDefinition.object;
import static com.escapecrystalnotify.entrance.EntranceDefinition.objectOrNpc;
import static com.escapecrystalnotify.location.regions.RegionBuilder.*;

public enum RegionDefinition {

    /*
    Credit to the 'discord' Runelite plugin for many of the region IDs:

    https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/discord/DiscordGameEventType.java
     */

    BOSS_BRUTUS(boss("Brutus").icon(ItemID.COWBOSSPET).regions(12850, 12851, 13106, 13107).chunks(829849, 829850, 829851, 829852, 831894, 831895, 831896, 831897, 831898, 831899, 831900, 833942, 833943, 833944, 833945, 833946, 833947, 833948, 835990, 835991, 835992, 835993, 835994, 835995, 835996)

        .entrance(object(ObjectID.FENCEGATE_R_COWBOSS_START, ObjectID.FENCEGATE_L_COWBOSS_START).defaultWarnThreshold(5).chunks(833947).instancedBoss().sharedText())),
    BOSS_SHELLBANE_GRYPHON(boss("Shellbane Gryphon").icon(ItemID.GRYPHONBOSSPET).regions(12682)
        .entrance(object(58439).defaultWarnThreshold(3).regions(12582).safe())),
    BOSS_MAGGOT_KING(boss("Maggot King").icon(ItemID.MAGGOTKINGPET).regions(11645)
        .entrance(object(ObjectID.DARKWOOD_TREE_DOORWAY01_4X3).defaultWarnThreshold(2).regions(10618).chunks(685013))),
    BOSS_MAD_ANGEL(boss("Mad Angel").icon(ItemID.MADANGELPET).regions(10018)
        .entrance(object(62250).defaultWarnThreshold(2).chunks(649492, 649493).insideWhen(EntranceDirection.WESTWARD))),
    BOSS_ABYSSAL_SIRE(boss("Abyssal Sire").icon(ItemID.ABYSSALSIRE_PET).regions(11851, 11850, 12106, 12363, 12362)
        .entrance(object(ObjectID.NEXUS_EYE_YELLOW_MIDDLE, ObjectID.NEXUS_EYE_YELLOW_LEFT, ObjectID.NEXUS_EYE_YELLOW_RIGHT, ObjectID.NEXUS_EYE_GREEN_MIDDLE, ObjectID.NEXUS_EYE_GREEN_LEFT, ObjectID.NEXUS_EYE_GREEN_RIGHT).defaultWarnThreshold(2).prioritized().chunks(774740, 774742, 780884, 780886))),
    BOSS_AMOXLIATL(boss("Amoxliatl").icon(ItemID.AMOXLIATLPET).regions(5446, 6294, 6550)
        .entrance(object(ObjectID.VMQ3_RUINS_DOOR_MULTI).defaultWarnThreshold(Encounters.DEFAULT_SECONDS).chunks(410803, 410804))),
    BOSS_ARAXXOR(boss("Araxxor").icon(ItemID.ARAXXORPET).regions(14489, 14745)
        .entrance(object(ObjectID.ARAXXOR_BOSS_TUNNEL_MULTI).defaultWarnThreshold(2).chunks(935114, 935115, 937162, 937163))),
    BOSS_ARTIO(boss("Artio").icon(ItemID.CALLISTO_PET).regions(7092, 12345)
        .entrance(object(ObjectID.WILD_CALLISTO_SINGLES_ENTRANCE01).defaultWarnThreshold(2).prioritized().chunks(797131))),
    BOSS_BARROWS(boss("Barrows").icon(ItemID.BARROWS_DHAROK_HEAD).warnThreshold(5).regions(14131, 14231)),
    BOSS_BRYOPHYTA(boss("Bryophyta").icon(ItemID.GB_MOSS_ESSENCE).regions(12955)
        .entrance(object(ObjectID.GB_MOSS_DOOR_IN).defaultWarnThreshold(Encounters.DEFAULT_SECONDS).regions(12698).warnChunks(812245).chunks(812245))),
    BOSS_CALVARION(boss("Calvar'ion").icon(ItemID.VETION_PET).regions(7604, 12601)
        .entrance(object(ObjectID.WILD_VETION_SINGLES_ENTRANCE01).defaultWarnThreshold(2).prioritized().chunks(813516))),
    BOSS_CERBERUS(boss("Cerberus").icon(ItemID.HELL_PET).regions(4883, 5139, 5140, 5395)
        .entrance(object(ObjectID.HELLHOUND_WINCH).defaultWarnThreshold(2).chunks(329884, 333982, 340124))),
    BOSS_COMMANDER_ZILYANA(boss("Commander Zilyana").icon(ItemID.SARADOMINPET).regions(11601, 11602, 11858)
        .entrance(object(ObjectID.GODWARS_DUNGEON_DOOR_SARADOMIN).defaultWarnThreshold(2).chunks(744082).insideWhen(EntranceDirection.WESTWARD_INCLUSIVE).onPlane(EntrancePlane.GROUND))),
    BOSS_CORP(boss("Corporeal Beast").icon(ItemID.COREPET).regions(11842, 11844)
        .entrance(object(ObjectID.CORP_BEAST_ENTRANCE).defaultWarnThreshold(2).chunks(760339, 760340).insideWhen(EntranceDirection.EASTWARD))),
    BOSS_CRAZY_ARCHAEOLOGIST(boss("Crazy Archaeologist").icon(ItemID.FEDORA).warnThreshold(2).regions(11833)),
    BOSS_DERANGED_ARCHAEOLOGIST(boss("Deranged Archaeologist").icon(ItemID.FEDORA).regions(14650, 14649)
        .entrance(object(ObjectID.FOSSIL_FLORA_SWAMP_FALLEN_TRUNK).defaultWarnThreshold(2).chunks(942544).insideWhen(EntranceDirection.SOUTHWARD))),
    BOSS_DKS(boss("Dagannoth Kings").icon(ItemID.REXPET).regions(7492, 11588, 11589)
        .entrance(object(ObjectID.DAGEXP_BOSSROOMLADDER_DOWN).defaultWarnThreshold(2).chunks(487969))),
    BOSS_DOOM_OF_MOKHAIOTL(boss("Doom of Mokhaiotl").icon(ItemID.DOMPET).regions(5268, 5269, 13668, 14180)
        .entrance(object(ObjectID.DOM_ENTRANCE).defaultWarnThreshold(2).chunks(335018, 337066).logoutBug())),
    BOSS_DUKE_SUCELLUS(boss("Duke Sucellus").icon(ItemID.DUKESUCELLUSPET).regions(12132)
        .entrance(object(ObjectID.DT2_GHORROCK_GATE_BOSS).defaultWarnThreshold(2).chunks(776996).insideWhen(EntranceDirection.NORTHWARD))),
    BOSS_GAUNTLET(boss("The Gauntlet").icon(ItemID.GAUNTLETPET).regions(7512, 7768)
        .entrance(object(ObjectID.GAUNTLET_ENTRANCE_HM_ENABLED, ObjectID.GAUNTLET_ENTRANCE).defaultWarnThreshold(2).regions(12127).chunks(776958))),
    BOSS_FORTIS_COLOSSEUM(boss("Fortis Colosseum").icon(ItemID.SOLHEREDITPET).regions(7216, 7316)
        .entrance(object(ObjectID.COLOSSEUM_ENTRANCE).defaultWarnThreshold(2).chunks(464036))),
    BOSS_GENERAL_GRAARDOR(boss("General Graardor").icon(ItemID.BANDOSPET).regions(11347)
        .entrance(object(ObjectID.GODWARS_DUNGEON_DOOR_BANDOS).defaultWarnThreshold(2).chunks(731805).insideWhen(EntranceDirection.EASTWARD_INCLUSIVE))),
    BOSS_GIANT_MOLE(boss("Giant Mole").icon(ItemID.MOLEPET).regions(6993, 6992)),
    BOSS_GROTESQUE_GUARDIANS(boss("Grotesque Guardians").icon(ItemID.DAWNPET).regions(6727, 13623)
        .entrance(object(ObjectID.SLAYER_ROOF_ENTRANCE_UNLOCKED, ObjectID.SLAYER_ROOF_ENTRANCE).defaultWarnThreshold(2).chunks(876986, 876987).onPlane(EntrancePlane.SECOND_FLOOR))),
    BOSS_HESPORI(boss("Hespori").icon(ItemID.HESPORI_SEED).regions(5021)
        .entrance(object(ObjectID.HESPORI_PLANT_FULLYGROWN, ObjectID.HESPORI_PATCH).defaultWarnThreshold(Encounters.DEFAULT_SECONDS).chunks(318700, 318701, 320748, 320749))),
    BOSS_HUEYCOATL(boss("The Hueycoatl").icon(ItemID.HUEYPET).regions(5939).chunks(383384, 383385, 383386, 383387, 383388, 385432, 385433, 385434, 385435, 385436, 387480, 387481, 387482, 387483, 387484, 389528, 389529, 389530, 389531, 389532, 391576, 391577, 391578, 391579, 391580)
        .entrance(object(ObjectID.HUEY_FIGHT_ENTRANCE_OUTAREA, ObjectID.HUEY_FIGHT_ENTRANCE).defaultWarnThreshold(Encounters.DEFAULT_SECONDS).chunks(389530, 391578).insideWhen(EntranceDirection.SOUTHWARD))),
    BOSS_HYDRA(boss("Alchemical Hydra").icon(ItemID.HYDRAPET).regions(5536)
        .entrance(object(ObjectID.KARUULM_HYDRA_ROOM_DOOR, ObjectID.KARUULM_HYDRA_ROOM_DOOR_M).defaultWarnThreshold(2).insideWhen(EntranceDirection.EASTWARD).fromAnyRegion().sharedText())),
    BOSS_INFERNO(boss("The Inferno").icon(ItemID.INFERNOPET).groupHardcoreOnly().regions(9043)
        .entrance(object(ObjectID.INFERNO_ENTRANCE_OP, ObjectID.INFERNO_ENTRANCE).defaultWarnThreshold(2).regions(9807, 9808, 10063, 10064).chunks(637567, 637568, 637569, 639615, 639616, 639617)
            .respawnsInPlace(ObjectID.INFERNO_ENTRANCE))),
    BOSS_KING_BLACK_DRAGON(boss("King Black Dragon").icon(ItemID.KBDPET).regions(9033, 12448)
        .entrance(object(ObjectID.DRAGONKINGINLEVER).defaultWarnThreshold(2).regions(12192).warnChunks(785665, 785666).prioritized().chunks(785665))),
    BOSS_KQ(boss("Kalphite Queen").icon(ItemID.KQPET_WALKING).regions(13972)
        .entrance(object(ObjectID.KALPHITE_CHAMBER_ENTRANCE_UPDATE, ObjectID.KALPHITE_CHAMBER_ENTRANCE_WITHROPE_NORMAL).defaultWarnThreshold(2).chunks(898211))),
    BOSS_KRAKEN(boss("Kraken").icon(ItemID.KRAKENPET).regions(9116)
        .entrance(object(ObjectID.SLAYER_CAVE_KRAKEN_BOSS_ENTRANCE).defaultWarnThreshold(Encounters.DEFAULT_SECONDS).chunks(584932).insideWhen(EntranceDirection.NORTHWARD))),
    BOSS_KREEARRA(boss("Kree'arra").icon(ItemID.ARMADYLPET).regions(11346)
        .entrance(object(ObjectID.GODWARS_DUNGEON_DOOR_ARMADYL).defaultWarnThreshold(2).chunks(725653).insideWhen(EntranceDirection.NORTHWARD_INCLUSIVE))),
    BOSS_KRIL_TSUTSAROTH(boss("K'ril Tsutsaroth").icon(ItemID.ZAMORAKPET).regions(11603)
        .entrance(object(ObjectID.GODWARS_DUNGEON_DOOR_ZAMORAK).defaultWarnThreshold(2).chunks(748186).insideWhen(EntranceDirection.SOUTHWARD_INCLUSIVE))),
    BOSS_MIMIC(boss("The Mimic").icon(ItemID.TRAIL_MIMIC_CASKET).regions(10819)
        .entrance(object(ObjectID.TRAIL_MIMIC_ENABLER).defaultWarnThreshold(2).regions(6455).warnChunks(420286).safe().chunks(420286).onPlane(EntrancePlane.FIRST_FLOOR))),
    BOSS_MYSTERIOUS_FIGURE(boss("Mysterious Figure").icon(ItemID.ANCIENT_ICON).regions(12432)
        .entrance(object(ObjectID.DT2_HIDEOUT_ALTAR_OP).defaultWarnThreshold(2).crystalDisabled().goneWhenNpcSpawns(NpcID.DT2_PURSUER_HIDEOUT_COMBAT))),
    BOSS_NEX(boss("Nex").icon(ItemID.NEXPET).regions(11344, 11345, 11600, 11601)
        .entrance(object(ObjectID.NEX_FIGHT_BARRIER, ObjectID.NEX_FIGHT_BARRIER_BUSY).defaultWarnThreshold(2).chunks(744074).insideWhen(EntranceDirection.EASTWARD))),
    BOSS_NIGHTMARE(boss("Nightmare of Ashihama").icon(ItemID.NIGHTMAREPET).regions(15515)
        .entrance(objectOrNpc(Ids.NIGHTMARE_ENTRY_PORTAL_AND_NPCS).defaultWarnThreshold(2).regions(15256).chunks(974019, 974020, 974022, 976067, 976068, 976070)
            .clearedOnDespawn(Ids.NIGHTMARE_ENTRY_NPCS).recheckAfterLoad(Ids.NIGHTMARE_ENTRY_NPCS))),
    BOSS_OBOR(boss("Obor").icon(ItemID.HILLGIANT_BOSS_CLUB).regions(12441)
        .entrance(object(ObjectID.HILLGIANT_BOSS_ENTRANCE_R, ObjectID.HILLGIANT_BOSS_ENTRANCE_L).defaultWarnThreshold(Encounters.DEFAULT_SECONDS).chunks(791757))),
    BOSS_PERILOUS_MOONS(boss("Perilous Moons").icon(ItemID.DUAL_MACUAHUITL).regions(5525, 5526, 5527, 5528, 5782, 5783, 6037, 6038, 6039)
        .onPlane(0, 5525, 5526, 5527, 5528, 5783, 6037, 6038, 6039)
        .entrance(object(ObjectID.PMOON_ENTRY_STATUE_BLOOD, ObjectID.PMOON_ENTRY_STATUE_BLUE, ObjectID.PMOON_ENTRY_STATUE_ECLIPSE).defaultWarnThreshold(3).chunks(361652, 369847, 375988).onPlane(EntrancePlane.GROUND))),
    BOSS_PHANTOM_MUSPAH(boss("Phantom Muspah").icon(ItemID.MUSPAHPET).regions(11330, 11681)
        .entrance(object(ObjectID.GHORROCK_DUNGEON_CAVE_ENTRY).defaultWarnThreshold(2).chunks(744713))),
    BOSS_PRIFDDINAS_RABBIT(boss("Prifddinas Rabbit").icon(ItemID.HUNTING_RABBIT_FOOT).regions(13252)
        .entrance(object(ObjectID.PRIF_RABBIT_CAVE_ENTRANCE).defaultWarnThreshold(2).regions(9013).warnChunks(577962, 577963, 580011).safe()
            .chunks(580011))),
    BOSS_ROYAL_TITANS(boss("Royal Titans").icon(ItemID.RTBRANDAPET).regions(11669, 11925)
        .entrance(object(ObjectID.ROYAL_TITANS_ENTRANCE).defaultWarnThreshold(3).chunks(754860))),
    BOSS_SARACHNIS(boss("Sarachnis").icon(ItemID.SARACHNISPET).regions(7322)
        .entrance(object(ObjectID.HOSDUN_SARACHNIS_ENTRANCE, ObjectID.HOSDUN_SARACHNIS_ENTRANCE_INSTANCE).defaultWarnThreshold(3).chunks(472279).insideWhen(EntranceDirection.SOUTHWARD).sharedText())),
    BOSS_SCURRIUS(boss("Scurrius").icon(ItemID.SCURRIUSPET).regions(13210)
        .entrance(object(ObjectID.RAT_BOSS_ENTRANCE).defaultWarnThreshold(Encounters.DEFAULT_SECONDS).chunks(840913).insideWhen(EntranceDirection.EASTWARD))),
    BOSS_SKOTIZO(boss("Skotizo").icon(ItemID.SKOTIZOPET).warnThreshold(2).regions(9048)),
    BOSS_SPINDEL(boss("Spindel").icon(ItemID.VENENATIS_PET).regions(6580, 12602)
        .entrance(object(ObjectID.WILD_VENENATIS_SINGLES_ENTRANCE01).defaultWarnThreshold(2).prioritized().chunks(815572))),
    BOSS_SMOKE_DEVIL(boss("Thermonuclear smoke devil").icon(ItemID.SMOKEPET).regions(9363, 9619)
        .entrance(object(ObjectID.SLAYER_CAVE_SMOKEDEVIL_BOSS_ENTRANCE).defaultWarnThreshold(Encounters.DEFAULT_SECONDS).prioritized().chunks(609437).insideWhen(EntranceDirection.WESTWARD))),
    BOSS_THE_LEVIATHAN(boss("The Leviathan").icon(ItemID.LEVIATHANPET).regions(8291)
        .entrance(object(ObjectID.DT2_SCAR_BOAT_CAMP).defaultWarnThreshold(2).regions(8292).chunks(529188).logoutBug().despawnsAs(ObjectID.DT2_SCAR_BOAT_ISLAND))),
    BOSS_THE_WHISPERER(boss("The Whisperer").icon(ItemID.WHISPERERPET).regions(10595)
        .entrance(npc(NpcID.WHISPERER_SPAWN).defaultWarnThreshold(2).fromAnyRegion().goneWhenChanged())),
    BOSS_TZHAAR_FIGHT_CAVES(boss("Tzhaar Fight Caves").icon(ItemID.JAD_PET).groupHardcoreOnly().regions(9551)
        .entrance(object(ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE).defaultWarnThreshold(2).regions(9808).chunks(623237).crystalDisabled().respawnsInPlace())),
    BOSS_VARDORVIS(boss("Vardorvis").icon(ItemID.VARDORVISPET).regions(4405, 4661)
        .entrance(object(ObjectID.DT2_STRANGLEWOOD_BOSS_ENTRY_OP, ObjectID.DT2_STRANGLEWOOD_BOSS_ENTRY).defaultWarnThreshold(2).chunks(285100))),
    BOSS_VORKATH(boss("Vorkath").icon(ItemID.VORKATHPET).regions(9023)
        .entrance(object(ObjectID.UNGAEL_CRATER_ENTRANCE).defaultWarnThreshold(2).chunks(582138).insideWhen(EntranceDirection.NORTHWARD))),
    BOSS_WINTERTODT(boss("Wintertodt").icon(ItemID.PHOENIXPET).regions(6462)
        .entrance(object(ObjectID.WINT_DOOR).defaultWarnThreshold(8).regions(6461).warnChunks(416238, 416239, 418287, 418287).prioritized()
            .chunks(416239, 418287))),
    BOSS_YAMA(boss("Yama").icon(ItemID.YAMAPET).regions(5789, 6045)
        .entrance(npc(NpcID.YAMA_THRONE_OCCUPIED, NpcID.VOICE_OF_YAMA_3OP).defaultWarnThreshold(2).chunks(367851, 367852, 369899, 369900, 384237)
            .clearedOnDespawn(NpcID.VOICE_OF_YAMA_3OP).recheckAfterLoad(NpcID.YAMA_THRONE_OCCUPIED)
            .goneWhenChanged(NpcID.YAMA_THRONE_OCCUPIED))),
    BOSS_ZALCANO(boss("Zalcano").icon(ItemID.ZALCANOPET).regions(12126)
        .entrance(object(ObjectID.ZALCANO_BARRIER).defaultWarnThreshold(2).chunks(776949).insideWhen(EntranceDirection.SOUTHWARD))),
    BOSS_ZULRAH(boss("Zulrah").icon(ItemID.SNAKEPET).regions(9007, 9008)
        .entrance(object(ObjectID.SNAKEBOSS_BOAT, ObjectID.SNAKEBOSS_BOAT_2OPS).defaultWarnThreshold(2)
            .regions(8751).warnChunks(561533, 561534, 563581, 563582, 565630, 567678).chunks(565630, 567678))),
    DUNGEON_ANCIENT_CAVERN(dungeon("Ancient Cavern").regions(6483, 6995)),
    DUNGEON_ANCIENT_GUTHIXIAN_TEMPLE(dungeon("Ancient Guthixian Temple").regions(15943, 16199, 16455, 16196, 16197, 16452, 16453)),
    DUNGEON_APE_ATOLL(dungeon("Ape Atoll Dungeon").regions(11150, 10894)),
    DUNGEON_ASGARNIAN_ICE_CAVES(dungeon("Asgarnian Ice Caves").regions(11925, 12181)),
    DUNGEON_BRIMHAVEN(dungeon("Brimhaven Dungeon").regions(10901, 10900, 10899, 10645, 10644, 10643)),
    DUNGEON_BRINE_RAT_CAVERN(dungeon("Brine Rat Cavern").regions(10910)),
    DUNGEON_CATACOMBS_OF_KOUREND(dungeon("Catacombs of Kourend").regions(6557, 6556, 6813, 6812)),
    DUNGEON_CHAMPIONS_CHALLENGE(dungeon("Champions' Challenge").regions(12696)),
    DUNGEON_CHASM_OF_FIRE(dungeon("Chasm of Fire").regions(5789)),
    DUNGEON_CORSAIR_COVE(dungeon("Corsair Cove Dungeon").regions(8076, 8332)),
    DUNGEON_CRANDOR(dungeon("Crandor Dungeon").regions(11414)),
    DUNGEON_CRASH_SITE_CAVERN(dungeon("Crash Site Cavern").regions(8280, 8536)),
    DUNGEON_DARKMEYER(dungeon("Darkmeyer").regions(14388)),
    DUNGEON_DORGESHKAAN(dungeon("Dorgesh-Kaan South Dungeon").regions(10833)),
    DUNGEON_DORGESHUUN_MINES(dungeon("Dorgeshuun Mines").regions(12950, 13206)),
    DUNGEON_EDGEVILLE(dungeon("Edgeville Dungeon").regions(12441, 12442, 12443, 12698)),
    DUNGEON_ELEMENTAL_WORKSHOP(dungeon("Elemental Workshop").regions(10906, 7760)),
    DUNGEON_ELVEN_RABBIT_CAVE(dungeon("Elven rabbit cave").regions(13252)),
    DUNGEON_EVIL_CHICKENS_LAIR(dungeon("Evil Chicken's Lair").regions(9796)),
    DUNGEON_EXPERIMENT_CAVE(dungeon("Experiment Cave").regions(14235, 13979)),
    DUNGEON_FORTHOS(dungeon("Forthos Dungeon").regions(7323)),
    DUNGEON_FREMENNIK_SLAYER(dungeon("Fremennik Slayer Dungeon").regions(10907, 10908, 11164)),
    DUNGEON_FREMENNIK_ISLES(dungeon("Fremennik Isles").regions(9276, 9532)),
    DUNGEON_GIANTS_DEN(dungeon("Giant's Den").regions(5785)),
    DUNGEON_GLARIALS_TOMB(dungeon("Glarial's Tomb").regions(10137)),
    DUNGEON_GOD_WARS(dungeon("God Wars Dungeon").regions(11578)),
    DUNGEON_HEROES_GUILD(dungeon("Heroes' Guild Mine").regions(11674)),
    DUNGEON_IORWERTH(dungeon("Iorwerth Dungeon").regions(12737, 12738, 12993, 12994)),
    DUNGEON_ISLE_OF_SOULS(dungeon("Isle of Souls Dungeon").regions(8593)),
    DUNGEON_JATIZSO_MINES(dungeon("Jatizso Mines").regions(9631)),
    DUNGEON_JIGGIG_BURIAL_TOMB(dungeon("Jiggig Burial Tomb").regions(9875, 9874)),
    DUNGEON_JOGRE(dungeon("Jogre Dungeon").regions(11412)),
    DUNGEON_KARAMJA(dungeon("Karamja Dungeon").regions(11413)),
    DUNGEON_KARUULM(dungeon("Karuulm Slayer Dungeon").regions(5280, 5279, 5278, 5023, 5535, 5022, 4766, 4510, 4511, 4767, 4768, 4512)),
    DUNGEON_KRUK(dungeon("Kruk's Dungeon").regions(9358, 9359, 9360, 9615, 9616, 9871, 10125, 10126, 10127, 10128, 10381, 10382, 10383, 10384, 10637, 10638, 10639, 10640)),
    DUNGEON_LEGENDS_GUILD(dungeon("Legends' Guild Dungeon").regions(10904)),
    DUNGEON_LIGHTHOUSE(dungeon("Lighthouse").regions(10140)),
    DUNGEON_LITHKREN(dungeon("Lithkren").regions(6223)),
    DUNGEON_LIZARDMAN_CAVES(dungeon("Lizardman Caves").regions(5275)),
    DUNGEON_LIZARDMAN_TEMPLE(dungeon("Lizardman Temple").regions(5277)),
    DUNGEON_LUMBRIDGE_SWAMP_CAVES(dungeon("Lumbridge Swamp Caves").regions(12693, 12949)),
    DUNGEON_LUNAR_ISLE_MINE(dungeon("Lunar Isle Mine").regions(9377)),
    DUNGEON_MOS_LE_HARMLESS_CAVES(dungeon("Mos Le'Harmless Caves").regions(14994, 14995, 15251)),
    DUNGEON_MOURNER_TUNNELS(dungeon("Mourner Tunnels").regions(7752, 8008)),
    DUNGEON_MYREDITCH_LABORATORIES(dungeon("Myreditch Laboratories").regions(14232, 14233, 14487, 14488)),
    DUNGEON_MYTHS_GUILD(dungeon("Myths' Guild Dungeon").regions(7564, 7820, 7821)),
    DUNGEON_OBSERVATORY(dungeon("Observatory Dungeon").regions(9362)),
    DUNGEON_OGRE_ENCLAVE(dungeon("Ogre Enclave").regions(10387)),
    DUNGEON_OURANIA(dungeon("Ourania Cave").regions(12119)),
    DUNGEON_RASHILIYIAS_TOMB(dungeon("Rashiliyta's Tomb").regions(11668)),
    DUNGEON_SHADE_CATACOMBS(dungeon("Shade Catacombs").regions(13975)),
    DUNGEON_SHADOW(dungeon("Shadow Dungeon").regions(10575, 10831)),
    DUNGEON_SHAYZIEN_CRYPTS(dungeon("Shayzien Crypts").regions(6043)),
    DUNGEON_SISTERHOOD_SANCTUARY(dungeon("Sisterhood Sanctuary").regions(14999, 15000, 15001, 15255, 15256, 15257, 15511, 15512, 15513)),
    DUNGEON_SLAYER_TOWER(dungeon("Slayer Tower").regions(13623, 13723)),
    DUNGEON_SMOKE(dungeon("Smoke Dungeon").regions(12690, 12946, 13202)),
    DUNGEON_SOPHANEM(dungeon("Sophanem Dungeon").regions(13200)),
    DUNGEON_SOURHOG_CAVE(dungeon("Sourhog Cave").regions(12695)),
    DUNGEON_STRONGHOLD_SECURITY(dungeon("Stronghold of Security").regions(7505, 8017, 8530, 9297)),
    DUNGEON_STRONGHOLD_SLAYER(dungeon("Stronghold Slayer Cave").regions(9624, 9625, 9880, 9881)),
    DUNGEON_TARNS_LAIR(dungeon("Tarn's Lair").regions(12616, 12615)),
    DUNGEON_TAVERLEY(dungeon("Taverley Dungeon").regions(11416, 11417, 11671, 11672, 11673, 11928, 11929)),
    DUNGEON_TEMPLE_OF_IKOV(dungeon("Temple of Ikov").regions(10649, 10905, 10650)),
    DUNGEON_TEMPLE_OF_LIGHT(dungeon("Temple of Light").regions(7496)),
    DUNGEON_TEMPLE_OF_MARIMBO(dungeon("Temple of Marimbo").regions(11151)),
    DUNGEON_TOLNA(dungeon("Dungeon of Tolna").regions(13209)),
    DUNGEON_UNDERGROUND_PASS(dungeon("Underground Pass").regions(9369, 9370)),
    DUNGEON_VIYELDI_CAVES(dungeon("Viyeldi Caves").regions(9545, 11153)),
    DUNGEON_WARRIORS_GUILD(dungeon("Warriors' Guild Basement").regions(11675)),
    DUNGEON_WATERBIRTH(dungeon("Waterbirth Dungeon").regions(9886, 10142, 7492, 7748)),
    DUNGEON_WATERFALL(dungeon("Waterfall Dungeon").regions(10394)),
    DUNGEON_WHITE_WOLF_MOUNTAIN_CAVES(dungeon("White Wolf Mountain Caves").regions(11418, 11419)),
    DUNGEON_WITCHAVEN_SHRINE(dungeon("Witchhaven Shrine Dungeon").regions(10903)),
    DUNGEON_WOODCUTTING_GUILD(dungeon("Woodcutting Guild Dungeon").regions(6298)),
    DUNGEON_WYVERN_CAVE(dungeon("Wyvern Cave").regions(14495, 14496)),
    DUNGEON_YANILLE_AGILITY(dungeon("Yanille Agility Dungeon").regions(10388)),
    DUNGEON_ZEMOUREGALS_BASE(dungeon("Zemouregal's Base").regions(14151, 14407)),
    RAIDS_CHAMBERS_OF_XERIC(raid("Chambers of Xeric").icon(ItemID.OLMPET).groupHardcoreOnly().regions(12889, 13136, 13137, 13138, 13139, 13140, 13141, 13145, 13393, 13394, 13395, 13396, 13397, 13401)
        .entrance(object(ObjectID.RAIDS_DOORWAY).defaultWarnThreshold(2).closest().whenVarbit(VarbitID.RAIDS_CLIENT_PROGRESS, 0).whenVarbit(VarbitID.RAIDS_TIMER, 0))),
    RAIDS_THEATRE_OF_BLOOD(raid("Theatre of Blood").icon(ItemID.VERZIKPET).regions(12611, 12612, 12613, 12867, 12869, 13122, 13123, 13125, 13379)
        .entrance(object(ObjectID.TOB_SURFACE_RAID_ENTRANCE).defaultWarnThreshold(2)
            .regions(14642).warnChunks(938385, 938386, 938387, 940433, 940434, 940435).chunks(940434))),
    // 14672 is Osmumten's Burial Chamber.
    RAIDS_TOMBS_OF_AMASCUT(raid("Tombs of Amascut").icon(ItemID.WARDENPET_TUMEKEN).regions(14160, 14162, 14164, 14672, 14674, 14676, 15184, 15186, 15188, 15696, 15698, 15700)
        .entrance(object(ObjectID.TOA_LOBBY_RAID_ENTRY).defaultWarnThreshold(2).regions(13454).chunks(859251, 861299))),
    MG_BARBARIAN_ASSAULT(minigame("Barbarian Assault").groupHardcoreOnly().regions(7508, 7509, 10322)),
    MG_NIGHTMARE_ZONE(minigame("Nightmare Zone").groupHardcoreOnly().regions(9033)),
    MG_PEST_CONTROL(minigame("Pest Control").groupHardcoreOnly().regions(10536)),
    MG_PYRAMID_PLUNDER(minigame("Pyramid Plunder").regions(7749)),
    MG_TEMPLE_TREKKING(minigame("Temple Trekking").regions(8014, 8270, 8256, 8782, 9038, 9294, 9550, 9806)),
    MG_VOLCANIC_MINE(minigame("Volcanic Mine").regions(15263, 15262)),
    TD_DONTKNOWWHAT_FIGHT(teleportDisabled("Making Friends WIth My Arm Don't Know What Fight").unlessQuestCompleted(Quest.MAKING_FRIENDS_WITH_MY_ARM).regions(11425)),
    TD_EMISSARY_ENFORCER(teleportDisabled("Emissary Enforcer").unlessQuestCompleted(Quest.THE_FINAL_DAWN).regions(6807)),
    TD_LUNAR_DREAMS(teleportDisabled("Lunar Dreams").regions(7247, 7248)),
    TD_MOVARIOS_BASE(teleportDisabled("Movario's Base").regions(16461, 16717));

    @Getter
    private final String regionName;
    @Getter
    private final RegionType regionType;
    /** The encounter's regions, then its entrance's. */
    @Getter
    private final int[] regionIds;
    /** The regions of the encounter itself, without its entrance's. */
    private final int[] encounterRegionIds;
    /** The chunks each region is limited to, for regions with a chunk rule. */
    private final Map<Integer, List<Integer>> chunkRules;
    /** The regions where simply being there warns, rather than only at the entrance. */
    private final Set<Integer> warningRegionIds;
    @Getter
    private final RegionDeathType regionDeathType;
    @Getter
    private final EntranceDefinition regionEntrance;
    @Getter
    private final Quest questNotCompleted;
    /** The side panel icon, or -1 for none. */
    @Getter
    private final int icon;
    /** The default warn threshold of a boss with no entrance, or -1 for the usual default. */
    @Getter
    private final int warnThreshold;
    /** The floor the player must be on, or -1 for any. */
    private final int plane;
    private final int[] planeRegionIds;

    /** IDs that more than one rule needs. A nested class, since enum entries cannot read the enum's own constants. */
    private static final class Ids {
        static final int[] NIGHTMARE_ENTRY_NPCS = {NpcID.NIGHTMARE_ENTRY_READY, NpcID.NIGHTMARE_ENTRY_OPEN,
            NpcID.NIGHTMARE_ENTRY_CLOSED_01, NpcID.NIGHTMARE_ENTRY_CLOSED_02, NpcID.NIGHTMARE_ENTRY_CLOSED_03};
        static final int[] NIGHTMARE_ENTRY_PORTAL_AND_NPCS = IntStream.concat(
            Arrays.stream(NIGHTMARE_ENTRY_NPCS), IntStream.of(ObjectID.NIGHTMARE_CHALLENGE_PORTAL)).toArray();
    }

    private static final Map<Integer, RegionDefinition[]> ENTRANCES_BY_ID = buildEntranceIndex();
    private static final Map<EntranceDefinition, RegionDefinition> ENTRANCE_OWNERS = buildEntranceOwners();

    RegionDefinition(RegionBuilder region) {
        this.regionName = region.name;
        this.regionType = region.type;
        this.regionDeathType = region.deathType;
        this.questNotCompleted = region.questNotCompleted;
        this.icon = region.icon;
        this.warnThreshold = region.warnThreshold;
        if (region.warnThreshold != -1 && region.entrance != null) {
            throw new IllegalStateException(region.name + " sets a warn threshold on both the region and its entrance");
        }
        this.regionEntrance = region.entrance;
        this.encounterRegionIds = region.regionIds;
        this.plane = region.plane;
        this.planeRegionIds = region.planeRegionIds != null ? region.planeRegionIds : region.regionIds;

        int[] entranceRegionIds = region.entrance != null ? region.entrance.getRegionIds() : new int[0];
        for (int regionId : entranceRegionIds) {
            if (Arrays.stream(region.regionIds).anyMatch(id -> id == regionId)) {
                throw new IllegalStateException(region.name + " lists region " + regionId + " for both the encounter and its entrance");
            }
        }
        Map<Integer, List<Integer>> chunkRules = new HashMap<>();
        Set<Integer> warningRegionIds = new HashSet<>();
        addArea(region.regionIds, region.chunkIds, true, chunkRules, warningRegionIds);
        if (region.entrance != null) {
            addArea(entranceRegionIds, region.entrance.getWarnChunkIds(), !region.entrance.isSafe(),
                chunkRules, warningRegionIds);
        }
        this.regionIds = IntStream.concat(Arrays.stream(region.regionIds), Arrays.stream(entranceRegionIds)).toArray();
        this.chunkRules = Map.copyOf(chunkRules);
        this.warningRegionIds = Set.copyOf(warningRegionIds);
    }

    /** Records one area's chunk rule, if it has one, and whether being in it warns. */
    private static void addArea(int[] regionIds, List<Integer> chunkIds, boolean warns,
        Map<Integer, List<Integer>> chunkRules, Set<Integer> warningRegionIds) {
        for (int regionId : regionIds) {
            if (chunkIds != null) chunkRules.put(regionId, chunkIds);
            if (warns) warningRegionIds.add(regionId);
        }
    }

    /** The floor each region requires, for regions with a floor rule. */
    public static Map<Integer, Integer> getRegionPlaneMap() {
        Map<Integer, Integer> planes = new HashMap<>();
        for (RegionDefinition region : values()) {
            if (region.plane < 0) continue;
            for (int regionId : region.planeRegionIds) planes.put(regionId, region.plane);
        }
        return Map.copyOf(planes);
    }

    /** Entries whose deaths matter to the account, given the death types its account type counts. */
    private static Stream<RegionDefinition> withDeathTypes(List<RegionDeathType> deathTypes) {
        return Arrays.stream(values()).filter(region -> deathTypes.contains(region.regionDeathType));
    }

    /** Entries of the selected region types whose deaths matter to the account. */
    private static Stream<RegionDefinition> selected(List<RegionType> types, List<RegionDeathType> deathTypes) {
        return withDeathTypes(deathTypes).filter(region -> types.contains(region.regionType));
    }

    private static Stream<Integer> regionIdsOf(RegionDefinition region) {
        return Arrays.stream(region.regionIds).boxed();
    }

    /** True when simply being in this region of the entry warns, rather than only at its entrance. */
    private boolean warnsIn(int regionId) {
        return warningRegionIds.contains(regionId);
    }

    public static List<Integer> getEntranceIdsFromTypes(List<EntranceTargetType> selectedEntranceTypes, List<RegionDeathType> selectedRegionDeathTypes) {
        return withDeathTypes(selectedRegionDeathTypes)
                .map(RegionDefinition::getRegionEntrance)
                .filter(Objects::nonNull)
                .filter(entrance -> selectedEntranceTypes.contains(entrance.getObjectType()))
                .flatMap(entrance -> Arrays.stream(entrance.getEntranceIds()).boxed())
                .collect(Collectors.toList());
    }

    public static List<Integer> getRegionIdsFromTypes(List<RegionType> selectedRegionTypes, List<RegionDeathType> selectedRegionDeathTypes) {
        return selected(selectedRegionTypes, selectedRegionDeathTypes)
                .flatMap(region -> region.warningRegionIds.stream())
                .collect(Collectors.toList());
    }

    public static Set<Integer> getEntranceOnlyRegionIdsFromTypes(List<RegionType> selectedRegionTypes, List<RegionDeathType> selectedRegionDeathTypes) {
        return selected(selectedRegionTypes, selectedRegionDeathTypes)
                .filter(region -> region.regionEntrance != null)
                .flatMap(region -> regionIdsOf(region)
                    .filter(regionId -> !region.warnsIn(regionId) || region.regionEntrance.isBossInstanced()))
                .collect(Collectors.toSet());
    }

    public static Set<Integer> getInstancedOnlyRegionIdsFromTypes(List<RegionType> types, List<RegionDeathType> deaths) {
        Set<Integer> instanced = new HashSet<>();
        Set<Integer> unrestricted = new HashSet<>();
        selected(types, deaths).forEach(region -> {
            Set<Integer> destination = region.regionEntrance != null && region.regionEntrance.isBossInstanced()
                ? instanced : unrestricted;
            destination.addAll(region.warningRegionIds);
        });
        // Another enabled encounter may still make the ordinary region dangerous.
        instanced.removeAll(unrestricted);
        return instanced;
    }

    /**
     * The chunks each selected region is limited to. An encounter's chunk rule covers only its own regions,
     * and its entrance's only the entrance's. A chunk rule is dropped where another selected entry warns
     * across the whole region, as Edgeville Dungeon does around the Bryophyta entrance's chunk.
     * No region may have two chunk rules.
     */
    public static Map<Integer, List<Integer>> getChunkRequirementsFromTypes(List<RegionType> types, List<RegionDeathType> deaths) {
        Map<Integer, List<Integer>> requirements = new HashMap<>();
        Set<Integer> unrestricted = new HashSet<>();
        selected(types, deaths).forEach(region -> {
            for (int regionId : region.regionIds) {
                List<Integer> chunks = region.chunkRules.get(regionId);
                if (chunks == null) {
                    if (region.warnsIn(regionId)) unrestricted.add(regionId);
                } else if (requirements.put(regionId, chunks) != null) {
                    throw new IllegalStateException("Region " + regionId + " has two chunk rules");
                }
            }
        });
        requirements.keySet().removeAll(unrestricted);
        return requirements;
    }

    /** The encounter's regions and its entrance's. */
    public Set<Integer> getRegionIdSet() {
        return regionIdsOf(this).collect(Collectors.toUnmodifiableSet());
    }

    /** Where the entrance is looked for: its own regions when it has them, otherwise the whole entry's. */
    public int[] getEntranceSearchRegionIds() {
        return regionEntrance != null && regionEntrance.getRegionIds().length > 0 ? regionEntrance.getRegionIds() : regionIds;
    }

    /** The regions of the encounter itself, without its entrance's. */
    public Set<Integer> getEncounterRegionIdSet() {
        return Arrays.stream(encounterRegionIds).boxed().collect(Collectors.toUnmodifiableSet());
    }

    public static EntranceDefinition findEntrance(int id, WorldPoint location, EntranceTargetType type) {
        RegionDefinition[] candidates = ENTRANCES_BY_ID.get(id);
        if (candidates == null) return null;
        int chunkId = LocatedEntrance.computeChunkIdFromWorldPoint(location);
        int regionId = location.getRegionID();
        for (RegionDefinition region : candidates) {
            EntranceDefinition entrance = region.regionEntrance;
            if (entrance.getObjectType() != type
                && entrance.getObjectType() != EntranceTargetType.ANY) continue;

            if (entrance.isFromAnyRegion()) return entrance;
            if (entrance.getChunkIds() != null) {
                if (entrance.getChunkIds().contains(chunkId)) return entrance;
            } else {
                for (int allowedRegionId : region.getEntranceSearchRegionIds()) {
                    if (allowedRegionId == regionId) return entrance;
                }
            }
        }
        return null;
    }

    /** The table entry an entrance belongs to, or null for one made outside the table, such as a debug entrance. */
    public static RegionDefinition owning(EntranceDefinition entrance) {
        return ENTRANCE_OWNERS.get(entrance);
    }

    private static Map<EntranceDefinition, RegionDefinition> buildEntranceOwners() {
        Map<EntranceDefinition, RegionDefinition> owners = new IdentityHashMap<>();
        for (RegionDefinition region : values()) {
            if (region.regionEntrance != null) owners.put(region.regionEntrance, region);
        }
        return Collections.unmodifiableMap(owners);
    }

    /** Every ID that one of the table's entrance rules lists. */
    public static Set<Integer> entranceIds(java.util.function.Function<EntranceDefinition, Set<Integer>> rule) {
        return Arrays.stream(values())
                .map(RegionDefinition::getRegionEntrance)
                .filter(Objects::nonNull)
                .flatMap(entrance -> rule.apply(entrance).stream())
                .collect(Collectors.toUnmodifiableSet());
    }

    private static Map<Integer, RegionDefinition[]> buildEntranceIndex() {
        Map<Integer, List<RegionDefinition>> candidates = new HashMap<>();
        for (RegionDefinition region : values()) {
            if (region.regionEntrance == null) continue;
            for (int id : region.regionEntrance.getEntranceIds()) {
                candidates.computeIfAbsent(id, key -> new ArrayList<>()).add(region);
            }
        }
        // Keep every candidate in declaration order, including entrances which share an ID.
        Map<Integer, RegionDefinition[]> index = new HashMap<>();
        candidates.forEach((id, regions) -> index.put(id, regions.toArray(new RegionDefinition[0])));
        return Collections.unmodifiableMap(index);
    }

    public static Set<Integer> getSafeForRegularHardcoreRegionIds() {
        return withDeathTypes(List.of(RegionDeathType.UNSAFE_HCGIM))
                .flatMap(RegionDefinition::regionIdsOf)
                .collect(Collectors.toUnmodifiableSet());
    }
}
