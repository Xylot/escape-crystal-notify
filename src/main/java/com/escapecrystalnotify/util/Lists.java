package com.escapecrystalnotify.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Adding to the lists the area table is written with, so a rule can be given in several calls, each adding to
 * the ones before rather than replacing them.
 */
public final class Lists
{
	private Lists() {}

	public static int[] append(int[] first, int... second)
	{
		int[] all = Arrays.copyOf(first, first.length + second.length);
		System.arraycopy(second, 0, all, first.length, second.length);
		return all;
	}

	public static List<Integer> append(List<Integer> first, Integer... second)
	{
		List<Integer> all = first == null ? new ArrayList<>() : new ArrayList<>(first);
		all.addAll(Arrays.asList(second));
		return List.copyOf(all);
	}

	public static Set<Integer> append(Set<Integer> first, Set<Integer> second)
	{
		Set<Integer> all = new HashSet<>(first);
		all.addAll(second);
		return Set.copyOf(all);
	}
}
