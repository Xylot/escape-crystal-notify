package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.account.HardcoreType;
import java.util.Set;
import lombok.Value;
import net.runelite.api.Quest;

/**
 * Which areas the settings select for one account: the area types switched on, whether every teleport-disabled
 * area is selected too, the account type, whose deaths decide which areas are dangerous, the completed quests,
 * which remove their areas, and whether areas only dangerous to group hardcore accounts count as safe for others.
 */
@Value
public class AreaSelection
{
	Set<AreaType> types;
	/** True to select every area marked teleportDisabled(), whatever its type. */
	boolean teleportDisabled;
	HardcoreType accountType;
	Set<Quest> completedQuests;
	/** True when a group-hardcore-only area counts as safe for an account its deaths do not cost. */
	boolean safeForRegularHardcore;

	public AreaSelection(Set<AreaType> types, boolean teleportDisabled, HardcoreType accountType, Set<Quest> completedQuests,
		boolean safeForRegularHardcore)
	{
		this.types = Set.copyOf(types);
		this.teleportDisabled = teleportDisabled;
		this.accountType = accountType;
		this.completedQuests = Set.copyOf(completedQuests);
		this.safeForRegularHardcore = safeForRegularHardcore;
	}

	/** With {@code safeForRegularHardcore} false: group-hardcore-only areas are never safe for other accounts. */
	public AreaSelection(Set<AreaType> types, boolean teleportDisabled, HardcoreType accountType, Set<Quest> completedQuests)
	{
		this(types, teleportDisabled, accountType, completedQuests, false);
	}

	/** True while the area is considered at all: its quest, if it has one, is not completed. */
	public boolean considers(AreaDefinition area)
	{
		return area.isConsidered(completedQuests);
	}

	/**
	 * True when the area is still considered, a death there costs this account type its status, and it is of a
	 * selected type or, with {@link #teleportDisabled} on, marked teleportDisabled().
	 */
	public boolean includes(AreaDefinition area)
	{
		return considers(area) && area.getDeathType().countsFor(accountType) && selectsType(area);
	}

	/** True when the area's type is switched on or, with {@link #teleportDisabled} on, it is marked teleportDisabled(). */
	public boolean selectsType(AreaDefinition area)
	{
		return types.contains(area.getType()) || teleportDisabled && area.isTeleportDisabled();
	}
}
