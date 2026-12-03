package com.escapecrystalnotify.location.entrances;

/** What an entrance's IDs are: matching the {@link EntranceDefinition} factories of the same names. */
public enum EntranceKind
{
	/** A game, wall or decorative object. */
	OBJECT,
	NPC,
	/** IDs that may be objects or NPCs, such as an entrance that changes form. */
	OBJECT_OR_NPC,
}
