package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.util.IdParser;
import com.escapecrystalnotify.util.Ticks;
import java.time.Duration;
import java.util.Collections;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;
import lombok.Getter;

/**
 * Everything that only works in a RuneLite developer build: the debug switch, the testing overrides and the
 * debug entrances. Outside developer mode every override is absent and there are no debug entrances, so the
 * rest of the plugin never checks for developer mode itself.
 */
@Singleton
public class DebugMode
{
	@Inject
	private EscapeCrystalNotifyConfig config;

	@Inject
	@Named("developerMode")
	@Getter
	private boolean developerMode;

	/** Object and NPC IDs highlighted as entrances wherever they appear; rebuilt by {@link #refresh}. */
	@Getter
	private Set<Integer> debugGameObjectEntranceIds = Set.of();
	@Getter
	private Set<Integer> debugNpcEntranceIds = Set.of();

	public boolean isEnabled()
	{
		return developerMode && config.enableDebugMode();
	}

	/** Reads the debug entrance IDs from the settings. Called when the plugin starts and its settings change. */
	public void refresh()
	{
		this.debugGameObjectEntranceIds = developerMode
			? Collections.unmodifiableSet(IdParser.parseIds(config.debugEntranceObjects())) : Set.of();
		this.debugNpcEntranceIds = developerMode
			? Collections.unmodifiableSet(IdParser.parseIds(config.debugEntranceNpcs())) : Set.of();
	}

	/** True when this object or NPC ID is a debug entrance. */
	public boolean isDebugEntrance(int id, boolean npc)
	{
		return (npc ? debugNpcEntranceIds : debugGameObjectEntranceIds).contains(id);
	}

	/** The account type to use instead of the real one, or null. */
	public HardcoreType accountTypeOverride()
	{
		return developerMode ? config.testingAccountTypeOverride().getAccountType() : null;
	}

	/** Whether to treat the Western elite diary as completed, or null to read it. */
	public Boolean diaryCompletedOverride()
	{
		return developerMode ? config.testingZulrahDiaryOverride().getDiaryCompleted() : null;
	}

	/** Whether to treat the Zulrah revive as used, or null to read it. */
	public Boolean zulrahReviveUsedOverride()
	{
		return developerMode ? config.testingZulrahDiaryOverride().getReviveUsed() : null;
	}

	/** How long to treat this login as having lasted, or null to measure it. */
	public Duration timeSinceLoginOverride()
	{
		return developerMode && config.ticksSinceLoginOverride() >= 0 ? Ticks.toDuration(config.ticksSinceLoginOverride()) : null;
	}
}
