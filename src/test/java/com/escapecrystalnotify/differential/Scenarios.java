package com.escapecrystalnotify.differential;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;
import net.runelite.api.Quest;
import net.runelite.api.Varbits;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import static com.escapecrystalnotify.differential.FakeGame.Kind.GAME_OBJECT;
import static com.escapecrystalnotify.differential.FakeGame.Kind.NPC;
import static com.escapecrystalnotify.differential.FakeGame.Kind.WALL_OBJECT;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.cancel;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.npc;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.object;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.walkHere;
import static com.escapecrystalnotify.differential.Scenario.MenuSpec.widget;

/**
 * Hand-written scenarios for behaviour a sweep cannot reach: sequences over time, special-cased entrances,
 * safeguards, settings changed mid-session, the plugin's lifecycle and the edge cases around each.
 */
final class Scenarios
{
	/** Cerberus's lair: a boss region with no chunk or floor rule. */
	static final int[] BOSS = Catalog.regionCentre(4883);
	private static final WorldPoint NEUTRAL = Sweeps.NEUTRAL;
	private static final int SIX_HOURS_TICKS = 6 * 60 * 100;

	enum Crystal
	{
		MISSING, INACTIVE, ACTIVE, ACTIVE_NO_LEFT_CLICK, EQUIPPED, STORED
	}

	private Scenarios()
	{
	}

	static List<Scenario> all()
	{
		List<Scenario> all = new ArrayList<>();
		for (Scenario.Account account : Scenario.Account.values())
		{
			for (Crystal crystal : Crystal.values()) all.add(enterBossRegion(account, crystal));
		}
		all.add(inactivityCountdown(false));
		all.add(inactivityCountdown(true));
		all.add(heldKeyAndCameraDuringCountdown());
		all.add(combatRequiredForNotifications());
		all.addAll(zulrah());
		all.addAll(teleportDisabled());
		all.addAll(godwarsDoor());
		all.add(thresholdUnderAnotherProfile());
		all.add(hydraWallDoor());
		all.addAll(tzhaar());
		all.add(whisperer());
		all.add(nightmare());
		all.add(yama());
		all.add(yamaThroneReload(5789));
		all.add(yamaThroneReload(6045));
		all.addAll(safeguards());
		all.add(mysteriousFigure());
		for (int rotation = -1; rotation < 4; rotation++) all.add(brutusInstance(rotation));
		all.add(grotesqueGuardiansFloors());
		all.add(chambersDoorways());
		all.addAll(lifecycle());
		all.addAll(settingsMidSession());
		all.add(accountTypeChanges());
		all.add(noLocalPlayer());
		all.add(teleportNpc());
		all.add(entranceMovesAndChanges());
		all.add(playerDisplays());
		return all;
	}

	// ---- Helpers ----

	static Consumer<FakeGame> crystal(Crystal crystal)
	{
		return g ->
		{
			switch (crystal)
			{
				case MISSING:
					break;
				case STORED:
					// The game holds the player's items, with the crystal among them.
					g.setVarbit(VarbitID.HOLDING_INVENTORY_LOCATION, 1);
					g.setVarbit(VarbitID.HOLDING_INVENTORY_CONTAINS_TELEPORT_CRYSTAL, 1);
					break;
				case EQUIPPED:
					g.setContainer(InventoryID.WORN, ItemID.TOB_TELEPORT);
					g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, 1);
					g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, 100);
					break;
				case INACTIVE:
					g.setContainer(InventoryID.INV, ItemID.TOB_TELEPORT);
					break;
				default:
					g.setContainer(InventoryID.INV, ItemID.TOB_TELEPORT);
					g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, 1);
					g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, 100);
			}
		};
	}

	/**
	 * Notifications are only sent in combat by default, so every scenario starts with the player's health bar
	 * showing unless it says otherwise.
	 */
	private static Scenario base(String name, Scenario.Account account, Crystal crystal)
	{
		return Scenario.named(name).account(account).startAt(NEUTRAL.getX(), NEUTRAL.getY(), 0).before(crystal(crystal))
			.before(g -> g.setHealthScale(30));
	}

	private static int[] chunk(int chunkId)
	{
		return Catalog.chunkCentre(chunkId);
	}

	private static int[] region(int regionId)
	{
		return Catalog.regionCentre(regionId);
	}

	// ---- Notifications ----

	/** Walks into a boss region, stays, leaves and comes back, for each account type and crystal state. */
	static Scenario enterBossRegion(Scenario.Account account, Crystal crystal)
	{
		Scenario scenario = base("enter boss region " + account + " crystal " + crystal, account, crystal);
		if (crystal == Crystal.ACTIVE_NO_LEFT_CLICK) scenario.otherSetting("menuentryswapper", "item_" + ItemID.TOB_TELEPORT, "1");
		return scenario
			.arrive(BOSS[0], BOSS[1], 0)
			.ticks(3)
			.arrive(NEUTRAL.getX(), NEUTRAL.getY(), 0)
			.arrive(BOSS[0], BOSS[1], 0)
			.step("drop crystal", d -> d.inventory())
			.tick()
			.step("pick crystal up", d -> d.inventory(ItemID.TOB_TELEPORT))
			.ticks(2);
	}

	/** Stands idle until the crystal would teleport, gives input, and idles again. */
	static Scenario inactivityCountdown(boolean ticksFormat)
	{
		Scenario scenario = base("inactivity countdown " + (ticksFormat ? "in ticks" : "in seconds"), Scenario.Account.HARDCORE, Crystal.MISSING)
			.before(g ->
			{
				g.setContainer(InventoryID.INV, ItemID.TOB_TELEPORT);
				g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, 1);
				g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, 20);
			})
			.setting("notifyTimeUntilTeleportThreshold", ticksFormat ? 8 : 5);
		if (ticksFormat)
		{
			scenario.setting("notificationInactivityTimeFormat", "GAME_TICKS").setting("onScreenWidgetInactivityTimeFormat", "GAME_TICKS");
		}
		return scenario
			.arrive(BOSS[0], BOSS[1], 0)
			.ticks(24)
			.step("input", d ->
			{
				d.input();
				d.tick();
			})
			.ticks(18)
			.change("notifyTimeUntilTeleportThreshold", 3)
			.ticks(4);
	}

	/** Holding a key or moving the camera counts as activity in the new estimate; the old one only read idle time. */
	static Scenario heldKeyAndCameraDuringCountdown()
	{
		return base("held key and camera during countdown", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(BOSS[0], BOSS[1], 0)
			.ticks(5)
			.step("press shift", d -> d.pressKey(java.awt.event.KeyEvent.VK_SHIFT))
			.ticks(3)
			.step("release shift", d -> d.releaseKey(java.awt.event.KeyEvent.VK_SHIFT))
			.ticks(3)
			.step("zoom camera", d -> d.game.setVarcInt(VarClientID.CAMERA_ZOOM_SMALL, 500))
			.ticks(2)
			.step("cutscene starts", d -> d.varbit(VarbitID.CUTSCENE_STATUS, 1))
			.step("zoom in cutscene", d -> d.game.setVarcInt(VarClientID.CAMERA_ZOOM_SMALL, 700))
			.ticks(3);
	}

	static Scenario combatRequiredForNotifications()
	{
		return base("combat required for notifications", Scenario.Account.HARDCORE, Crystal.MISSING)
			.setting("requireCombatForNotifications", true)
			.before(g -> g.setHealthScale(-1))
			.arrive(BOSS[0], BOSS[1], 0)
			.ticks(2)
			.step("health bar shows", d -> d.healthBar(true))
			.ticks(2)
			.step("health bar hides", d -> d.healthBar(false))
			.ticks(2);
	}

	// ---- Special regions ----

	static List<Scenario> zulrah()
	{
		List<Scenario> scenarios = new ArrayList<>();
		int[] shrine = region(9007);
		int[] boat = chunk(565630);
		for (boolean diary : new boolean[]{false, true})
		{
			for (boolean exclude : new boolean[]{false, true})
			{
				for (boolean died : new boolean[]{false, true})
				{
					scenarios.add(base("zulrah diary " + diary + " exclude " + exclude + " died " + died, Scenario.Account.HARDCORE, Crystal.MISSING)
						.setting("excludeZulrahWithEliteDiary", exclude)
						.before(g ->
						{
							g.setVarbit(Varbits.DIARY_WESTERN_ELITE, diary ? 1 : 0);
							g.setVarbit(VarbitID.ZULRAH_REVIVE, died ? 1 : 0);
						})
						.arrive(boat[0], boat[1], 0)
						.spawn("boat", GAME_OBJECT, ObjectID.SNAKEBOSS_BOAT, boat[0], boat[1], 0)
						.tick()
						.hover("boat", cancel(), walkHere(), object("Board", ObjectID.SNAKEBOSS_BOAT))
						.arrive(shrine[0], shrine[1], 0)
						.ticks(2));
				}
			}
		}
		return scenarios;
	}

	static List<Scenario> teleportDisabled()
	{
		List<Scenario> scenarios = new ArrayList<>();
		int[] lunar = region(7247);
		int[] emissary = region(6807);
		for (int questState : new int[]{1, 2})
		{
			scenarios.add(base("teleport disabled regions quest state " + questState, Scenario.Account.HARDCORE, Crystal.ACTIVE)
				.before(g -> g.setQuestState(Quest.THE_FINAL_DAWN.getId(), questState))
				.arrive(lunar[0], lunar[1], 0)
				.ticks(2)
				.arrive(emissary[0], emissary[1], 0)
				.ticks(2)
				.change("displayTeleportDisabled", false)
				.ticks(1));
		}
		return scenarios;
	}

	// ---- Entrances ----

	/** Saradomin's door: inside is west of the door, the door's own tile included. */
	static List<Scenario> godwarsDoor()
	{
		List<Scenario> scenarios = new ArrayList<>();
		int[] door = chunk(744082);
		int id = ObjectID.GODWARS_DUNGEON_DOOR_SARADOMIN;
		for (Scenario.Account account : new Scenario.Account[]{Scenario.Account.REGULAR, Scenario.Account.HARDCORE})
		{
			Scenario scenario = base("godwars door " + account, account, Crystal.ACTIVE)
				.before(g -> g.setVarbit(VarbitID.TELEPORT_CRYSTAL_AFK_DELAY, 16))
				.arrive(door[0] + 3, door[1], 0)
				.spawn("door", GAME_OBJECT, id, door[0], door[1], 0)
				.tick();
			for (int dx = 2; dx >= -2; dx--)
			{
				scenario.walk(door[0] + dx, door[1], 0).hover("door from x" + (dx >= 0 ? "+" : "") + dx, cancel(), walkHere(), object("Open", id));
			}
			scenario.walk(door[0] + 1, door[1], 0)
				.rightClick("door", cancel(), walkHere(), object("Open", id))
				.step("click set crystal maximum", d -> d.click("Set crystal limit", "Set crystal maximum"))
				.step("type a bad value", d -> d.submitChatbox("one"))
				.step("type 1, below the minimum", d -> d.submitChatbox("1"))
				.step("type 12", d -> d.submitChatbox("12"))
				.hover("door after raising maximum", cancel(), walkHere(), object("Open", id))
				.change("showSetCrystalMaximumOption", false)
				.rightClick("door without the option", cancel(), walkHere(), object("Open", id))
				.change("deprioritizeEntranceEnterOption", false)
				.hover("door without deprioritizing", cancel(), walkHere(), object("Open", id))
				.change("deprioritizeEntranceEnterOption", true)
				.step("crystal teleport turned off", d -> d.varbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, 0))
				.tick()
				.hover("door with inactive crystal", cancel(), walkHere(), object("Open", id))
				.step("pvp world", d -> d.worldTypes(EnumSet.of(WorldType.MEMBERS, WorldType.PVP)))
				.tick()
				.hover("door in a pvp world", cancel(), walkHere(), object("Open", id))
				.despawn("door")
				.tick();
			scenarios.add(scenario);
		}
		return scenarios;
	}

	/** A crystal limit typed after switching profile must not be saved to the new profile. */
	static Scenario thresholdUnderAnotherProfile()
	{
		int[] door = chunk(744082);
		int id = ObjectID.GODWARS_DUNGEON_DOOR_SARADOMIN;
		return base("threshold typed under another profile", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.setting("maximumSeconds_BOSS_COMMANDER_ZILYANA", 30)
			.arrive(door[0] + 1, door[1], 0)
			.spawn("door", GAME_OBJECT, id, door[0], door[1], 0)
			.tick()
			.hover("door with saved maximum", cancel(), walkHere(), object("Open", id))
			.rightClick("door", cancel(), walkHere(), object("Open", id))
			.step("click set crystal maximum", d -> d.click("Set crystal limit", "Set crystal maximum"))
			.step("switch profile", d -> d.switchProfile("second"))
			.step("type 9", d -> d.submitChatbox("9"))
			.hover("door after profile switch", cancel(), walkHere(), object("Open", id));
	}

	/** The Hydra door is a wall object listed for every Hydra region. */
	static Scenario hydraWallDoor()
	{
		int[] room = region(5536);
		int id = ObjectID.KARUULM_HYDRA_ROOM_DOOR;
		return base("hydra wall door", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(room[0] - 2, room[1], 0)
			.spawn("door", WALL_OBJECT, id, room[0], room[1], 0)
			.tick()
			.hover("door from the west", cancel(), walkHere(), object("Open", id))
			.walk(room[0] + 1, room[1], 0)
			.hover("door from the east", cancel(), walkHere(), object("Open", id))
			.despawn("door")
			.tick();
	}

	static List<Scenario> tzhaar()
	{
		List<Scenario> scenarios = new ArrayList<>();
		int[] inferno = chunk(637567);
		int[] caves = chunk(623237);
		for (Scenario.Account account : new Scenario.Account[]{Scenario.Account.HARDCORE, Scenario.Account.GROUP_HARDCORE})
		{
			scenarios.add(base("tzhaar entrances " + account, account, Crystal.ACTIVE)
				.arrive(inferno[0] + 1, inferno[1], 0)
				.spawn("inferno", GAME_OBJECT, ObjectID.INFERNO_ENTRANCE, inferno[0], inferno[1], 0)
				.tick()
				.hover("inferno", cancel(), walkHere(), object("Jump-in", ObjectID.INFERNO_ENTRANCE))
				.step("inferno respawns in place", d -> d.spawn("inferno2", GAME_OBJECT, ObjectID.INFERNO_ENTRANCE,
					new WorldPoint(inferno[0], inferno[1], 0), FakeGame.TOP_VIEW))
				.tick()
				.despawn("inferno")
				.tick()
				.arrive(caves[0] + 1, caves[1], 0)
				.spawn("caves", GAME_OBJECT, ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE, caves[0], caves[1], 0)
				.tick()
				.hover("fight caves", cancel(), walkHere(), object("Enter", ObjectID.TZHAAR_FIGHTCAVE_WALL_ENTRANCE)));
		}
		return scenarios;
	}

	/** The Whisperer's entrance NPC can be anywhere, and stops being one when it transforms. */
	static Scenario whisperer()
	{
		int[] arena = region(10595);
		return base("whisperer", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(arena[0], arena[1], 0)
			.spawn("whisperer", NPC, NpcID.WHISPERER_SPAWN, arena[0] + 2, arena[1], 0)
			.tick()
			.hover("whisperer", cancel(), walkHere(), npc("Disturb", "whisperer", NpcID.WHISPERER_SPAWN))
			.step("whisperer transforms", d -> d.changeNpc("whisperer", NpcID.WHISPERER))
			.tick();
	}

	/** Nightmare's entrance NPCs are rechecked after a region load and cleared when they despawn. */
	static Scenario nightmare()
	{
		int[] entry = chunk(974019);
		return base("nightmare", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(entry[0] + 1, entry[1], 0)
			.spawn("entry", NPC, NpcID.NIGHTMARE_ENTRY_READY, entry[0], entry[1], 0)
			.tick()
			.hover("entry", cancel(), walkHere(), npc("Enter", "entry", NpcID.NIGHTMARE_ENTRY_READY))
			.step("region reloads with the NPC still there", d ->
			{
				d.gameState(net.runelite.api.GameState.LOADING);
				d.gameState(net.runelite.api.GameState.LOGGED_IN);
			})
			.ticks(2)
			.despawn("entry")
			.tick()
			.spawn("portal", GAME_OBJECT, ObjectID.NIGHTMARE_CHALLENGE_PORTAL, entry[0], entry[1], 0)
			.tick();
	}

	/** Yama's throne stops being an entrance when it changes, and the voice is cleared when it despawns. */
	static Scenario yama()
	{
		int[] throne = chunk(384237);
		return base("yama", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(throne[0] + 1, throne[1], 0)
			.spawn("throne", NPC, NpcID.YAMA_THRONE_OCCUPIED, throne[0], throne[1], 0)
			.spawn("voice", NPC, NpcID.VOICE_OF_YAMA_3OP, throne[0] - 1, throne[1], 0)
			.tick()
			.step("region reloads", d ->
			{
				d.gameState(net.runelite.api.GameState.LOADING);
				d.gameState(net.runelite.api.GameState.LOGGED_IN);
			})
			.ticks(2)
			.despawn("voice")
			.tick()
			.step("throne changes", d -> d.changeNpc("throne", NpcID.YAMA_THRONE_OCCUPIED + 1))
			.tick();
	}

	/** The throne seen again after a region reload, in each Yama region: it must still be listed once. */
	static Scenario yamaThroneReload(int regionId)
	{
		int[] centre = region(regionId);
		return base("yama throne reload in " + regionId, Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(centre[0] + 1, centre[1], 0)
			.spawn("throne", NPC, NpcID.YAMA_THRONE_OCCUPIED, centre[0], centre[1], 0)
			.tick()
			.step("region reloads, throne spawns again", d ->
			{
				// A reload replaces every NPC in the scene with a new one.
				d.arrive(new WorldPoint(centre[0] + 1, centre[1], 0));
				d.spawn("throne", NPC, NpcID.YAMA_THRONE_OCCUPIED, new WorldPoint(centre[0], centre[1], 0), FakeGame.TOP_VIEW);
			})
			.ticks(2);
	}

	// ---- Safeguards ----

	/**
	 * Every boss marked .safeguard(...) in the candidate's region table, under each logout and six-hour mode, on a
	 * regular and a hardcore account: its entrance (and its despawn, when it despawns as another ID), logout at
	 * the entrance, in the lobby and in the fight, its floors when it has them, the six-hour warning switching
	 * off, the notice's "Confirm fix" (from the panel's own menu on a regular account, from the added right-click
	 * entry on a hardcore one), and leaving.
	 */
	static List<Scenario> safeguards()
	{
		List<Scenario> scenarios = new ArrayList<>();
		for (Safeguards.Boss boss : Safeguards.all())
		{
			for (String mode : new String[]{"DISABLED", "HC_ONLY", "ALWAYS"})
			{
				for (Scenario.Account account : new Scenario.Account[]{Scenario.Account.REGULAR, Scenario.Account.HARDCORE})
				{
					scenarios.add(safeguard(boss, mode, account));
				}
			}
		}
		return scenarios;
	}

	private static Scenario safeguard(Safeguards.Boss boss, String mode, Scenario.Account account)
	{
		int[] lobby = chunk(boss.lobbyChunk);
		int[] fight = boss.fight;
		int[] door = chunk(boss.entranceChunk);
		FakeGame.Kind doorKind = boss.entranceIsNpc ? NPC : GAME_OBJECT;
		Scenario scenario = base(boss.key + " safeguard " + mode + " " + account, account, Crystal.ACTIVE)
			.developerMode()
			.setting(boss.key + "LogoutSafeguardMode", mode)
			.setting(boss.key + "SixHourMode", mode)
			.setting("ticksSinceLoginOverride", SIX_HOURS_TICKS - 100)
			.arrive(door[0] + 1, door[1], 0)
			.spawn("entrance", doorKind, boss.entranceId, door[0], door[1], 0)
			.tick()
			.hover("entrance", cancel(), walkHere(), boss.entranceIsNpc ? npc("Enter", boss.name, boss.entranceId) : object("Enter", boss.entranceId))
			.hover("logout at the entrance", cancel(), widget("Logout"));
		if (boss.entranceDespawnId >= 0)
		{
			scenario.step("entrance despawns as its other ID", d ->
			{
				d.setEntityId("entrance", boss.entranceDespawnId);
				d.despawn("entrance");
			}).tick();
		}
		scenario.arrive(lobby[0], lobby[1], 0)
			.hover("logout in lobby", cancel(), widget("Logout"))
			.arrive(fight[0], fight[1], 0)
			.hover("logout in fight", cancel(), widget("Logout"))
			.hover("logout only entry", widget("Logout"));
		if (!boss.enableSpawnIds.isEmpty())
		{
			int firstBoss = boss.enableSpawnIds.get(0);
			int nextBoss = boss.enableSpawnIds.get(boss.enableSpawnIds.size() - 1);
			scenario.spawn("floor boss", NPC, firstBoss, fight[0] + 3, fight[1], 0)
				.tick()
				.hover("logout while the floor boss is up", cancel(), widget("Logout"))
				.spawn("floor cleared", GAME_OBJECT, boss.disableSpawnIds.get(0), fight[0], fight[1] + 2, 0)
				.tick()
				.hover("logout between floors", cancel(), widget("Logout"))
				.spawn("next floor boss", NPC, nextBoss, fight[0] + 3, fight[1], 0)
				.tick()
				.hover("logout on next floor", cancel(), widget("Logout"));
		}
		scenario.change("ticksSinceLoginOverride", -1)
			.tick()
			.hover("logout early in session", cancel(), widget("Logout"))
			.arrive(lobby[0], lobby[1], 0)
			.step("mouse over the safeguard panel and right-click", d ->
			{
				d.mouseOver("SafeguardPanel");
				d.rightClick(cancel(), walkHere());
			});
		if (account == Scenario.Account.REGULAR)
		{
			scenario.step("confirm the fix from the panel's own menu", d -> d.clickOverlayMenu("SafeguardPanel", "Confirm fix"));
		}
		else
		{
			scenario.step("click the added confirm entry", d -> d.click("Confirm fix"));
		}
		scenario.tick()
			.change("display" + boss.name + "FixInfo", true)
			.tick()
			.arrive(NEUTRAL.getX(), NEUTRAL.getY(), 0);
		if (!boss.enableSpawnIds.isEmpty())
		{
			scenario.spawn("floor boss elsewhere", NPC, boss.enableSpawnIds.get(0), NEUTRAL.getX() + 1, NEUTRAL.getY(), 0);
		}
		return scenario.tick();
	}

	/** The altar stops being an entrance once the fight's NPC spawns. */
	static Scenario mysteriousFigure()
	{
		int[] hideout = region(12432);
		return base("mysterious figure", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(hideout[0] + 1, hideout[1], 0)
			.spawn("altar", GAME_OBJECT, ObjectID.DT2_HIDEOUT_ALTAR_OP, hideout[0], hideout[1], 0)
			.tick()
			.hover("altar", cancel(), walkHere(), object("Search", ObjectID.DT2_HIDEOUT_ALTAR_OP))
			.spawn("figure", NPC, NpcID.DT2_PURSUER_HIDEOUT_COMBAT, hideout[0] + 4, hideout[1], 0)
			.tick();
	}

	// ---- Instances and floors ----

	/** Brutus only counts inside its instance; rotation -1 means not in an instance at all. */
	static Scenario brutusInstance(int rotation)
	{
		int[] gate = chunk(833947);
		int[] pen = chunk(829849);
		String where = rotation < 0 ? "not instanced" : "instance rotation " + rotation;
		return base("brutus " + where, Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.step("enter", d ->
			{
				WorldPoint at = new WorldPoint(gate[0] + 1, gate[1], 0);
				if (rotation < 0) d.arrive(at);
				else d.instance(true, rotation, at);
			})
			.tick()
			.spawn("gate", GAME_OBJECT, ObjectID.FENCEGATE_R_COWBOSS_START, gate[0], gate[1], 0)
			.tick()
			.hover("gate", cancel(), walkHere(), object("Open", ObjectID.FENCEGATE_R_COWBOSS_START))
			.walk(gate[0] - 1, gate[1] - 1, 0)
			.hover("gate from the other side", cancel(), walkHere(), object("Open", ObjectID.FENCEGATE_R_COWBOSS_START))
			.walk(pen[0], pen[1], 0)
			.tick();
	}

	/** The rooftop entrance is on the second floor; the player tries every floor. */
	static Scenario grotesqueGuardiansFloors()
	{
		int[] roof = chunk(876986);
		Scenario scenario = base("grotesque guardians floors", Scenario.Account.HARDCORE, Crystal.ACTIVE);
		for (int floor = 0; floor < 4; floor++)
		{
			int plane = floor;
			scenario.step("floor " + plane, d ->
			{
				d.arrive(new WorldPoint(roof[0] + 1, roof[1], plane));
				d.spawn("door", GAME_OBJECT, ObjectID.SLAYER_ROOF_ENTRANCE, new WorldPoint(roof[0], roof[1], 1), FakeGame.TOP_VIEW);
				d.tick();
				d.hover(cancel(), walkHere(), object("Enter", ObjectID.SLAYER_ROOF_ENTRANCE));
			});
		}
		return scenario;
	}

	/** Raid doorways: only the closest counts, only before the raid starts, and only in the player's world view. */
	static Scenario chambersDoorways()
	{
		int[] lobby = region(12889);
		int id = ObjectID.RAIDS_DOORWAY;
		return base("chambers doorways", Scenario.Account.GROUP_HARDCORE, Crystal.ACTIVE)
			.arrive(lobby[0], lobby[1], 0)
			.spawn("near", GAME_OBJECT, id, lobby[0] + 2, lobby[1], 0)
			.spawn("far", GAME_OBJECT, id, lobby[0] + 9, lobby[1], 0)
			.step("spawn a doorway on a boat", d -> d.spawn("boat", GAME_OBJECT, id, new WorldPoint(lobby[0] + 1, lobby[1], 0), FakeGame.OTHER_VIEW))
			.tick()
			.hover("doorway", cancel(), walkHere(), object("Pass", id))
			.walk(lobby[0] + 8, lobby[1], 0)
			.hover("doorway after walking", cancel(), walkHere(), object("Pass", id))
			.setVarbit(VarbitID.RAIDS_TIMER, 1)
			.tick()
			.hover("doorway once the raid started", cancel(), walkHere(), object("Pass", id))
			.setVarbit(VarbitID.RAIDS_TIMER, 0)
			.setVarbit(VarbitID.RAIDS_CLIENT_PROGRESS, 1)
			.tick();
	}

	// ---- Lifecycle and settings ----

	static List<Scenario> lifecycle()
	{
		List<Scenario> scenarios = new ArrayList<>();
		scenarios.add(base("login hop logout", Scenario.Account.HARDCORE, Crystal.MISSING)
			.arrive(BOSS[0], BOSS[1], 0)
			.ticks(2)
			.step("hop", Driver::hop)
			.ticks(2)
			.step("logout", Driver::logout)
			.step("login", Driver::login)
			.ticks(2));
		scenarios.add(base("plugin turned off and on", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(BOSS[0], BOSS[1], 0)
			.spawn("door", GAME_OBJECT, ObjectID.GODWARS_DUNGEON_DOOR_SARADOMIN, BOSS[0] + 1, BOSS[1], 0)
			.ticks(2)
			.step("turn off", Driver::shutDown)
			.tick()
			.step("turn on", Driver::startUp)
			.ticks(2));
		scenarios.add(base("repeated notifications", Scenario.Account.HARDCORE, Crystal.INACTIVE)
			.arrive(BOSS[0], BOSS[1], 0)
			.ticks(30));
		return scenarios;
	}

	static List<Scenario> settingsMidSession()
	{
		List<Scenario> scenarios = new ArrayList<>();
		scenarios.add(base("settings changed in boss region", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(BOSS[0], BOSS[1], 0)
			.tick()
			.change("displayBosses", false)
			.tick()
			.change("displayBosses", true)
			.tick()
			.change("excludeRegionIds", "4883")
			.tick()
			.change("excludeRegionIds", "")
			.change("includeRegionIds", "10280, junk, ,3")
			.arrive(NEUTRAL.getX(), NEUTRAL.getY(), 0)
			.change("includeRegionIds", "")
			.tick()
			.change("displayEverywhere", true)
			.tick()
			.change("displayEverywhere", false)
			.change("enableInfoBox", false)
			.tick()
			.change("enableInfoBox", true)
			.change("alwaysDisplayInfoBox", true)
			.tick()
			.change("activeWidgetPriority", "HIGH")
			.change("activeWidgetLayer", "ALWAYS_ON_TOP")
			.tick()
			.change("showSidePanel", false)
			.change("showSidePanel", true)
			.step("profile changed", Driver::profileChanged)
			.tick());
		scenarios.add(base("hardcore requirement on a regular account", Scenario.Account.REGULAR, Crystal.MISSING)
			.arrive(BOSS[0], BOSS[1], 0)
			.ticks(2)
			.change("requireHardcoreAccountType", false)
			.ticks(2)
			.change("requireHardcoreAccountType", true)
			.ticks(1));
		scenarios.add(base("debug mode and debug entrances", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.developerMode()
			.arrive(BOSS[0], BOSS[1], 0)
			.change("enableDebugMode", true)
			.change("debugEntranceObjects", "1234, 5678")
			.change("debugEntranceNpcs", "4321")
			.spawn("debugObject", GAME_OBJECT, 1234, BOSS[0] + 1, BOSS[1], 0)
			.spawn("debugNpc", NPC, 4321, BOSS[0] - 1, BOSS[1], 0)
			.tick()
			.hover("debug object", cancel(), walkHere(), object("Use", 1234))
			.change("testingAccountTypeOverride", "NON_HARDCORE")
			.tick()
			.change("enableDebugMode", false)
			.tick());
		return scenarios;
	}

	static Scenario accountTypeChanges()
	{
		return base("account type changes mid-session", Scenario.Account.REGULAR, Crystal.MISSING)
			.arrive(BOSS[0], BOSS[1], 0)
			.tick()
			.step("becomes hardcore", d -> d.account(Scenario.Account.HARDCORE))
			.ticks(2)
			.step("becomes group hardcore", d -> d.account(Scenario.Account.GROUP_HARDCORE))
			.ticks(2)
			.step("hardcore main world", d -> d.account(Scenario.Account.HARDCORE_MAIN))
			.ticks(2)
			.step("loses hardcore status", d -> d.account(Scenario.Account.IRONMAN))
			.ticks(2);
	}

	/** A tick with no local player, as happens briefly while logging in. */
	static Scenario noLocalPlayer()
	{
		return base("tick without a local player", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(BOSS[0], BOSS[1], 0)
			.step("player gone", d -> d.playerPresent(false))
			.tick()
			.step("player back", d -> d.playerPresent(true))
			.tick();
	}

	/** Using the crystal shows the teleport NPC; the cast animation spawns it. */
	static Scenario teleportNpc()
	{
		return base("teleport npc", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.setting("enableTeleportNpc", true)
			.arrive(BOSS[0], BOSS[1], 0)
			.step("cast teleport", d -> d.animation(AnimationID.HUMAN_CASTTELEPORT))
			.step("crystal used up", d -> d.inventory())
			.step("client ticks", d ->
			{
				d.clientTick();
				d.clientTick();
				d.clientTick();
			})
			.step("animation ends", d -> d.animation(-1))
			.tick();
	}

	/** The outline, ground circle and 3D crystal around the player, as the crystal turns on and off. */
	static Scenario playerDisplays()
	{
		return base("player outline circle and 3d crystal", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.setting("enablePlayerOutline", true)
			.setting("enablePlayerCircle", true)
			.setting("enableCrystal3d", true)
			.arrive(BOSS[0], BOSS[1], 0)
			.step("frames", d ->
			{
				d.clientTick();
				d.clientTick();
			})
			.step("crystal turned off", d -> d.varbit(VarbitID.TELEPORT_CRYSTAL_AFK_MODE, 0))
			.tick()
			.step("frames after turning off", d -> d.clientTick())
			.change("crystal3dDisplayStyle", "RIGHT_OF_HEAD")
			.step("frames beside the player", d -> d.clientTick())
			.arrive(NEUTRAL.getX(), NEUTRAL.getY(), 0)
			.step("frames outside the region", d -> d.clientTick());
	}

	/** An entrance that moves, and one whose NPC changes ID, stops counting. */
	static Scenario entranceMovesAndChanges()
	{
		int[] door = chunk(744082);
		int id = ObjectID.GODWARS_DUNGEON_DOOR_SARADOMIN;
		return base("entrance moves", Scenario.Account.HARDCORE, Crystal.ACTIVE)
			.arrive(door[0] + 1, door[1], 0)
			.spawn("door", GAME_OBJECT, id, door[0], door[1], 0)
			.tick()
			.step("door moves", d -> d.moveEntity("door", new WorldPoint(door[0], door[1] + 1, 0)))
			.tick()
			.hover("moved door", cancel(), walkHere(), object("Open", id));
	}
}
