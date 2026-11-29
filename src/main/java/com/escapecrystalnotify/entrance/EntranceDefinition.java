package com.escapecrystalnotify.entrance;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import lombok.Getter;

/**
 * An entrance the plugin warns about: which objects or NPCs it is, where they count, and how to warn.
 * The constructor takes what every entrance has; the {@code with} methods add the optional rules and
 * are only called while the region table is built.
 */
@Getter
public class EntranceDefinition
{
	private final EntranceWarningMode overlayType;
	/** The chunks the entrance must be in, or null to accept anywhere in its regions. */
	private final List<Integer> chunkIds;
	private final EntranceTargetType objectType;
	private final int[] entranceIds;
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

	public EntranceDefinition(EntranceWarningMode overlayType, List<Integer> chunkIds, EntranceTargetType objectType,
		int... entranceIds)
	{
		this.overlayType = overlayType;
		this.chunkIds = chunkIds;
		this.objectType = objectType;
		this.entranceIds = entranceIds;
	}

	/** An object or NPC ID added in the developer debug settings, highlighted wherever it appears. */
	public static EntranceDefinition debug(int entranceId)
	{
		EntranceDefinition definition = new EntranceDefinition(EntranceWarningMode.DEPRIORITIZED_WITH_HIGHLIGHT, null,
			EntranceTargetType.ANY, entranceId);
		definition.debug = true;
		return definition;
	}

	public EntranceDefinition withDirection(EntranceDirection direction)
	{
		this.entranceDirection = direction;
		return this;
	}

	public EntranceDefinition onPlane(EntrancePlane plane)
	{
		this.planeLevel = plane;
		return this;
	}

	public EntranceDefinition withCrystalDisabled()
	{
		this.escapeCrystalDisabled = true;
		return this;
	}

	public EntranceDefinition withLogoutBug()
	{
		this.logoutBugPossible = true;
		return this;
	}

	public EntranceDefinition withClosest()
	{
		this.closest = true;
		return this;
	}

	public EntranceDefinition withInstancedBoss()
	{
		this.bossInstanced = true;
		return this;
	}

	public EntranceDefinition withVarbitConstraints(List<Map<Integer, IntPredicate>> constraints)
	{
		Map<Integer, IntPredicate> combined = new HashMap<>();
		for (Map<Integer, IntPredicate> map : constraints)
		{
			combined.putAll(map);
		}
		this.varbitConstraints = combined;
		return this;
	}

	public Set<Integer> getConstraintVarbitIds()
	{
		return varbitConstraints == null ? Collections.emptySet() : varbitConstraints.keySet();
	}
}
