package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.account.HardcoreType;
import com.escapecrystalnotify.scenario.simulation.FakeGame;
import java.util.EnumSet;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.VarbitID;

/** Account types as the game reports them: the account type varbit, or a Hardcore Main world. */
public enum Account
{
	REGULAR("main", 0, false),
	IRONMAN("iron", 1, false),
	ULTIMATE_IRONMAN("UIM", 2, false),
	HARDCORE("HC", 3, false),
	GROUP_IRONMAN("GIM", 4, false),
	GROUP_HARDCORE("HCGIM", 5, false),
	UNRANKED_GROUP_IRONMAN("unranked GIM", 6, false),
	HARDCORE_MAIN("HC main", 0, true);

	final String label;
	private final int varbit;
	private final boolean hardcoreWorld;

	Account(String label, int varbit, boolean hardcoreWorld)
	{
		this.label = label;
		this.varbit = varbit;
		this.hardcoreWorld = hardcoreWorld;
	}

	/** The type the plugin should read this account as, written out here rather than taken from the plugin. */
	public HardcoreType type()
	{
		switch (this)
		{
			case HARDCORE: return HardcoreType.STANDARD_HARDCORE;
			case GROUP_HARDCORE: return HardcoreType.GROUP_HARDCORE;
			case HARDCORE_MAIN: return HardcoreType.HARDCORE_MAIN;
			default: return HardcoreType.NON_HARDCORE;
		}
	}

	public boolean isHardcore()
	{
		return type() != HardcoreType.NON_HARDCORE;
	}

	/** True when a death in a group-hardcore-only area, such as the Fight Caves, costs this account its status. */
	public boolean atRiskInGroupHardcoreAreas()
	{
		return type() == HardcoreType.GROUP_HARDCORE || type() == HardcoreType.HARDCORE_MAIN;
	}

	/** One account of each type the plugin tells apart, for the tests where the varbit no longer matters. */
	public static Account of(HardcoreType type)
	{
		switch (type)
		{
			case STANDARD_HARDCORE: return HARDCORE;
			case GROUP_HARDCORE: return GROUP_HARDCORE;
			case HARDCORE_MAIN: return HARDCORE_MAIN;
			default: return REGULAR;
		}
	}

	void applyTo(FakeGame game)
	{
		game.setVarbit(VarbitID.IRONMAN, varbit);
		game.setWorldTypes(hardcoreWorld ? EnumSet.of(WorldType.MEMBERS, WorldType.HARDCORE_MAIN) : EnumSet.of(WorldType.MEMBERS));
	}

	@Override
	public String toString()
	{
		return label;
	}
}
