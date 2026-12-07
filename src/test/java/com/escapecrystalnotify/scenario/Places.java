package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.scenario.Place.Area;
import java.util.List;
import net.runelite.api.Quest;

/** One place for each kind of area the plugin knows, plus somewhere no area applies. */
public final class Places
{
	public static final Place CERBERUS = Place.region("Cerberus", 4883, Area.boss("Cerberus"));
	public static final Place THEATRE_OF_BLOOD = Place.region("Theatre of Blood", 12611, Area.raid("Theatre of Blood"));
	public static final Place CATACOMBS = Place.region("Catacombs of Kourend", 6557, Area.dungeon("Catacombs of Kourend"));
	public static final Place PYRAMID_PLUNDER = Place.region("Pyramid Plunder", 7749, Area.minigame("Pyramid Plunder"));

	public static final Place FIGHT_CAVES = Place.region("Tzhaar Fight Caves", 9551, Area.boss("Tzhaar Fight Caves").groupHardcoreOnly());
	public static final Place INFERNO = Place.region("The Inferno", 9043, Area.boss("The Inferno").groupHardcoreOnly());
	public static final Place CHAMBERS = Place.region("Chambers of Xeric", 13136, Area.raid("Chambers of Xeric").groupHardcoreOnly());
	public static final Place PEST_CONTROL = Place.region("Pest Control", 10536, Area.minigame("Pest Control").groupHardcoreOnly());
	/** Shares its region with Nightmare Zone, whose dreams are on other floors of the scene. */
	public static final Place KING_BLACK_DRAGON = Place.region("King Black Dragon", 9033, Area.boss("King Black Dragon"));

	public static final Place LUNAR_DREAMS = Place.region("Lunar Dreams", 7247, Area.dungeon("Lunar Dreams").teleportDisabled());
	public static final Place MYSTERIOUS_FIGURE = Place.region("Mysterious Figure", 12432,
		Area.boss("Mysterious Figure").teleportDisabled().untilQuest(Quest.DESERT_TREASURE_II__THE_FALLEN_EMPIRE));
	public static final Place EMISSARY_ENFORCER = Place.region("Emissary Enforcer", 6807,
		Area.dungeon("Emissary Enforcer").teleportDisabled().untilQuest(Quest.THE_FINAL_DAWN));
	public static final Place ZULRAH = Place.region("Zulrah", 9007, Area.boss("Zulrah").zulrahDiarySafe());

	/** Brutus's pen outside its instance: only its entrance warns. */
	public static final Place BRUTUS_PEN = Place.chunk("Brutus's pen", 829849, Area.boss("Brutus").onlyInInstance());
	/** The same tile inside Brutus's instance. */
	public static final Place BRUTUS_INSTANCE = BRUTUS_PEN.instanced();
	/** The region outside Wintertodt's door, its entrance part. */
	public static final Place WINTERTODT_DOOR = Place.region("Wintertodt's door", 6461, Area.boss("Wintertodt").onlyEntranceWarns()).entrancePart();

	/** No area at all. */
	public static final Place NOWHERE = Place.region("nowhere", 10280, null);

	/** Every place above, in the order a journey visits them. */
	public static final List<Place> ALL = List.of(CERBERUS, THEATRE_OF_BLOOD, CATACOMBS, PYRAMID_PLUNDER, FIGHT_CAVES, INFERNO,
		CHAMBERS, PEST_CONTROL, KING_BLACK_DRAGON, LUNAR_DREAMS, MYSTERIOUS_FIGURE, EMISSARY_ENFORCER, ZULRAH, BRUTUS_PEN,
		BRUTUS_INSTANCE, WINTERTODT_DOOR, NOWHERE);

	private Places()
	{
	}
}
