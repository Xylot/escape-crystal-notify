package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.differential.FakeGame;
import java.util.EnumSet;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.VarbitID;

/** Account types as the game reports them: the account type varbit, or a Hardcore Main world. */
public enum Account
{
	REGULAR("main", 0, false),
	IRONMAN("iron", 1, false),
	GROUP_IRONMAN("GIM", 4, false),
	HARDCORE("HC", 3, false),
	GROUP_HARDCORE("HCGIM", 5, false),
	HARDCORE_MAIN("HC main", 0, true);

	/** Which rules apply: an account's deaths cost it nothing, cost a hardcore, or cost a group hardcore. */
	public enum Group { NOT_HARDCORE, HARDCORE, GROUP_HARDCORE }

	final String label;
	private final int varbit;
	private final boolean hardcoreWorld;

	Account(String label, int varbit, boolean hardcoreWorld)
	{
		this.label = label;
		this.varbit = varbit;
		this.hardcoreWorld = hardcoreWorld;
	}

	public Group group()
	{
		switch (this)
		{
			case HARDCORE: return Group.HARDCORE;
			case GROUP_HARDCORE:
			case HARDCORE_MAIN: return Group.GROUP_HARDCORE;
			default: return Group.NOT_HARDCORE;
		}
	}

	public boolean isHardcore()
	{
		return group() != Group.NOT_HARDCORE;
	}

	void applyTo(FakeGame game)
	{
		game.setVarbit(VarbitID.IRONMAN, varbit);
		game.setWorldTypes(hardcoreWorld ? EnumSet.of(WorldType.MEMBERS, WorldType.HARDCORE_MAIN) : EnumSet.of(WorldType.MEMBERS));
	}
}
