package com.escapecrystalnotify.debug.screenshots;

import com.escapecrystalnotify.crystal.monitors.CrystalState;
import java.util.Map;
import lombok.Value;

/**
 * DELETE BEFORE MERGE. One picture for the README and docs: the settings it changes on top of
 * {@link DocShots#BASE_SETTINGS}, the crystal state it shows, and the part of the screen it is about.
 */
@Value
public class DocShot
{
	/** What the picture is cropped to. The full frame is always saved too. */
	public enum Target
	{
		/** The crystal item in the inventory, or in the equipment screen's inventory when that is open. */
		CRYSTAL_ITEM,
		/** The on-screen widget, active or inactive. */
		WIDGET,
		/** RuneLite's info box row. */
		INFO_BOX,
		/** Your character, for the 3D crystal, the outline and the ground circle. */
		PLAYER
	}

	/** File name without extension, also the key the cleanup script uses. */
	String name;
	/** Groups the shots into the strips the README shows side by side. */
	String group;
	Target target;
	/** Setting key to value, applied on top of the base settings. */
	Map<String, Object> settings;
	/** Name of the {@link DocShots#STATES} entry to show. */
	String state;
}
