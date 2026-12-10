package com.escapecrystalnotify.crystal.overlays;

import com.escapecrystalnotify.account.monitors.AccountMonitor;
import com.escapecrystalnotify.location.monitors.LocationMonitor;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;

/**
 * Where the crystal displays may draw. A display shows when its setting is on, the account passes the
 * "hardcore only" setting, and the player is in a warning region or the display is set to show everywhere.
 * Its {@link Category} decides whether "show everywhere" includes regions the settings mark safe.
 */
@Singleton
public class CrystalVisibility
{
	public enum Category
	{
		/** Hidden in safe regions, even when set to show everywhere. Every display except the inventory. */
		STANDARD,
		/** "Show everywhere" includes safe regions, so the crystal item always shows its state. The inventory. */
		ALWAYS_WHEN_EVERYWHERE
	}

	@Inject
	private Client client;
	@Inject
	private AccountMonitor account;
	@Inject
	private LocationMonitor location;

	/** True in a warning region, or anywhere this category allows when the display is set to show everywhere. */
	public boolean isInDisplayArea(Category category, boolean everywhere)
	{
		// Warning regions are never safe, so the safe check only matters for "show everywhere".
		if (location.getState().isInWarningRegion()) return true;
		return everywhere && (category == Category.ALWAYS_WHEN_EVERYWHERE || !location.getState().isInSafeRegion());
	}

	public boolean isShown(Category category, boolean enabled, boolean everywhere)
	{
		if (client != null)
		{
			GameState state = client.getGameState();
			if (state != null && state != GameState.LOGGED_IN && state != GameState.LOADING) return false;
		}
		return enabled && account.isAccountTypeEnabled() && isInDisplayArea(category, everywhere);
	}
}
