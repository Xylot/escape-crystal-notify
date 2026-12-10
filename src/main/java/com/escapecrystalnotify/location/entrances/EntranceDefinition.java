package com.escapecrystalnotify.location.entrances;

import com.escapecrystalnotify.location.areas.PlaceConditions;
import com.escapecrystalnotify.util.Lists;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Getter;

/**
 * An entrance the plugin warns about: which objects or NPCs it is, where they count, and how to warn.
 * Area table entries start from {@link #object}, {@link #npc} or {@link #objectOrNpc} and add only
 * the rules that differ from the defaults; the rule methods are only called while the table is built. Each
 * method that takes a list adds to what earlier calls gave.
 * Every entrance is highlighted, and its "Enter" option moved down unless it is {@link #prioritized}.
 */
@Getter
public class EntranceDefinition
{
	private final EntranceKind kind;
	private final int[] entranceIds;
	private boolean prioritized;
	private List<Integer> foundInChunkIds;
	@Getter(lombok.AccessLevel.NONE)
	private Set<Integer> foundInChunkIdSet;
	private int[] regionIds = new int[0];
	private List<Integer> warnChunkIds;
	private boolean onlyEntranceWarns;
	/** Null when no side counts as inside. */
	private EntranceDirection entranceDirection;
	@Getter(lombok.AccessLevel.NONE)
	private final PlaceConditions.Builder conditionRules = new PlaceConditions.Builder();
	private PlaceConditions conditions = PlaceConditions.NONE;
	private boolean escapeCrystalDisabled;
	private boolean logoutBugPossible;
	/** Added from the developer debug settings rather than the area table. */
	private boolean debug;
	private boolean closest;
	private Set<Integer> respawnIds = Set.of();
	private Set<Integer> despawnClearIds = Set.of();
	private Set<Integer> goneWhenChangedIds = Set.of();
	private boolean fromAnyRegion;
	/** -1 when it despawns under the ID it spawned with. */
	private int despawnId = -1;
	private int endingNpcId = -1;
	private boolean sharedText;
	private boolean overlayText;

	private EntranceDefinition(EntranceKind kind, int... entranceIds)
	{
		this.kind = kind;
		this.entranceIds = entranceIds;
	}

	/** A game, wall or decorative object entrance, deprioritized and highlighted unless told otherwise. */
	public static EntranceDefinition object(int... objectIds)
	{
		return new EntranceDefinition(EntranceKind.OBJECT, objectIds);
	}

	public static EntranceDefinition npc(int... npcIds)
	{
		return new EntranceDefinition(EntranceKind.NPC, npcIds);
	}

	/** An entrance whose IDs may be objects or NPCs, such as one that changes form. */
	public static EntranceDefinition objectOrNpc(int... ids)
	{
		return new EntranceDefinition(EntranceKind.OBJECT_OR_NPC, ids);
	}

	/** An object or NPC ID added in the developer debug settings, highlighted wherever it appears. */
	public static EntranceDefinition debug(int entranceId)
	{
		EntranceDefinition definition = objectOrNpc(entranceId);
		definition.debug = true;
		return definition;
	}

	/** Highlighted, but its "Enter" option stays first. */
	public EntranceDefinition prioritized()
	{
		this.prioritized = true;
		return this;
	}

	/** The regions around the entrance, outside the encounter's own, that the player is warned in. */
	public EntranceDefinition regions(int... regionIds)
	{
		this.regionIds = Lists.append(this.regionIds, regionIds);
		return this;
	}

	/** Being in the entrance's regions only warns in these chunks of them. */
	public EntranceDefinition warnsInChunks(Integer... chunkIds)
	{
		this.warnChunkIds = Lists.append(this.warnChunkIds, chunkIds);
		return this;
	}

	/**
	 * Being in the entrance's regions does not warn: only the entrance itself is warned about there, as in a lobby.
	 * This does not make them safe; another area can still warn there.
	 */
	public EntranceDefinition onlyEntranceWarns()
	{
		this.onlyEntranceWarns = true;
		return this;
	}

	/** The entrance itself is only found in these chunks, rather than anywhere in its regions. */
	public EntranceDefinition foundInChunks(Integer... chunkIds)
	{
		this.foundInChunkIds = Lists.append(this.foundInChunkIds, chunkIds);
		this.foundInChunkIdSet = Set.copyOf(this.foundInChunkIds);
		return this;
	}

	public boolean hasFoundInChunkRule()
	{
		return foundInChunkIdSet != null;
	}

	public boolean isFoundInChunk(int chunkId)
	{
		return foundInChunkIdSet == null || foundInChunkIdSet.contains(chunkId);
	}

	/** The player is already inside once they are on this side of the entrance. */
	public EntranceDefinition insideWhen(EntranceDirection direction)
	{
		this.entranceDirection = direction;
		return this;
	}

	/**
	 * The entrance only counts while the player is on this floor, in these regions or, when none are given,
	 * wherever they are.
	 */
	public EntranceDefinition onPlane(int plane, int... regionIds)
	{
		conditionRules.onPlane(plane, regionIds);
		conditions = conditionRules.build(null);
		return this;
	}

	/**
	 * The entrance only counts while the player is in one of these regions, even where another area makes the
	 * player's region warn. Several calls widen the set.
	 */
	public EntranceDefinition onlyInRegions(int... regionIds)
	{
		conditionRules.onlyInRegions(regionIds);
		conditions = conditionRules.build(null);
		return this;
	}

	/** The entrance only counts while the player is on one of these floors of the scene. */
	public EntranceDefinition onInstancePlanes(int... planes)
	{
		conditionRules.onInstancePlanes(planes);
		conditions = conditionRules.build(null);
		return this;
	}

	/** The floor rule for every region, or null for none. */
	public Integer getPlane()
	{
		return conditions.getPlane();
	}

	/**
	 * The escape crystal does not work past this entrance, so it warns that it does not and has no crystal limit.
	 * Set by its area's {@code teleportDisabled()}, not written in the table.
	 */
	public EntranceDefinition crystalDisabled()
	{
		this.escapeCrystalDisabled = true;
		return this;
	}

	/** Logging out past this entrance could hit a logout bug. Set by its area's {@code safeguard(...)}. */
	public EntranceDefinition logoutBug()
	{
		this.logoutBugPossible = true;
		return this;
	}

	/** Only the nearest copy of each entrance ID is warned about. */
	public EntranceDefinition closest()
	{
		this.closest = true;
		return this;
	}

	/**
	 * These IDs, or all of the entrance's IDs when none are given, respawn in place: a new copy replaces the old one,
	 * and a despawn removes every copy in its region.
	 */
	public EntranceDefinition respawnsInPlace(int... ids)
	{
		this.respawnIds = Lists.append(this.respawnIds, idsOrAll(ids));
		return this;
	}

	/** Each copy of these NPC IDs, or all of them, is removed when one despawns. */
	public EntranceDefinition clearedOnDespawn(int... ids)
	{
		this.despawnClearIds = Lists.append(this.despawnClearIds, idsOrAll(ids));
		return this;
	}

	/** These IDs, or all of them, stop counting once their NPC changes into something else. */
	public EntranceDefinition goneWhenChanged(int... ids)
	{
		this.goneWhenChangedIds = Lists.append(this.goneWhenChangedIds, idsOrAll(ids));
		return this;
	}

	/** Matched wherever it is seen, such as a door seen from the neighbouring region. */
	public EntranceDefinition fromAnyRegion()
	{
		this.fromAnyRegion = true;
		return this;
	}

	/** The object despawns with this ID rather than the one it spawned with. */
	public EntranceDefinition despawnsAs(int objectId)
	{
		this.despawnId = objectId;
		return this;
	}

	/** No longer an entrance once this NPC spawns. */
	public EntranceDefinition goneWhenNpcSpawns(int npcId)
	{
		this.endingNpcId = npcId;
		return this;
	}

	/** Copies next to each other, such as the halves of a gate or double door, show one copy of the warning text. */
	public EntranceDefinition sharedText()
	{
		this.sharedText = true;
		return this;
	}

	/**
	 * The overlay writes the "Deprioritized Menu Text" setting under the entrance while the crystal is missing or
	 * inactive, as the menu would. For a prioritized entrance, whose "Enter" option keeps its place and so shows no
	 * such warning, this is the only place the text appears. The other crystal warnings keep their own text.
	 */
	public EntranceDefinition overlayText()
	{
		this.overlayText = true;
		return this;
	}

	/** True when a warning may take the "Enter" option's place: the entrance is not prioritized and the crystal works there. */
	public boolean canDeprioritize()
	{
		return !prioritized && !escapeCrystalDisabled;
	}

	/** True when the six-hour warning applies here: logging out could hit the logout bug, and the crystal works. */
	public boolean shouldDeprioritizeForLogoutBug()
	{
		return logoutBugPossible && !escapeCrystalDisabled;
	}

	private Set<Integer> idsOrAll(int[] ids)
	{
		return Arrays.stream(ids.length == 0 ? entranceIds : ids).boxed().collect(Collectors.toUnmodifiableSet());
	}

	/** Only counts while this varbit has this value. Several calls must all match. */
	public EntranceDefinition whenVarbit(int varbitId, int value)
	{
		conditionRules.whenVarbit(varbitId, value);
		conditions = conditionRules.build(null);
		return this;
	}

	/**
	 * Only counts while the player has this item in their inventory or worn equipment, such as the item used on
	 * the entrance to start the encounter. Several calls must all be carried.
	 */
	public EntranceDefinition whenCarrying(int itemId)
	{
		conditionRules.whenCarrying(itemId);
		conditions = conditionRules.build(null);
		return this;
	}
}
