package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaDeathType;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.util.Chunks;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/**
 * The hand-written descriptions in {@link Places} still match the area table: the expected results are worked out
 * from them, so one gone stale would make the matrix test the wrong thing. A deliberate table change fails here
 * first; update the place to match and check what the matrix then expects.
 */
public class PlacesTest
{
	@Test
	public void eachPlaceIsInOnlyTheAreaItDescribes()
	{
		for (Place place : Places.ALL)
		{
			List<String> covering = AreaTable.supported().getDefinitions().stream()
				.filter(area -> area.partAt(where(place), id -> 0) != null)
				.map(AreaDefinition::getName).collect(Collectors.toList());
			assertEquals(place.name, place.area == null ? List.of() : List.of(place.area.name), covering);
		}
	}

	@Test
	public void eachPlaceDescribesItsAreasRules()
	{
		for (Place place : Places.ALL)
		{
			if (place.area == null) continue;
			Place.Area facts = place.area;
			AreaDefinition area = AreaTable.supported().getDefinitions().stream()
				.filter(each -> each.getName().equals(facts.name)).findFirst().orElse(null);
			assertNotNull(facts.name, area);
			assertEquals(facts.name + " type", facts.type, area.getType());
			assertEquals(facts.name + " group hardcore only", facts.groupHardcoreOnly,
				area.getDeathType() == AreaDeathType.GROUP_HARDCORE_ONLY);
			assertEquals(facts.name + " teleport disabled", facts.teleportDisabled, area.isTeleportDisabled());
			assertEquals(facts.name + " quest", facts.quest, area.getUntilQuest());
			assertEquals(facts.name + " safe rule", facts.safe != Place.SafeRule.NONE, area.getSafeRule() != null);
			if (facts.onlyInInstance) assertEquals(facts.name + " entrance", facts.hasEntrance, area.getEntrance() != null);
			assertEquals(facts.name + " only in an instance", facts.onlyInInstance, area.isOnlyInInstance());
			assertEquals(facts.name + " part", place.entrancePart ? AreaDefinition.Part.ENTRANCE : AreaDefinition.Part.OWN,
				area.partAt(where(place), id -> 0));
			if (place.entrancePart)
			{
				assertEquals(facts.name + " only its entrance warns", facts.onlyEntranceWarns, area.getEntrance().isOnlyEntranceWarns());
			}
		}
	}

	private static com.escapecrystalnotify.location.areas.Place where(Place place)
	{
		return new com.escapecrystalnotify.location.areas.Place(place.regionId(), Chunks.id(place.point),
			place.point.getPlane(), place.point.getPlane(), place.instanced);
	}
}
