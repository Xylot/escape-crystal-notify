package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.account.HardcoreType;
import java.util.Set;
import lombok.Value;
import net.runelite.api.Quest;

/**
 * Which areas the settings select for one account: the area types switched on, whether every teleport-disabled
 * area is selected too, the account type, whose deaths decide which areas are dangerous, and the completed quests,
 * which remove their areas. {@link AreaIndex} works out the selected regions from it.
 */
@Value
public class AreaSelection
{
	Set<AreaType> types;
	/** True to select every area marked teleportDisabled(), whatever its type. */
	boolean teleportDisabled;
	HardcoreType accountType;
	Set<Quest> completedQuests;

	public AreaSelection(Set<AreaType> types, boolean teleportDisabled, HardcoreType accountType, Set<Quest> completedQuests)
	{
		this.types = Set.copyOf(types);
		this.teleportDisabled = teleportDisabled;
		this.accountType = accountType;
		this.completedQuests = Set.copyOf(completedQuests);
	}

	/**
	 * True when the area is still considered, a death there costs this account type its status, and it is of a
	 * selected type or, with {@link #teleportDisabled} on, marked teleportDisabled().
	 */
	public boolean includes(AreaDefinition area)
	{
		return area.isConsidered(completedQuests) && area.getDeathType().countsFor(accountType)
			&& (types.contains(area.getType()) || teleportDisabled && area.isTeleportDisabled());
	}
}
