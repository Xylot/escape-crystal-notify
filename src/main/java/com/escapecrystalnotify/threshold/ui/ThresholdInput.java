package com.escapecrystalnotify.threshold.ui;

import com.escapecrystalnotify.location.regions.NotifyRegion;
import com.escapecrystalnotify.threshold.Thresholds;
import java.util.function.Predicate;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.game.chatbox.ChatboxPanelManager;

/** The chatbox prompt opened by the "Set crystal maximum" menu option. */
@Singleton
public class ThresholdInput
{
	@Inject
	private ChatboxPanelManager chatboxPanelManager;
	@Inject
	private Thresholds thresholds;

	public void openThresholdInput(NotifyRegion encounter)
	{
		Object editedProfile = thresholds.profile();
		chatboxPanelManager.openTextInput(encounter.getRegionName() + ": maximum crystal setting (whole seconds, at least "
				+ Thresholds.MIN_SECONDS + ")")
			.value(Integer.toString(thresholds.get(encounter)))
			.onDone((Predicate<String>) text -> saveThresholdInput(encounter, text, editedProfile)).build();
	}

	/** Saves to the profile that was active when the prompt opened. Returns false to keep the prompt open. */
	public boolean saveThresholdInput(NotifyRegion encounter, String text, Object editedProfile)
	{
		try
		{
			thresholds.set(encounter, Thresholds.parseSeconds(text), editedProfile);
			return true;
		}
		catch (NumberFormatException e)
		{
			return false; // Keep the input open so invalid values can be corrected.
		}
	}
}
