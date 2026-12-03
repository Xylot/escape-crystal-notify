package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;

/**
 * When an area's regions, its entrance's included, count as safe although the settings select them: while every
 * varbit has its value, and only with the area's setting on, if it has one. A debug override can stand in for
 * the varbits in a developer build. Written with {@link AreaBuilder#safeWhileVarbits} and
 * {@link AreaBuilder#onlyWithSetting}; read live, so the region sets never change outside a refresh.
 */
public final class AreaSafeRule
{
	private final Map<Integer, Integer> varbits;
	private Predicate<EscapeCrystalNotifyConfig> setting = config -> true;
	private Function<EscapeCrystalNotifyConfig, Boolean> debugOverride = config -> null;

	AreaSafeRule(Map<Integer, Integer> varbits)
	{
		if (varbits.isEmpty()) throw new IllegalArgumentException("A safe rule needs at least one varbit");
		this.varbits = Map.copyOf(varbits);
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
