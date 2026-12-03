package com.escapecrystalnotify.limits.ui;

import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import java.util.function.Predicate;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.game.chatbox.ChatboxPanelManager;

/** The chatbox prompt opened by the "Set crystal maximum" menu option. */
@Singleton
public class CrystalLimitInput
{
	@Inject
	private ChatboxPanelManager chatboxPanelManager;
	@Inject
	private CrystalLimits limits;

	public void openLimitInput(AreaDefinition encounter)
	{
		Object editedProfile = limits.profile();
		chatboxPanelManager.openTextInput(encounter.getName() + ": maximum crystal setting (whole seconds, at least "
				+ CrystalLimits.MIN_SECONDS + ")")
			.value(Integer.toString(limits.get(encounter)))
			.onDone((Predicate<String>) text -> saveLimitInput(encounter, text, editedProfile)).build();
	}

	/** Saves to the profile that was active when the prompt opened. Returns false to keep the prompt open. */
	public boolean saveLimitInput(AreaDefinition encounter, String text, Object editedProfile)
	{
		try
		{
			limits.set(encounter, CrystalLimits.parseSeconds(text), editedProfile);
			return true;
		}
		catch (NumberFormatException e)
		{
			return false; // Keep the input open so invalid values can be corrected.
		}
	}
}
