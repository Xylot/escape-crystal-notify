package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.location.entrances.EntranceKind;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.runelite.api.coords.WorldPoint;

/** Every safeguarded boss in the area table, with where to stand and what to spawn to play its scenarios. */
public final class Bosses
{
	/** One safeguarded boss. */
	public static final class Boss
	{
		/** As in its settings keys, such as "doom". */
		public final String key;
		/** As in "displayDoomFixInfo". */
		public final String name;
		/** A point in the encounter outside the lobby. */
		public final WorldPoint fight;
		public final int entranceId;
		public final boolean entranceIsNpc;
		/** Where the entrance stands, in the lobby. */
		public final WorldPoint entrance;
		public final List<Integer> floorBossNpcs;
		public final List<Integer> floorClearedObjects;

		Boss(SafeguardDefinition safeguard)
		{
			AreaDefinition area = safeguard.getArea();
			EntranceDefinition door = area.getEntrance();
			name = safeguard.getShortName();
			key = Character.toLowerCase(name.charAt(0)) + name.substring(1);
			fight = fightPoint(new TreeSet<>(area.getOwnRegionIdSet()), safeguard.getLobbyChunkIds());
			entranceId = door.getEntranceIds()[0];
			entranceIsNpc = door.getKind() == EntranceKind.NPC;
			entrance = chunkCentre(new TreeSet<>(door.getFoundInChunkIds()).first());
			floorBossNpcs = new ArrayList<>(new TreeSet<>(safeguard.getFloorBossNpcIds()));
			floorClearedObjects = new ArrayList<>(new TreeSet<>(safeguard.getFloorClearedObjectIds()));
		}

		@Override
		public String toString()
		{
			return name;
		}
	}

	public static final List<Boss> ALL;

	static
	{
		List<Boss> bosses = new ArrayList<>();
		for (SafeguardDefinition safeguard : SafeguardDefinition.all()) bosses.add(new Boss(safeguard));
		ALL = List.copyOf(bosses);
	}

	private Bosses()
	{
	}

	static WorldPoint chunkCentre(int chunk)
	{
		return new WorldPoint((chunk >> 11) * 8 + 4, (chunk & 0x7FF) * 8 + 4, 0);
	}

	/** The centre of the first encounter region not in the lobby, or of its first chunk that is not. */
	private static WorldPoint fightPoint(Set<Integer> regions, Set<Integer> lobby)
	{
		for (int region : regions)
		{
			WorldPoint centre = new WorldPoint((region >> 8) * 64 + 32, (region & 0xFF) * 64 + 32, 0);
			if (!lobby.contains(chunk(centre))) return centre;
			for (int x = 0; x < 8; x++)
			for (int y = 0; y < 8; y++)
			{
				WorldPoint point = new WorldPoint((region >> 8) * 64 + x * 8 + 4, (region & 0xFF) * 64 + y * 8 + 4, 0);
				if (!lobby.contains(chunk(point))) return point;
			}
		}
		throw new IllegalStateException("Every encounter region is lobby");
	}

	private static int chunk(WorldPoint point)
	{
		return ((point.getX() >> 3) << 11) | (point.getY() >> 3);
	}
}
