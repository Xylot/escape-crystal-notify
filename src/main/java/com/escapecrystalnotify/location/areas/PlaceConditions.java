package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.util.Lists;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.stream.Collectors;

/**
 * The rules on where and when something applies, beyond its regions and chunks: the floor in each region, the
 * floors of the scene, and varbit values. Areas and entrances are written with the same rules and check them the
 * same way, with {@link #holdAt}. Built with a {@link Builder}; every rule left out allows anything.
 */
public final class PlaceConditions
{
	/** No rules: holds everywhere. */
	public static final PlaceConditions NONE = new Builder().build(null);

	/** The floor the player must be on in each region with a floor rule. */
	private final Map<Integer, Integer> planeByRegion;
	/** The floor the player must be on in every other region, or null for any. */
	private final Integer plane;
	/** The floors of the scene where the rules hold, or null for all. */
	private final Set<Integer> instancePlanes;
	/** The value each varbit must have. */
	private final Map<Integer, Integer> varbits;

	private PlaceConditions(Map<Integer, Integer> planeByRegion, Integer plane, Set<Integer> instancePlanes, Map<Integer, Integer> varbits)
	{
		this.planeByRegion = planeByRegion;
		this.plane = plane;
		this.instancePlanes = instancePlanes;
		this.varbits = varbits;
	}

	/** True when every rule holds at this place, with varbits read from {@code varbitValue}. */
	public boolean holdAt(Place place, IntUnaryOperator varbitValue)
	{
		if (instancePlanes != null && !instancePlanes.contains(place.getInstancePlane())) return false;
		Integer required = planeByRegion.getOrDefault(place.getRegionId(), plane);
		if (required != null && required != place.getPlane()) return false;
		for (Map.Entry<Integer, Integer> varbit : varbits.entrySet())
		{
			if (varbitValue.applyAsInt(varbit.getKey()) != varbit.getValue()) return false;
		}
		return true;
	}

	/** The floor rules given for particular regions. */
	public Map<Integer, Integer> getPlaneByRegion()
	{
		return planeByRegion;
	}

	/** The floor rule for every region without its own, or null for none. */
	public Integer getPlane()
	{
		return plane;
	}

	/** The floors of the scene where the rules hold, or null for all. */
	public Set<Integer> getInstancePlanes()
	{
		return instancePlanes;
	}

	/** The varbits read, and the value each must have. */
	public Map<Integer, Integer> getVarbits()
	{
		return varbits;
	}

	/** Collects the rules while an area or entrance is written. Each call adds to the earlier ones. */
	public static final class Builder
	{
		private final List<int[]> planeRules = new ArrayList<>();
		private int[] instancePlanes;
		private final Map<Integer, Integer> varbits = new HashMap<>();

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
			return new PlaceConditions(Map.copyOf(byRegion), everywhere, planes, Map.copyOf(varbits));
		}
	}
}
