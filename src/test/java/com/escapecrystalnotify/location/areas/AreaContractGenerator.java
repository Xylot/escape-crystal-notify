package com.escapecrystalnotify.location.areas;

import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.entrances.EntranceDefinition;
import com.escapecrystalnotify.safeguard.SafeguardDefinition;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Writes the area table's contract for tools that read or write {@code SupportedAreas.java} without running the
 * plugin, such as the content editor at crystal.emmi.sh:
 * <ul>
 * <li>{@code contract/area-dsl.json}: every factory and chained method an entry can be written with, for the area,
 * its entrance and its safeguard. A tool that meets a method it doesn't know keeps the call as written. Committed:
 * run {@code ./gradlew generateAreaContract} after changing a builder, and commit the result; {@code AreaContractTest}
 * fails while it is out of date.</li>
 * <li>{@code contract/supported-areas.json}: what each entry resolves to once built, so a tool can check that its
 * own reading of the Java agrees with the plugin's. It changes with every table edit, so it is not committed: the
 * {@code content-editor} CI job generates it before comparing, and a table change needs no extra step.</li>
 * </ul>
 * The Plugin Hub never reads either file.
 */
public final class AreaContractGenerator
{
	public static final String FORMAT = "supported-areas/1";
	public static final Path DSL = Paths.get("contract/area-dsl.json");
	public static final Path AREAS = Paths.get("contract/supported-areas.json");

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().disableHtmlEscaping().create();
	/** Factories for the developer's debug settings, never written in the table. */
	private static final Set<String> NOT_IN_TABLE = Set.of("debug");

	private AreaContractGenerator() {}

	public static void main(String[] args) throws IOException
	{
		Map<Path, String> files = Map.of(DSL, dsl(), AREAS, areas());
		for (Map.Entry<Path, String> file : files.entrySet())
		{
			Path path = file.getKey();
			if (Files.exists(path) && Files.readString(path, StandardCharsets.UTF_8).replace("\r\n", "\n").equals(file.getValue()))
			{
				System.out.println(path + " is up to date.");
				continue;
			}
			Files.createDirectories(path.getParent());
			Files.writeString(path, file.getValue(), StandardCharsets.UTF_8);
			System.out.println("Wrote " + path + ".");
		}
	}

	/** The builder methods of each chain, as JSON with "\n" line endings. */
	public static String dsl()
	{
		Map<String, Object> factories = new LinkedHashMap<>();
		Map<String, Object> chains = new LinkedHashMap<>();
		for (Map.Entry<String, Class<?>> chain : Map.of("area", AreaBuilder.class, "entrance", EntranceDefinition.class,
			"safeguard", SafeguardDefinition.class).entrySet().stream().sorted(Map.Entry.comparingByKey()).collect(Collectors.toList()))
		{
			Class<?> type = chain.getValue();
			List<Map<String, Object>> statics = new ArrayList<>(), methods = new ArrayList<>();
			for (Method method : type.getDeclaredMethods())
			{
				if (!Modifier.isPublic(method.getModifiers()) || method.getReturnType() != type || method.isSynthetic()
					|| NOT_IN_TABLE.contains(method.getName())) continue;
				Map<String, Object> entry = new LinkedHashMap<>();
				entry.put("name", method.getName());
				entry.put("params", params(method));
				(Modifier.isStatic(method.getModifiers()) ? statics : methods).add(entry);
			}
			Comparator<Map<String, Object>> order = Comparator.comparing((Map<String, Object> m) -> (String) m.get("name"))
				.thenComparing(m -> (String) m.get("params"));
			statics.sort(order);
			methods.sort(order);
			factories.put(chain.getKey(), statics);
			chains.put(chain.getKey(), methods);
		}
		Map<String, Object> root = new LinkedHashMap<>();
		root.put("format", FORMAT);
		root.put("generatedBy", "./gradlew generateAreaContract");
		root.put("factories", factories);
		root.put("chains", chains);
		return GSON.toJson(root) + "\n";
	}

	/** Each entry of the table as the plugin built it, in table order, as JSON with "\n" line endings. */
	public static String areas()
	{
		List<Map<String, Object>> areas = new ArrayList<>();
		for (SupportedAreas entry : SupportedAreas.values()) areas.add(area(entry.definition()));
		Map<String, Object> root = new LinkedHashMap<>();
		root.put("format", FORMAT);
		root.put("generatedBy", "./gradlew generateAreaContract");
		root.put("defaultCrystalLimit", AreaDefinition.DEFAULT_LIMIT_SECONDS);
		root.put("areas", areas);
		return GSON.toJson(root) + "\n";
	}

	static Map<String, Object> area(AreaDefinition area)
	{
		Set<Integer> own = area.getOwnRegionIdSet();
		Map<String, Object> out = new LinkedHashMap<>();
		out.put("id", area.getKey());
		out.put("name", area.getName());
		out.put("type", area.getType().name());
		out.put("deathType", area.getDeathType().name());
		out.put("regions", sorted(own));
		out.put("warnChunks", own.isEmpty() ? null : sortedOrNull(area.chunkRule(own.iterator().next())));
		out.put("excludeChunks", sorted(area.getExcludedChunkIds()));
		out.put("planeByRegion", new TreeMap<>(area.getPlaneRules()));
		out.put("instancePlanes", sortedOrNull(area.getInstancePlanes()));
		out.put("varbits", new TreeMap<>(area.getConditions().getVarbits()));
		out.put("carriedItems", new TreeSet<>(area.getConditions().getCarriedItems()));
		out.put("onlyInInstance", area.isOnlyInInstance());
		out.put("teleportDisabled", area.isTeleportDisabled());
		out.put("untilQuest", area.getUntilQuest() == null ? null : area.getUntilQuest().name());
		out.put("safe", area.getSafeRule() == null ? null : Map.of("varbits", new TreeMap<>(area.getSafeRule().getVarbits())));
		out.put("panelIcon", area.isEncounter() ? area.getPanelIcon() : null);
		out.put("crystalLimit", area.hasCrystalLimit() ? area.getDefaultLimitSeconds() : null);
		out.put("entrance", area.getEntrance() == null ? null : entrance(area.getEntrance()));
		out.put("safeguard", area.getSafeguard() == null ? null : safeguard(area.getSafeguard()));
		return out;
	}

	private static Map<String, Object> entrance(EntranceDefinition e)
	{
		Map<String, Object> out = new LinkedHashMap<>();
		out.put("kind", e.getKind().name());
		out.put("ids", Arrays.stream(e.getEntranceIds()).boxed().collect(Collectors.toList()));
		out.put("regions", Arrays.stream(e.getRegionIds()).sorted().boxed().collect(Collectors.toList()));
		out.put("warnChunks", sortedOrNull(e.getWarnChunkIds()));
		out.put("onlyEntranceWarns", e.isOnlyEntranceWarns());
		out.put("foundInChunks", sortedOrNull(e.getFoundInChunkIds()));
		out.put("direction", e.getEntranceDirection() == null ? null : e.getEntranceDirection().name());
		out.put("prioritized", e.isPrioritized());
		out.put("plane", e.getPlane());
		out.put("planeByRegion", new TreeMap<>(e.getConditions().getPlaneByRegion()));
		out.put("onlyInRegions", sortedOrNull(e.getConditions().getRegions()));
		out.put("instancePlanes", sortedOrNull(e.getConditions().getInstancePlanes()));
		out.put("varbits", new TreeMap<>(e.getConditions().getVarbits()));
		out.put("carriedItems", new TreeSet<>(e.getConditions().getCarriedItems()));
		out.put("crystalDisabled", e.isEscapeCrystalDisabled());
		out.put("logoutBug", e.isLogoutBugPossible());
		out.put("closest", e.isClosest());
		out.put("fromAnyRegion", e.isFromAnyRegion());
		out.put("respawnsInPlace", sorted(e.getRespawnIds()));
		out.put("clearedOnDespawn", sorted(e.getDespawnClearIds()));
		out.put("goneWhenChanged", sorted(e.getGoneWhenChangedIds()));
		out.put("despawnsAs", e.getDespawnId() == -1 ? null : e.getDespawnId());
		out.put("goneWhenNpcSpawns", e.getEndingNpcId() == -1 ? null : e.getEndingNpcId());
		out.put("sharedText", e.isSharedText());
		out.put("overlayText", e.isOverlayText());
		return out;
	}

	private static Map<String, Object> safeguard(SafeguardDefinition s)
	{
		Map<String, Object> out = new LinkedHashMap<>();
		out.put("name", s.getShortName());
		out.put("lobbyChunks", sorted(s.getLobbyChunkIds()));
		out.put("enableOnSpawn", sorted(s.getEnableSpawnIds()));
		out.put("disableOnSpawn", sorted(s.getDisableSpawnIds()));
		return out;
	}

	/** Parameter types as written in the table, such as "int, int..." or "Predicate<EscapeCrystalNotifyConfig>". */
	private static String params(Method method)
	{
		Type[] types = method.getGenericParameterTypes();
		List<String> out = new ArrayList<>();
		for (int i = 0; i < types.length; i++)
		{
			String name = types[i].getTypeName().replaceAll("[a-z][\\w]*\\.", "").replace('$', '.');
			if (method.isVarArgs() && i == types.length - 1) name = name.replaceFirst("\\[]$", "...");
			out.add(name);
		}
		return String.join(", ", out);
	}

	private static List<Integer> sorted(Collection<Integer> values)
	{
		return values.stream().sorted().collect(Collectors.toList());
	}

	private static List<Integer> sortedOrNull(Collection<Integer> values)
	{
		return values == null ? null : sorted(values);
	}
}
