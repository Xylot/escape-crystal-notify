package com.escapecrystalnotify.location.areas;

/**
 * What one area, or every area together, says about a place. When several areas apply, the strongest wins:
 * {@link #DANGEROUS}, then {@link #SAFE}, then {@link #ENTRANCE}.
 */
public enum AreaResult
{
	/** No area applies. */
	NONE,
	/** Only the entrance warns here, as in a lobby or outside an instanced boss's instance. */
	ENTRANCE,
	/** Safe, unless another area makes it dangerous. */
	SAFE,
	/** Being here warns. */
	DANGEROUS;

	/** The stronger of the two. */
	public AreaResult and(AreaResult other)
	{
		return other.compareTo(this) > 0 ? other : this;
	}
}
