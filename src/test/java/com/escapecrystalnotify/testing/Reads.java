package com.escapecrystalnotify.testing;

import com.escapecrystalnotify.location.areas.LiveReads;
import java.util.function.IntPredicate;

/** {@link LiveReads} for tests of the item rules: every varbit reads 0. */
public final class Reads
{
	private Reads()
	{
	}

	/** Carries the items {@code carries} accepts. */
	public static LiveReads carrying(IntPredicate carries)
	{
		return new LiveReads()
		{
			@Override
			public int varbit(int varbitId)
			{
				return 0;
			}

			@Override
			public boolean carries(int itemId)
			{
				return carries.test(itemId);
			}
		};
	}
}
