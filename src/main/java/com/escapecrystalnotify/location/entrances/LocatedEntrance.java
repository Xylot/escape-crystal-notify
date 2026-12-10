package com.escapecrystalnotify.location.entrances;

import com.escapecrystalnotify.util.Chunks;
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
		return hasMoved(this.target.getWorldLocation());
	}

	public boolean hasMoved(WorldPoint targetLocation)
	{
		return Chunks.id(targetLocation) != Chunks.id(initialWorldPoint);
	}

	public boolean hasChangedTargetId()
	{
		return this.target.getId() != this.initialTargetId;
	}

	/** True when the entrance has no chunk rule, or is in one of its chunks. */
	public boolean isEntranceInValidChunk()
	{
		return isEntranceInValidChunk(this.target.getWorldLocation());
	}

	public boolean isEntranceInValidChunk(WorldPoint targetLocation)
	{
		return !this.definition.hasFoundInChunkRule() || this.definition.isFoundInChunk(Chunks.id(targetLocation));
	}

	public boolean isPlayerPastEntrance(WorldPoint playerWorldPoint)
	{
		EntranceDirection direction = this.definition.getEntranceDirection();
		return direction != null && direction.isPast(this.target.getWorldLocation(), playerWorldPoint);
	}

	public boolean isPlayerPastEntrance(WorldPoint targetLocation, WorldPoint playerWorldPoint)
	{
		EntranceDirection direction = this.definition.getEntranceDirection();
		return direction != null && direction.isPast(targetLocation, playerWorldPoint);
	}
}
