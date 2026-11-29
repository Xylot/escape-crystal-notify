package com.escapecrystalnotify.debug;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;
import lombok.Getter;

/** Debug features only run in a RuneLite developer build. */
@Singleton
public class DebugMode
{
	@Inject
	private EscapeCrystalNotifyConfig config;

	@Inject
	@Named("developerMode")
	@Getter
	private boolean developerMode;

	public boolean isEnabled()
	{
		return developerMode && config.enableDebugMode();
	}
}
