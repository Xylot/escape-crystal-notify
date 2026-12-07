package com.escapecrystalnotify.debug;

import java.awt.Color;
import lombok.Value;

/** One line of a debug section: a label with a value, or a line of text on its own. */
@Value
public class DebugLine
{
	public enum Kind
	{
		ROW,
		NOTE
	}

	/** Where the line is drawn. The overlay has room for less, so some lines exist in one form per view. */
	public enum Scope
	{
		BOTH,
		OVERLAY,
		PANEL
	}

	Kind kind;
	/** What the line belongs to within its section, such as one entrance, or null. Keeps change log keys apart. */
	String group;
	/** The row's label, or a note's whole text. */
	String label;
	/** The row's value, or null for a note. */
	String value;
	Color color;
	Scope scope;
	/** False for values that change every tick, which the change log skips. */
	boolean tracked;

	public boolean isOnOverlay()
	{
		return scope != Scope.PANEL;
	}

	public boolean isOnPanel()
	{
		return scope != Scope.OVERLAY;
	}

	public boolean isNote()
	{
		return kind == Kind.NOTE;
	}

	/** The label without the overlay's trailing colon. */
	public String getPlainLabel()
	{
		return label.endsWith(":") ? label.substring(0, label.length() - 1) : label;
	}

	/** Identifies the row across ticks, for the change log. */
	public String key()
	{
		return group == null ? getPlainLabel() : group + " / " + getPlainLabel();
	}
}
