package com.escapecrystalnotify.util;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import net.runelite.api.Client;

/** Reads varbits and checks them against constraints, such as the ones an entrance definition depends on. */
public final class VarbitConstraints
{
	private VarbitConstraints() {}

	public static boolean matches(Client client, Map<Integer, IntPredicate> constraints)
	{
		if (constraints == null) return true;

		for (Map.Entry<Integer, IntPredicate> entry : constraints.entrySet())
		{
			if (!entry.getValue().test(client.getVarbitValue(entry.getKey()))) return false;
		}

		return true;
	}

	public static Map<Integer, Integer> currentValues(Client client, Set<Integer> varbits)
	{
		Map<Integer, Integer> current = new HashMap<>();

		if (varbits == null) return current;

		for (Integer key : varbits)
		{
			current.put(key, client.getVarbitValue(key));
		}

		return current;
	}
}
