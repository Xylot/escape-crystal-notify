package com.escapecrystalnotify.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Adding to the lists the area table is written with, so a rule can be given in several calls, each adding to
 * the ones before rather than replacing them.
 */
public final class Lists
{
	private Lists() {}

	/** The first IDs, then the second. */
	public static int[] append(int[] first, int... second)
	{
		return IntStream.concat(Arrays.stream(first), Arrays.stream(second)).toArray();
	}

	/** The list with these IDs added, or a new list of them when there is none yet. */
	public static List<Integer> append(List<Integer> first, Integer... second)
	{
		List<Integer> all = first == null ? new ArrayList<>() : new ArrayList<>(first);
		all.addAll(Arrays.asList(second));
		return List.copyOf(all);
	}

	/** The set with these IDs added. */
	public static Set<Integer> append(Set<Integer> first, Set<Integer> second)
	{
		Set<Integer> all = new HashSet<>(first);
		all.addAll(second);
		return Set.copyOf(all);
	}
}
