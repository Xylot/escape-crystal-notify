package com.escapecrystalnotify.location.entrances;

import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.entrances.EntranceDirection;
import com.escapecrystalnotify.util.Chunks;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.coords.WorldPoint;

/** An entrance definition matched to the object or NPC that spawned, with where and as what it first appeared. */
@Getter
@RequiredArgsConstructor
public class LocatedEntrance
{
	private final EntranceTarget target;
	private final EntranceDefinition definition;
	private final WorldPoint initialWorldPoint;
	private final int initialTargetId;


	public boolean hasMoved()
	{
		return Chunks.id(this.target.getWorldLocation()) != Chunks.id(initialWorldPoint);
	}

	public boolean hasChangedTargetId()
	{
		return this.target.getId() != this.initialTargetId;
	}

	/** True when the entrance has no chunk rule, or is in one of its chunks. */
	public boolean isEntranceInValidChunk()
	{
		List<Integer> chunks = this.definition.getFoundInChunkIds();
		return chunks == null || chunks.contains(Chunks.id(this.target.getWorldLocation()));
	}

	public boolean matchesPlayerPlane(int playerPlane)
	{
		Integer plane = this.definition.getPlane();
		return plane == null || plane == playerPlane;
	}

	public boolean isPlayerPastEntrance(WorldPoint playerWorldPoint)
	{
		EntranceDirection direction = this.definition.getEntranceDirection();
		return direction != null && direction.isPast(this.target.getWorldLocation(), playerWorldPoint);
	}
}
