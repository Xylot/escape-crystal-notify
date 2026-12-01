package com.escapecrystalnotify.entrance;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import lombok.Getter;

/**
 * An entrance the plugin warns about: which objects or NPCs it is, where they count, and how to warn.
 * Region table entries start from {@link #object}, {@link #npc} or {@link #objectOrNpc} and add only
 * the rules that differ from the defaults; the rule methods are only called while the table is built.
 */
@Getter
public class EntranceDefinition
{
	private final EntranceTargetType objectType;
	private final int[] entranceIds;
	private EntranceWarningMode overlayType = EntranceWarningMode.DEPRIORITIZED_WITH_HIGHLIGHT;
	/** The chunks the entrance must be in, or null to accept anywhere in its regions. */
	private List<Integer> chunkIds;
	/** The regions outside the encounter that count as being at its entrance, such as a lobby, or none. */
	private int[] regionIds = new int[0];
	/** Only these chunks of the entrance's regions warn, or null for all of them. */
	private List<Integer> warnChunkIds;
	/** Being in the entrance's regions is safe: only the entrance itself is warned about there. */
	private boolean safe;
	/** The default maximum crystal setting in seconds to warn above, or -1 when unset, as for a debug entrance. */
	private int defaultWarnThreshold = -1;
	/** The side of the entrance that counts as already inside, or null when there is none. */
	private EntranceDirection entranceDirection;
	private EntrancePlane planeLevel = EntrancePlane.ANY;
	private boolean escapeCrystalDisabled;
	private boolean logoutBugPossible;
	/** Added from the developer debug settings rather than the region table. */
	private boolean debug;
	private boolean bossInstanced;
	/** Only the nearest copy of each entrance ID is warned about. */
	private boolean closest;
	private Map<Integer, IntPredicate> varbitConstraints;
	/** IDs that respawn in place: a new copy replaces the old one, and a despawn removes every copy. */
	private Set<Integer> respawnIds = Set.of();
	/** NPC IDs whose despawn removes every copy, wherever it was recorded. */
	private Set<Integer> despawnClearIds = Set.of();
	/** NPC IDs already standing when a region finishes loading, so they send no spawn event. */
	private Set<Integer> recheckIds = Set.of();
	/** IDs that stop being an entrance once their NPC changes into something else. */
	private Set<Integer> goneWhenChangedIds = Set.of();
	/** Matched wherever it is seen, and recorded under its own table entry's regions. */
	private boolean fromAnyRegion;
	/** The object ID it despawns as, when that differs from the ID it spawned with, or -1. */
	private int despawnId = -1;
	/** The NPC whose spawn means this is no longer an entrance, such as a fight starting, or -1. */
	private int endingNpcId = -1;
	/** Copies next to each other, such as the halves of a gate, show one copy of the warning text between them. */
	private boolean sharedText;

	public EntranceDefinition(EntranceWarningMode overlayType, List<Integer> chunkIds, EntranceTargetType objectType,
		int... entranceIds)
	{
		this.overlayType = overlayType;
		this.chunkIds = chunkIds;
		this.objectType = objectType;
		this.entranceIds = entranceIds;
	}

	private EntranceDefinition(EntranceTargetType objectType, int... entranceIds)
	{
		this.objectType = objectType;
		this.entranceIds = entranceIds;
	}

	/** A game, wall or decorative object entrance, deprioritized and highlighted unless told otherwise. */
	public static EntranceDefinition object(int... objectIds)
	{
		return new EntranceDefinition(EntranceTargetType.GAME_OBJECT, objectIds);
	}

	public static EntranceDefinition npc(int... npcIds)
	{
		return new EntranceDefinition(EntranceTargetType.NPC, npcIds);
	}

	/** An entrance whose IDs may be objects or NPCs, such as one that changes form. */
	public static EntranceDefinition objectOrNpc(int... ids)
	{
		return new EntranceDefinition(EntranceTargetType.ANY, ids);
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
		this.overlayType = EntranceWarningMode.PRIORITIZED_WITH_HIGHLIGHT;
		return this;
	}

	/** The regions around the entrance, outside the encounter's own, that the player is warned in. */
	public EntranceDefinition regions(int... regionIds)
	{
		this.regionIds = regionIds;
		return this;
	}

	/**
	 * Only these chunks of the entrance's regions warn. Not to be confused with {@link #chunks},
	 * which says where the entrance itself must be.
	 */
	public EntranceDefinition warnChunks(Integer... chunkIds)
	{
		this.warnChunkIds = List.of(chunkIds);
		return this;
	}

	/** The maximum crystal setting in seconds to warn above, until the player chooses their own. Every table entrance sets one. */
	public EntranceDefinition defaultWarnThreshold(int seconds)
	{
		this.defaultWarnThreshold = seconds;
		return this;
	}

	/** Being in the entrance's regions is safe: only the entrance itself is warned about there. */
	public EntranceDefinition safe()
	{
		this.safe = true;
		return this;
	}

	/** The entrance itself only counts in these chunks, rather than anywhere in its regions. */
	public EntranceDefinition chunks(Integer... chunkIds)
	{
		this.chunkIds = List.of(chunkIds);
		return this;
	}

	/** The player is already inside once they are on this side of the entrance. */
	public EntranceDefinition insideWhen(EntranceDirection direction)
	{
		this.entranceDirection = direction;
		return this;
	}

	public EntranceDefinition onPlane(EntrancePlane plane)
	{
		this.planeLevel = plane;
		return this;
	}

	public EntranceDefinition crystalDisabled()
	{
		this.escapeCrystalDisabled = true;
		return this;
	}

	public EntranceDefinition logoutBug()
	{
		this.logoutBugPossible = true;
		return this;
	}

	public EntranceDefinition closest()
	{
		this.closest = true;
		return this;
	}

	public EntranceDefinition instancedBoss()
	{
		this.bossInstanced = true;
		return this;
	}

	/** These IDs, or all of the entrance's IDs when none are given, respawn in place. */
	public EntranceDefinition respawnsInPlace(int... ids)
	{
		this.respawnIds = idsOrAll(ids);
		return this;
	}

	/** Each copy of these NPC IDs, or all of them, is removed when one despawns. */
	public EntranceDefinition clearedOnDespawn(int... ids)
	{
		this.despawnClearIds = idsOrAll(ids);
		return this;
	}

	/** These NPC IDs, or all of them, are checked again once a region finishes loading. */
	public EntranceDefinition recheckAfterLoad(int... ids)
	{
		this.recheckIds = idsOrAll(ids);
		return this;
	}

	/** These IDs, or all of them, stop counting once their NPC changes into something else. */
	public EntranceDefinition goneWhenChanged(int... ids)
	{
		this.goneWhenChangedIds = idsOrAll(ids);
		return this;
	}

	/** Seen from a neighbouring region, it still belongs to and is warned about from its own regions. */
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

	private Set<Integer> idsOrAll(int[] ids)
	{
		return Arrays.stream(ids.length == 0 ? entranceIds : ids).boxed().collect(Collectors.toUnmodifiableSet());
	}

	/** Only counts while this varbit has this value. Several calls must all match. */
	public EntranceDefinition whenVarbit(int varbitId, int value)
	{
		if (varbitConstraints == null) varbitConstraints = new HashMap<>();
		varbitConstraints.put(varbitId, current -> current == value);
		return this;
	}

	public Set<Integer> getConstraintVarbitIds()
	{
		return varbitConstraints == null ? Collections.emptySet() : varbitConstraints.keySet();
	}
}
