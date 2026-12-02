package com.escapecrystalnotify.location.entrances.thresholds.ui;

import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.entrances.thresholds.WarningThresholds;
import java.util.function.Predicate;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.game.chatbox.ChatboxPanelManager;

/** The chatbox prompt opened by the "Set crystal maximum" menu option. */
@Singleton
public class WarningThresholdInput
{
	@Inject
	private ChatboxPanelManager chatboxPanelManager;
	@Inject
	private WarningThresholds thresholds;

	public void openThresholdInput(AreaDefinition encounter)
	{
		Object editedProfile = thresholds.profile();
		chatboxPanelManager.openTextInput(encounter.getName() + ": maximum crystal setting (whole seconds, at least "
				+ WarningThresholds.MIN_SECONDS + ")")
			.value(Integer.toString(thresholds.get(encounter)))
			.onDone((Predicate<String>) text -> saveThresholdInput(encounter, text, editedProfile)).build();
	}

	/** Saves to the profile that was active when the prompt opened. Returns false to keep the prompt open. */
	public boolean saveThresholdInput(AreaDefinition encounter, String text, Object editedProfile)
	{
		try
		{
			thresholds.set(encounter, WarningThresholds.parseSeconds(text), editedProfile);
			return true;
		}
		catch (NumberFormatException e)
		{
			return false; // Keep the input open so invalid values can be corrected.
		}
	}
}
