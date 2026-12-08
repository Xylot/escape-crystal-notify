package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.scenario.simulation.Settings;
import com.escapecrystalnotify.location.areas.AreaType;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * A test settings profile: the plugin's defaults, plus named changes that read as what they mean rather than as
 * setting keys. Immutable; each change returns a changed copy, and the name lists the changes in order.
 */
public final class Config
{
	public static final Config DEFAULTS = new Config();

	boolean requireHardcore = true;
	Set<AreaType> types = EnumSet.allOf(AreaType.class);
	boolean teleportDisabled = true;
	boolean everywhere = false;
	boolean excludeZulrahWithDiary = true;
	boolean groupHardcoreRegionsSafe = true;
	Set<Integer> excluded = new TreeSet<>();
	Set<Integer> included = new TreeSet<>();
	boolean requireCombat = true;
	boolean notifyMissing = true;
	boolean notifyInactive = true;
	boolean notifyLeftClick = true;
	/** The time-remaining notification's threshold, in {@link #timeFormat}; 0 is off. */
	int threshold = 0;
	EscapeCrystalNotifyConfig.InactivityTimeFormat timeFormat = EscapeCrystalNotifyConfig.InactivityTimeFormat.SECONDS;
	int graceSeconds = 10;
	/** Any other settings, by key, as saved: for the display, entrance, safeguard and debug settings. */
	java.util.Map<String, String> others = new java.util.TreeMap<>();
	/** Running in a RuneLite developer build, which the debug settings need. Not a setting, but part of the profile. */
	boolean developerMode = false;
	private final List<String> changes = new ArrayList<>();

	private Config()
	{
	}

	private Config copy(String change)
	{
		Config copy = new Config();
		copy.requireHardcore = requireHardcore;
		copy.types = EnumSet.noneOf(AreaType.class);
		copy.types.addAll(types);
		copy.teleportDisabled = teleportDisabled;
		copy.everywhere = everywhere;
		copy.excludeZulrahWithDiary = excludeZulrahWithDiary;
		copy.groupHardcoreRegionsSafe = groupHardcoreRegionsSafe;
		copy.excluded = new TreeSet<>(excluded);
		copy.included = new TreeSet<>(included);
		copy.requireCombat = requireCombat;
		copy.notifyMissing = notifyMissing;
		copy.notifyInactive = notifyInactive;
		copy.notifyLeftClick = notifyLeftClick;
		copy.threshold = threshold;
		copy.timeFormat = timeFormat;
		copy.graceSeconds = graceSeconds;
		copy.others = new java.util.TreeMap<>(others);
		copy.developerMode = developerMode;
		copy.changes.addAll(changes);
		copy.changes.add(change);
		return copy;
	}

	/** "Hardcore accounts only" off. */
	public Config allowNonHardcore()
	{
		Config c = copy("non-hardcore allowed");
		c.requireHardcore = false;
		return c;
	}

	/** These area types' settings off. */
	public Config without(AreaType... off)
	{
		Config c = copy("no " + List.of(off).stream().map(t -> t.name().toLowerCase()).collect(Collectors.joining("/")));
		for (AreaType type : off) c.types.remove(type);
		return c;
	}

	/** Every area type's setting off. */
	public Config withoutAnyType()
	{
		Config c = copy("no area types");
		c.types.clear();
		return c;
	}

	/** The Teleport Disabled setting off. */
	public Config withoutTeleportDisabled()
	{
		Config c = copy("no teleport-disabled");
		c.teleportDisabled = false;
		return c;
	}

	/** Display Everywhere on. */
	public Config everywhere()
	{
		Config c = copy("everywhere");
		c.everywhere = true;
		return c;
	}

	/** Group-hardcore-only areas no longer count as safe for other accounts: they count as nothing at all. */
	public Config groupHardcoreRegionsNeutral()
	{
		Config c = copy("GH-only regions neutral");
		c.groupHardcoreRegionsSafe = false;
		return c;
	}

	/** Zulrah warns even while the elite diary's free revive is unused. */
	public Config zulrahAlwaysDangerous()
	{
		Config c = copy("Zulrah always dangerous");
		c.excludeZulrahWithDiary = false;
		return c;
	}

	/** The place's region added to the excluded regions. */
	public Config exclude(Place place)
	{
		Config c = copy("exclude " + place.name);
		c.excluded.add(place.regionId());
		return c;
	}

	/** The place's region added to the included regions. */
	public Config include(Place place)
	{
		Config c = copy("include " + place.name);
		c.included.add(place.regionId());
		return c;
	}

	/** Notifications sent out of combat too. */
	public Config noCombatRequired()
	{
		Config c = copy("no combat required");
		c.requireCombat = false;
		return c;
	}

	public Config withoutNotify(Notice... off)
	{
		Config c = copy("no " + List.of(off).stream().map(n -> n.label).collect(Collectors.joining("/")) + " notification");
		for (Notice notice : off)
		{
			switch (notice)
			{
				case MISSING: c.notifyMissing = false; break;
				case INACTIVE: c.notifyInactive = false; break;
				case LEFT_CLICK: c.notifyLeftClick = false; break;
			}
		}
		return c;
	}

	/** The time-remaining notification on, at this threshold in this format. */
	public Config timeRemaining(int threshold, EscapeCrystalNotifyConfig.InactivityTimeFormat format)
	{
		Config c = copy("time remaining " + threshold + " " + format.name().toLowerCase());
		c.threshold = threshold;
		c.timeFormat = format;
		return c;
	}

	/** The combat grace period, in seconds. */
	public Config grace(int seconds)
	{
		Config c = copy("grace " + seconds + "s");
		c.graceSeconds = seconds;
		return c;
	}

	/** Any other setting, by its key, to this value: a boolean, number, enum or colour. */
	public Config set(String key, Object value)
	{
		Config c = copy(key + " " + describe(value));
		c.others.put(key, saved(value));
		return c;
	}

	/** Running in a RuneLite developer build. */
	public Config developerMode()
	{
		Config c = copy("developer mode");
		c.developerMode = true;
		return c;
	}

	/** A value as RuneLite saves it. */
	static String saved(Object value)
	{
		if (value instanceof java.awt.Color) return String.format("%08x", ((java.awt.Color) value).getRGB());
		if (value instanceof Enum) return ((Enum<?>) value).name();
		return String.valueOf(value);
	}

	private static String describe(Object value)
	{
		if (value instanceof java.awt.Color) return "#" + saved(value);
		if (value instanceof Enum) return ((Enum<?>) value).name().toLowerCase();
		return String.valueOf(value);
	}

	/** One of {@link #others} that must have been set, as a boolean. */
	boolean flag(String key)
	{
		String value = others.get(key);
		if (value == null) throw new IllegalStateException(key + " is not set in " + this);
		return Boolean.parseBoolean(value);
	}

	/** The saved value of one of {@link #others}, or null when it is left at its default. */
	String other(String key)
	{
		return others.get(key);
	}

	/**
	 * A copy with any fields changed by {@code edit}, named by {@code change}: for the cross-product tests, which set
	 * every field from their axes.
	 */
	Config with(String change, java.util.function.Consumer<Config> edit)
	{
		Config c = copy(change);
		edit.accept(c);
		return c;
	}

	/** Writes every setting this profile decides. */
	void applyTo(Settings settings)
	{
		String group = EscapeCrystalNotifyConfig.GROUP;
		settings.put(group, "requireHardcoreAccountType", String.valueOf(requireHardcore));
		settings.put(group, "displayBosses", String.valueOf(types.contains(AreaType.BOSS)));
		settings.put(group, "displayRaids", String.valueOf(types.contains(AreaType.RAID)));
		settings.put(group, "displayDungeons", String.valueOf(types.contains(AreaType.DUNGEON)));
		settings.put(group, "displayMinigames", String.valueOf(types.contains(AreaType.MINIGAME)));
		settings.put(group, "displayAreas", String.valueOf(types.contains(AreaType.AREA)));
		settings.put(group, "displayTeleportDisabled", String.valueOf(teleportDisabled));
		settings.put(group, "displayEverywhere", String.valueOf(everywhere));
		settings.put(group, "excludeZulrahWithEliteDiary", String.valueOf(excludeZulrahWithDiary));
		settings.put(group, "excludeSafeForRegularHardcoreRegions", String.valueOf(groupHardcoreRegionsSafe));
		settings.put(group, "excludeRegionIds", ids(excluded));
		settings.put(group, "includeRegionIds", ids(included));
		settings.put(group, "requireCombatForNotifications", String.valueOf(requireCombat));
		settings.put(group, "notifyMissing", String.valueOf(notifyMissing));
		settings.put(group, "notifyInactive", String.valueOf(notifyInactive));
		settings.put(group, "notifyNonLeftClickTeleport", String.valueOf(notifyLeftClick));
		settings.put(group, "notifyTimeUntilTeleportThreshold", String.valueOf(threshold));
		settings.put(group, "notificationInactivityTimeFormat", timeFormat.name());
		settings.put(group, "combatGracePeriodSeconds", String.valueOf(graceSeconds));
		others.forEach((key, value) -> settings.put(group, key, value));
	}

	private static String ids(Set<Integer> ids)
	{
		return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
	}

	@Override
	public String toString()
	{
		return changes.isEmpty() ? "defaults" : String.join(" + ", changes);
	}
}
