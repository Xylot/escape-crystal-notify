package com.escapecrystalnotify.differential;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * The regions, chunks and entrances a version's region table lists, read by reflection so the same code reads
 * both the old enum and the new one. The sweeps sample the union of both versions' catalogs, so an entry that
 * only one version has is still visited by both.
 */
public final class Catalog
{
	/** One entrance: its IDs, what kind of thing it is, and where it can be. */
	public static final class Entrance implements Comparable<Entrance>
	{
		final String owner;
		final List<Integer> ids;
		/** GAME_OBJECT, NPC or ANY. */
		final String type;
		final Set<Integer> chunks = new TreeSet<>();
		final Set<Integer> regions = new TreeSet<>();
		/** The floor the entrance is on, or -1 for any. */
		int plane = -1;

		Entrance(String owner, List<Integer> ids, String type)
		{
			this.owner = owner;
			this.ids = ids;
			this.type = type;
		}

		String key()
		{
			return type + " " + ids;
		}

		@Override
		public int compareTo(Entrance other)
		{
			return key().compareTo(other.key());
		}
	}

	final Set<Integer> regions = new TreeSet<>();
	final Set<Integer> chunks = new TreeSet<>();
	final Map<Integer, Set<Integer>> planes = new TreeMap<>();
	final Map<String, Entrance> entrances = new TreeMap<>();

	public static Catalog of(PluginVersion version)
	{
		Catalog catalog = new Catalog();
		List<?> table = regionTable(version);
		if (table == null) throw new IllegalStateException(version + " has no region table");
		for (Object region : table)
		{
			catalog.regions.addAll(intsNamed(region, "regionid"));
			catalog.chunks.addAll(intsNamed(region, "chunk"));
			Object entrance = Snapshots.callFirst(region, "getEntrance", "getRegionEntrance");
			if (entrance == null) continue;
			List<Integer> ids = new ArrayList<>(intsNamed(entrance, "entranceids"));
			if (ids.isEmpty()) continue;
			String typeName = typeName(Snapshots.callFirst(entrance, "getKind", "getObjectType"));
			Entrance spec = catalog.entrances.computeIfAbsent(typeName + " " + ids,
				k -> new Entrance(String.valueOf(Snapshots.callFirst(region, "getName", "getRegionName")), ids, k.substring(0, k.indexOf(' '))));
			spec.chunks.addAll(intsNamed(entrance, "chunk"));
			spec.regions.addAll(intsNamed(entrance, "regionid"));
			spec.regions.addAll(intsNamed(region, "regionid"));
			catalog.chunks.addAll(spec.chunks);
			catalog.regions.addAll(spec.regions);
			// Later versions give the floor number, or null for any; earlier ones an EntrancePlane enum.
			Object floor = Snapshots.call(entrance, "getPlane");
			Object plane = Snapshots.call(entrance, "getPlaneLevel");
			if (floor instanceof Integer) spec.plane = (Integer) floor;
			else if (plane instanceof Enum) spec.plane = floor(plane);
		}
		// The plane map moved from the table to its index; the first of these a version has is where it is.
		Class<?> planeSource = version.loadAny("com.escapecrystalnotify.location.areas.AreaIndex",
			"com.escapecrystalnotify.location.regions.RegionIndex",
			"com.escapecrystalnotify.location.regions.RegionDefinition",
			"com.escapecrystalnotify.EscapeCrystalNotifyRegionPlaneRequirements");
		Object planeMap = staticCall(planeSource, "getRegionPlaneMap");
		if (planeMap == null) planeMap = Snapshots.call(supportedAreaIndex(version), "getRegionPlaneMap");
		if (planeMap instanceof Map)
		{
			for (Map.Entry<?, ?> entry : ((Map<?, ?>) planeMap).entrySet())
			{
				catalog.planes.computeIfAbsent((Integer) entry.getKey(), k -> new TreeSet<>()).add((Integer) entry.getValue());
			}
		}
		return catalog;
	}

	public static Catalog union(Catalog... catalogs)
	{
		Catalog union = new Catalog();
		for (Catalog catalog : catalogs)
		{
			if (catalog == null) continue;
			union.regions.addAll(catalog.regions);
			union.chunks.addAll(catalog.chunks);
			catalog.planes.forEach((region, planes) -> union.planes.computeIfAbsent(region, k -> new TreeSet<>()).addAll(planes));
			for (Entrance entrance : catalog.entrances.values())
			{
				Entrance merged = union.entrances.computeIfAbsent(entrance.key(), k -> new Entrance(entrance.owner, entrance.ids, entrance.type));
				merged.chunks.addAll(entrance.chunks);
				merged.regions.addAll(entrance.regions);
				if (merged.plane < 0) merged.plane = entrance.plane;
			}
		}
		return union;
	}

	/**
	 * An EntrancePlane's floor: its own planeLevel where it has one (GROUND is 0, FIRST_FLOOR 1 and so on, ANY
	 * null), or -1 for any floor.
	 */
	private static int floor(Object plane)
	{
		Object level = Snapshots.call(plane, "getPlaneLevel");
		return level instanceof Integer ? (Integer) level : -1;
	}

	/** Every int in fields whose lowercased name contains the word: int arrays, int lists, and maps of them. */
	private static Set<Integer> intsNamed(Object owner, String word)
	{
		Set<Integer> found = new TreeSet<>();
		for (Class<?> c = owner.getClass(); c != null && c != Object.class && c != Enum.class; c = c.getSuperclass())
		{
			for (Field field : c.getDeclaredFields())
			{
				if (Modifier.isStatic(field.getModifiers())) continue;
				String name = field.getName().toLowerCase();
				if (!name.contains(word)) continue;
				// Plane rules list regions too, but they are not where an encounter is.
				if (name.contains("plane")) continue;
				field.setAccessible(true);
				try
				{
					collect(field.get(owner), found);
				}
				catch (IllegalAccessException e)
				{
					throw new IllegalStateException(e);
				}
			}
		}
		return found;
	}

	private static void collect(Object value, Set<Integer> into)
	{
		if (value instanceof int[]) for (int i : (int[]) value) into.add(i);
		else if (value instanceof Integer) into.add((Integer) value);
		else if (value instanceof Collection) for (Object item : (Collection<?>) value) collect(item, into);
		else if (value instanceof Map)
		{
			for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet())
			{
				collect(entry.getValue(), into);
			}
		}
	}

	/**
	 * The region table's entries, in table order, or null when a version has none. Later versions list them in
	 * SupportedAreas, each an AreaDefinition (a RegionDefinition before); earlier ones made the table itself an enum.
	 */
	static List<?> regionTable(PluginVersion version)
	{
		Class<?> areas = version.loadAny("com.escapecrystalnotify.location.SupportedAreas");
		if (areas != null) return (List<?>) staticCall(areas, "definitions");
		Class<?> table = version.loadAny("com.escapecrystalnotify.location.areas.AreaDefinition",
			"com.escapecrystalnotify.location.regions.RegionDefinition",
			"com.escapecrystalnotify.EscapeCrystalNotifyRegion");
		return table != null && table.isEnum() ? Arrays.asList(table.getEnumConstants()) : null;
	}

	/**
	 * The supported table's area index, in versions where the table is injectable and its lookups are no longer
	 * statics: {@code AreaTable.supported().getAreas()}. Null in earlier versions.
	 */
	static Object supportedAreaIndex(PluginVersion version)
	{
		Object supported = staticCall(version.loadAny("com.escapecrystalnotify.location.AreaTable"), "supported");
		return Snapshots.call(supported, "getAreas");
	}

	private static Object staticCall(Class<?> type, String name)
	{
		if (type == null) return null;
		try
		{
			Method method = type.getDeclaredMethod(name);
			// A version may have made the method an instance one, as the area index's became.
			if (!java.lang.reflect.Modifier.isStatic(method.getModifiers())) return null;
			method.setAccessible(true);
			return method.invoke(null);
		}
		catch (ReflectiveOperationException e)
		{
			return null;
		}
	}

	// ---- Saving the sample space with golden traces ----

	void write(Path file) throws IOException
	{
		List<String> lines = new ArrayList<>();
		lines.add("regions " + join(regions));
		lines.add("chunks " + join(chunks));
		planes.forEach((region, floors) -> lines.add("plane " + region + " " + join(floors)));
		for (Entrance entrance : entrances.values())
		{
			lines.add("entrance " + entrance.type + " | " + join(entrance.ids) + " | " + join(entrance.chunks) + " | "
				+ join(entrance.regions) + " | " + entrance.plane + " | " + entrance.owner);
		}
		Files.createDirectories(file.getParent());
		Files.write(file, lines, StandardCharsets.UTF_8);
	}

	static Catalog read(Path file) throws IOException
	{
		Catalog catalog = new Catalog();
		for (String line : Files.readAllLines(file, StandardCharsets.UTF_8))
		{
			if (line.startsWith("regions ")) catalog.regions.addAll(ints(line.substring(8)));
			else if (line.startsWith("chunks ")) catalog.chunks.addAll(ints(line.substring(7)));
			else if (line.startsWith("plane "))
			{
				String[] parts = line.split(" ", 3);
				catalog.planes.put(Integer.parseInt(parts[1]), new TreeSet<>(ints(parts[2])));
			}
			else if (line.startsWith("entrance "))
			{
				String[] parts = line.substring(9).split(" \\| ", -1);
				Entrance entrance = new Entrance(parts[5], ints(parts[1]), parts[0]);
				entrance.chunks.addAll(ints(parts[2]));
				entrance.regions.addAll(ints(parts[3]));
				entrance.plane = Integer.parseInt(parts[4]);
				catalog.entrances.put(entrance.key(), entrance);
			}
		}
		return catalog;
	}

	/** GAME_OBJECT, NPC or ANY for an entrance's kind, whatever the version calls them. */
	static String typeName(Object kind)
	{
		String name = kind == null ? "GAME_OBJECT" : ((Enum<?>) kind).name();
		if (name.equals("ANY") || name.equals("OBJECT_OR_NPC")) return "ANY";
		return name.contains("NPC") ? "NPC" : "GAME_OBJECT";
	}

	/**
	 * One line per fact, such as "region 12345" or "entrance GAME_OBJECT [1, 2] chunk 678", so two catalogs can
	 * be compared line by line and a difference names exactly what was added or lost.
	 */
	Set<String> facts()
	{
		Set<String> facts = new TreeSet<>();
		for (int region : regions) facts.add("region " + region);
		for (int chunk : chunks) facts.add("chunk " + chunk);
		planes.forEach((region, floors) -> floors.forEach(floor -> facts.add("plane " + region + " floor " + floor)));
		for (Entrance entrance : entrances.values())
		{
			String name = "entrance " + entrance.key();
			facts.add(name + " owner " + entrance.owner);
			facts.add(name + " plane " + entrance.plane);
			for (int chunk : entrance.chunks) facts.add(name + " chunk " + chunk);
			for (int region : entrance.regions) facts.add(name + " region " + region);
		}
		return facts;
	}

	/**
	 * The facts this catalog has that the other lacks, leaving out which encounter owns an entrance: a renamed
	 * owner changes no sample.
	 */
	Set<String> missingFrom(Catalog other)
	{
		Set<String> missing = new TreeSet<>(facts());
		missing.removeAll(other.facts());
		missing.removeIf(fact -> fact.contains(" owner "));
		return missing;
	}

	private static String join(Collection<Integer> values)
	{
		return values.stream().map(String::valueOf).collect(Collectors.joining(","));
	}

	private static List<Integer> ints(String text)
	{
		if (text.trim().isEmpty()) return new ArrayList<>();
		return Arrays.stream(text.trim().split(",")).map(String::trim).map(Integer::valueOf).collect(Collectors.toList());
	}

	// ---- Coordinates ----

	static int[] regionCentre(int regionId)
	{
		return new int[]{(regionId >> 8) * 64 + 32, (regionId & 0xFF) * 64 + 32};
	}

	static int[] chunkCentre(int chunkId)
	{
		return new int[]{(chunkId >> 11) * 8 + 4, (chunkId & 0x7FF) * 8 + 4};
	}

	static int regionOf(int x, int y)
	{
		return ((x >> 6) << 8) | (y >> 6);
	}

	/** Regions nothing in the catalog lists, for checking that nothing fires there. */
	List<Integer> unlistedRegions(int count, long seed)
	{
		java.util.Random random = new java.util.Random(seed);
		List<Integer> unlisted = new ArrayList<>();
		while (unlisted.size() < count)
		{
			int regionX = 20 + random.nextInt(40);
			int regionY = 40 + random.nextInt(120);
			int region = (regionX << 8) | regionY;
			if (!regions.contains(region) && !unlisted.contains(region)) unlisted.add(region);
		}
		return unlisted;
	}

	Map<String, Integer> summary()
	{
		Map<String, Integer> summary = new LinkedHashMap<>();
		summary.put("regions", regions.size());
		summary.put("chunks", chunks.size());
		summary.put("entrances", entrances.size());
		return summary;
	}
}
