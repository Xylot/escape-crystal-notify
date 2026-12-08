package com.escapecrystalnotify.location.monitors;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.debug.DebugMode;
import com.escapecrystalnotify.location.AreaTable;
import com.escapecrystalnotify.location.areas.AreaSafeRule;
import com.escapecrystalnotify.location.areas.AreaSelection;
import com.escapecrystalnotify.location.areas.AreaType;
import com.escapecrystalnotify.location.areas.Place;
import com.escapecrystalnotify.location.areas.PlaceMatch;
import com.escapecrystalnotify.util.IdParser;
import java.util.EnumSet;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Quest;

/**
 * What the player has chosen to be warned about, for their account type: the {@link AreaSelection} worked out from
 * the settings, and the regions they include or exclude by ID. Rebuilt when the account type, its quests or the
 * settings change; read by the location monitor each tick.
 */
@Singleton
@Getter
public class SelectedRegions
{
	@Getter(lombok.AccessLevel.NONE)
	@Inject
	private AreaTable table;
	@Getter(lombok.AccessLevel.NONE)
	@Inject
	private EscapeCrystalNotifyConfig config;
	@Getter(lombok.AccessLevel.NONE)
	@Inject
	private Client client;
	@Getter(lombok.AccessLevel.NONE)
	@Inject
	private DebugMode debugMode;

	private AreaSelection selection = new AreaSelection(Set.of(), false, HardcoreType.NON_HARDCORE, Set.of());
	/** Regions the player always wants warned about. */
	private Set<Integer> includedRegionIds = Set.of();
	/** Regions the player never wants warned about: these are safe, whatever the table says. */
	private Set<Integer> excludedRegionIds = Set.of();

	/**
	 * Rebuilds the selection from the settings, the account type, whose deaths decide which areas are dangerous,
	 * and the account's completed quests, which remove their areas. Called when any of them changes.
	 */
	public void refresh(HardcoreType accountType, Set<Quest> completedQuests)
	{
		Set<AreaType> types = EnumSet.noneOf(AreaType.class);
		if (config.displayBosses()) types.add(AreaType.BOSS);
		if (config.displayRaids()) types.add(AreaType.RAID);
		if (config.displayDungeons()) types.add(AreaType.DUNGEON);
		if (config.displayMinigames()) types.add(AreaType.MINIGAME);
		if (config.displayAreas()) types.add(AreaType.AREA);
		this.selection = new AreaSelection(types, config.displayTeleportDisabled(), accountType, completedQuests,
			config.excludeSafeForRegularHardcoreRegions());
		this.includedRegionIds = Set.copyOf(IdParser.parseIds(config.includeRegionIds()));
		this.excludedRegionIds = Set.copyOf(IdParser.parseIds(config.excludeRegionIds()));
	}

	/** What the area table says about this place for the current selection, with safe rules read live. */
	public PlaceMatch match(Place place)
	{
		return table.getAreas().match(place, id -> client.getVarbitValue(id), selection, this::isSafeNow);
	}

	/** True while this safe rule makes its area safe. */
	public boolean isSafeNow(AreaSafeRule rule)
	{
		return rule.isSafe(config, debugMode.isDeveloperMode(), client::getVarbitValue);
	}
}
