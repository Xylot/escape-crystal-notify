package com.escapecrystalnotify.scenario;

/** The notifications the plugin sends about the crystal, by the message it sends. */
public enum Notice
{
	MISSING("missing", "You are missing an escape crystal!"),
	INACTIVE("inactive", "Your escape crystal is inactive!"),
	LEFT_CLICK("left-click", "Your escape crystal is not set to left click teleport!");

	final String label;
	final String message;

	Notice(String label, String message)
	{
		this.label = label;
		this.message = message;
	}

	/** The notice with this message, or null for any other notification. */
	static Notice of(String message)
	{
		for (Notice notice : values()) if (notice.message.equals(message)) return notice;
		return null;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
