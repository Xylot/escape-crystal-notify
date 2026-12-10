package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.util.Lists;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The rules on where and when something applies, beyond its regions and chunks: the regions the player must be in,
 * the floor in each region, the floors of the scene, varbit values and items the player carries. Areas and entrances are written
 * with the same rules and check them the same way, with {@link #holdAt}. Built with a {@link Builder}; every rule left out allows anything.
 */
public final class PlaceConditions
{
	/** No rules: holds everywhere. */
	public static final PlaceConditions NONE = new Builder().build(null);

	/** The regions the player must be in, or null for any. */
	private final Set<Integer> regions;
	/** The floor the player must be on in each region with a floor rule. */
	private final Map<Integer, Integer> planeByRegion;
	/** The floor the player must be on in every other region, or null for any. */
	private final Integer plane;
	/** The floors of the scene where the rules hold, or null for all. */
	private final Set<Integer> instancePlanes;
	/** The value each varbit must have. */
	private final Map<Integer, Integer> varbits;
	/** The items the player must carry, in their inventory or worn. */
	private final Set<Integer> carriedItems;

	private PlaceConditions(Set<Integer> regions, Map<Integer, Integer> planeByRegion, Integer plane, Set<Integer> instancePlanes,
		Map<Integer, Integer> varbits, Set<Integer> carriedItems)
	{
		this.regions = regions;
		this.planeByRegion = planeByRegion;
		this.plane = plane;
		this.instancePlanes = instancePlanes;
		this.varbits = varbits;
		this.carriedItems = carriedItems;
	}

	/** True when every rule holds at this place, with varbits and carried items read from {@code reads}. */
	public boolean holdAt(Place place, LiveReads reads)
	{
		if (this == NONE) return true;
		if (regions != null && !regions.contains(place.getRegionId())) return false;
		if (instancePlanes != null && !instancePlanes.contains(place.getInstancePlane())) return false;
		Integer required = planeByRegion.isEmpty() ? plane : planeByRegion.getOrDefault(place.getRegionId(), plane);
		if (required != null && required != place.getPlane()) return false;
		for (Map.Entry<Integer, Integer> varbit : varbits.entrySet())
		{
			if (reads.varbit(varbit.getKey()) != varbit.getValue()) return false;
		}
		for (int itemId : carriedItems)
		{
			if (!reads.carries(itemId)) return false;
		}
		return true;
	}

	public Set<Integer> getRegions()
	{
		return regions;
	}

	public Map<Integer, Integer> getPlaneByRegion()
	{
		return planeByRegion;
	}

	public Integer getPlane()
	{
		return plane;
	}

	public Set<Integer> getInstancePlanes()
	{
		return instancePlanes;
	}

	public Map<Integer, Integer> getVarbits()
	{
		return varbits;
	}

	public Set<Integer> getCarriedItems()
	{
		return carriedItems;
	}

	/** Collects the rules while an area or entrance is written. Each call adds to the earlier ones. */
	public static final class Builder
	{
		private int[] regions;
		private final List<int[]> planeRules = new ArrayList<>();
		private int[] instancePlanes;
		private final Map<Integer, Integer> varbits = new HashMap<>();
		private final Set<Integer> carriedItems = new HashSet<>();

		/** The rules only hold while the player is in one of these regions. Several calls widen the set. */
		public void onlyInRegions(int... regionIds)
		{
			regions = regions == null ? regionIds : Lists.append(regions, regionIds);
		}

		/** The player must be on this floor in these regions or, when none are given, in all of them. */
		public void onPlane(int plane, int... regionIds)
		{
			int[] rule = new int[regionIds.length + 1];
			rule[0] = plane;
			System.arraycopy(regionIds, 0, rule, 1, regionIds.length);
			planeRules.add(rule);
		}

		/** The rules only hold on these floors of the scene. */
		public void onInstancePlanes(int... planes)
		{
			instancePlanes = instancePlanes == null ? planes : Lists.append(instancePlanes, planes);
		}

		/** The rules only hold while this varbit has this value. */
		public void whenVarbit(int varbitId, int value)
		{
			varbits.put(varbitId, value);
		}

		/** The rules only hold while the player has this item in their inventory or worn equipment. */
		public void whenCarrying(int itemId)
		{
			carriedItems.add(itemId);
		}

		/**
		 * The finished rules. A floor rule given without regions covers {@code wholeRegionIds}, the regions of
		 * whatever it is written on, or every region when that is null.
		 */
		public PlaceConditions build(int[] wholeRegionIds)
		{
			Map<Integer, Integer> byRegion = new HashMap<>();
			Integer everywhere = null;
			for (int[] rule : planeRules)
			{
				int[] regions = Arrays.copyOfRange(rule, 1, rule.length);
				if (regions.length == 0 && wholeRegionIds == null) everywhere = rule[0];
				for (int regionId : regions.length > 0 ? regions : wholeRegionIds != null ? wholeRegionIds : new int[0])
				{
					byRegion.put(regionId, rule[0]);
				}
			}
			Set<Integer> planes = instancePlanes == null ? null
				: Arrays.stream(instancePlanes).boxed().collect(Collectors.toUnmodifiableSet());
			Set<Integer> regionSet = regions == null ? null
				: Arrays.stream(regions).boxed().collect(Collectors.toUnmodifiableSet());
			return new PlaceConditions(regionSet, Map.copyOf(byRegion), everywhere, planes, Map.copyOf(varbits),
				Set.copyOf(carriedItems));
		}
	}
}
