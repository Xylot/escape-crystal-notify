package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;

/**
 * When an area counts as safe instead of dangerous: always, or while every varbit has its value, and only with
 * the area's setting on, if it has one. A debug override can stand in for the varbits in a developer build.
 * Written with {@link AreaBuilder#safe}, {@link AreaBuilder#safeWhileVarbits} and {@link AreaBuilder#onlyWithSetting};
 * read live, each tick.
 */
public final class AreaSafeRule
{
	private Map<Integer, Integer> varbits = Map.of();
	private Predicate<EscapeCrystalNotifyConfig> setting = config -> true;
	private Function<EscapeCrystalNotifyConfig, Boolean> debugOverride = config -> null;

	AreaSafeRule() {}

	/** Adds these varbits to the ones that must all have their value. */
	void varbits(Map<Integer, Integer> varbits)
	{
		Map<Integer, Integer> all = new HashMap<>(this.varbits);
		all.putAll(varbits);
		this.varbits = Map.copyOf(all);
	}

	void setting(Predicate<EscapeCrystalNotifyConfig> setting, Function<EscapeCrystalNotifyConfig, Boolean> debugOverride)
	{
		this.setting = setting;
		this.debugOverride = debugOverride;
	}

	/** The varbits and the values that make the area safe. */
	public Map<Integer, Integer> getVarbits()
	{
		return varbits;
	}

	/**
	 * True while the area is safe: its setting is on, and either the debug override says so in a developer
	 * build or every varbit has its value.
	 */
	public boolean isSafe(EscapeCrystalNotifyConfig config, boolean developerMode, IntUnaryOperator varbitValue)
	{
		if (!setting.test(config)) return false;
		Boolean override = developerMode ? debugOverride.apply(config) : null;
		if (override != null) return override;
		for (Map.Entry<Integer, Integer> varbit : varbits.entrySet())
		{
			if (varbitValue.applyAsInt(varbit.getKey()) != varbit.getValue()) return false;
		}
		return true;
	}
}
