package com.escapecrystalnotify.differential;

import com.escapecrystalnotify.testing.Stubs;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.runelite.api.MenuEntry;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/**
 * Reads what one plugin version knows and did after a step, as text keyed the same way for both versions.
 *
 * <p>Internal state is found by field name anywhere in the plugin's object graph, because the restructure kept
 * most names and only moved them into monitors. Each key lists the names it may have; the first that resolves
 * wins. A key no version can resolve reads {@value #UNRESOLVED}, which {@code HarnessSelfTest} checks for.
 */
final class Snapshots
{
	static final String UNRESOLVED = "<unresolved>";

	enum Detail
	{
		/** Everything, including overlay drawing. */
		FULL,
		/** State and behaviour, without drawing or the selected region sets: for sweeps. */
		STATE
	}

	/**
	 * Internal state: key, then the field or method names it is known by. "a:Type.b" filters a by class.
	 * "static:package.Class.FIELD" reads a constant of a class under com.escapecrystalnotify, for state that
	 * moved out of the object graph into a fixed table.
	 */
	static final Map<String, List<String>> PROBES = new LinkedHashMap<>();
	/** Keys left out of {@link Detail#STATE} snapshots. */
	private static final Set<String> FULL_ONLY_PREFIXES = Set.of("targets.", "render.", "pixels.", "navigation", "overlays");

	static
	{
		probe("account.type", "accountType");
		probe("account.hardcore", "hardcoreAccountType", "isHardcoreAccountType()");
		// account.westernEliteDiary is gone: Zulrah's area safe rule reads the diary varbit live.
		probe("account.typeEnabled", "isAccountTypeEnabled()");
		// Master counts ticks; the working tree measures the login on the clock (fix 1e).
		probe("session.ticksSinceLogin", "ticksSinceLogin", "getTicksSinceLogin()");
		// The working tree publishes these on a LocationState snapshot.
		probe("location.point", "currentWorldPoint", "state:LocationState.worldPoint");
		probe("location.region", "currentRegionId", "state:LocationState.regionId");
		probe("location.plane", "currentPlaneId", "state:LocationState.planeId");
		probe("location.chunk", "currentChunkId", "state:LocationState.chunkId");
		probe("location.z", "currentZ", "state:LocationState.z");
		probe("location.atNotifyRegion", "atNotifyRegionId", "state:LocationState.inWarningRegion", "inWarningRegion");
		// location.enteredNotifyRegion is gone: the notification monitor decides when warnings start.
		probe("location.atSafeRegion", "atSafeRegionId", "state:LocationState.inSafeRegion", "inSafeRegion");
		// location.requirementsMet is gone: each area checks its own chunk and floor rules.
		// location.inTzhaarEntranceRegion is gone: entrances are tracked only where they warn.
		probe("location.atTeleportDisabledRegion", "atTeleportDisabledRegion", "state:LocationState.inTeleportDisabledRegion", "inTeleportDisabledRegion");
		probe("location.atEntranceLocation", "isAtEntranceLocation()");
		probe("location.teleportDisabledPanel", "isTeleportDisabledPanelEnabled()", "isWarningShown()");
		// targets.regions, targets.entranceOnlyRegions and targets.instancedOnlyRegions are gone: each area decides
		// where it warns, so there are no region sets to compare. What they decided shows in location.* instead.
		probe("targets.excludedRegions", "manuallyExcludedRegionIds", "excludedRegionIds");
		probe("targets.npcEntrances", "npcEntranceIds", "getNpcEntranceIds()", "static:location.entrances.EntranceIndex.NPC_ENTRANCE_IDS",
			"static:location.regions.RegionIndex.NPC_ENTRANCE_IDS");
		probe("targets.objectEntrances", "gameObjectEntranceIds", "objectEntranceIds", "getGameObjectEntranceIds()", "static:location.entrances.EntranceIndex.OBJECT_ENTRANCE_IDS",
			"static:location.regions.RegionIndex.OBJECT_ENTRANCE_IDS");
		probe("targets.debugObjectEntrances", "debugGameObjectEntranceIds");
		probe("targets.debugNpcEntrances", "debugNpcEntranceIds");
		probe("entrances.possible", "possibleEntrances");
		probe("entrances.valid", "validEntrances");
		probe("entrances.nearbyBosses", "nearbyBosses");
		probe("crystal.withPlayer", "escapeCrystalWithPlayer", "state:CrystalState.withPlayer");
		probe("crystal.active", "escapeCrystalActive", "state:CrystalState.active");
		probe("crystal.ringOfLife", "escapeCrystalRingOfLifeActive", "state:CrystalState.ringOfLifeActive");
		probe("crystal.leftClickTeleport", "escapeCrystalLeftClickTeleportEnabled", "state:CrystalState.leftClickTeleportEnabled");
		probe("crystal.inactivityTicks", "escapeCrystalInactivityTicks", "state:CrystalState.inactivityTicks");
		probe("crystal.clientInactivityTicks", "state:CrystalState.clientIdleCycles", "state:CrystalState.clientInactivityTicks", "clientInactivityTicks");
		probe("crystal.expectedServerInactivityTicks", "state:CrystalState.expectedServerInactivityTicks", "expectedServerInactivityTicks");
		probe("crystal.expectedTicksUntilTeleport", "state:CrystalState.expectedTicksUntilTeleport", "expectedTicksUntilTeleport");
		probe("notify.missing", "notifyMissing");
		probe("notify.inactive", "notifyInactive");
		probe("notify.timeRemaining", "notifyTimeRemainingThreshold");
		probe("notify.nonLeftClick", "notifyNonLeftClickTeleport");
		probe("notify.inTimeRemainingThreshold", "inTimeRemainingThreshold");
		probe("notify.thresholdTicks", "timeRemainingThresholdTicks");
		probe("notify.thresholdMessage", "notifyTimeRemainingThresholdMessage");
		probe("safeguard.doomFloorCleared", "doomFloorCleared", "floorCleared", "disabledBySpawn");
	}

	private static void probe(String key, String... names)
	{
		PROBES.put(key, List.of(names));
	}

	private final Session session;
	private final Class<?> encounters;
	/** The class of a region table entry: an enum in earlier versions, a plain class later. */
	private final Class<?> regionTable;
	private final List<?> regionEntries;
	private List<Object> graph;
	private final Map<String, String> resolvedBy = new TreeMap<>();
	private final BufferedImage canvas = new BufferedImage(FakeGame.VIEWPORT_WIDTH, FakeGame.VIEWPORT_HEIGHT, BufferedImage.TYPE_INT_ARGB);

	Snapshots(Session session)
	{
		this.session = session;
		this.encounters = session.version.loadAny("com.escapecrystalnotify.location.regions.Encounters",
			"com.escapecrystalnotify.EscapeCrystalNotifyEncounters");
		this.regionTable = session.version.loadAny("com.escapecrystalnotify.location.areas.AreaDefinition",
			"com.escapecrystalnotify.location.regions.RegionDefinition",
			"com.escapecrystalnotify.EscapeCrystalNotifyRegion");
		this.regionEntries = Catalog.regionTable(session.version);
	}

	/** Which field or method each key was read from, for checking the probes. */
	Map<String, String> resolvedBy()
	{
		return Collections.unmodifiableMap(resolvedBy);
	}

	Map<String, String> take(Detail detail)
	{
		step++;
		Map<String, String> values = new LinkedHashMap<>();
		for (Map.Entry<String, List<String>> probe : PROBES.entrySet())
		{
			if (detail == Detail.STATE && fullOnly(probe.getKey())) continue;
			values.put(probe.getKey(), read(probe.getKey(), probe.getValue()));
		}
		values.put("out", String.join(" | ", session.outputs));
		for (Map.Entry<String, String> error : session.errors.entrySet()) values.put("error." + error.getKey(), error.getValue());
		values.put("scene.objects", session.game.sceneObjects());
		values.put("menu", session.game.menu().stream().map(Snapshots::describeMenuEntry).collect(Collectors.joining(" / ")));
		// Each part of the info box gets its own key, so an intended tooltip change cannot hide a text change.
		values.put("infobox.text", session.infoBoxes.stream().map(b -> describe(b.getText())).collect(Collectors.joining(" / ")));
		values.put("infobox.tooltip", session.infoBoxes.stream().map(b -> describe(b.getTooltip())).collect(Collectors.joining(" / ")));
		values.put("infobox.colour", session.infoBoxes.stream().map(b -> describe(b.getTextColor())).collect(Collectors.joining(" / ")));
		values.put("infobox.image", session.infoBoxes.stream().map(b -> imageHash(b.getImage())).collect(Collectors.joining(" / ")));
		if (detail == Detail.FULL)
		{
			values.put("navigation", session.navigation.stream().map(b -> String.valueOf(b.getTooltip())).sorted().collect(Collectors.joining(", ")));
			values.put("overlays", session.overlays.stream().map(Roles::overlay).distinct().sorted().collect(Collectors.joining(", ")));
			for (net.runelite.client.ui.NavigationButton button : session.navigation)
			{
				// The debug panel is new, so only the panels both versions have are read.
				if (button.getPanel() == null || String.valueOf(button.getTooltip()).contains("Debug")) continue;
				values.put("panel." + button.getTooltip(), panelContents(button.getPanel()));
			}
			render(values);
		}
		return values;
	}

	private static boolean fullOnly(String key)
	{
		for (String prefix : FULL_ONLY_PREFIXES) if (key.startsWith(prefix)) return true;
		return false;
	}

	// ---- Internal state ----

	private String read(String key, List<String> names)
	{
		for (String name : names)
		{
			Object[] found = resolve(name);
			if (found == null) continue;
			resolvedBy.putIfAbsent(key, (String) found[1]);
			try
			{
				return text(key.equals("entrances.possible") ? byRegion(found[0]) : found[0]);
			}
			catch (RuntimeException e)
			{
				return "<describe failed: " + Session.describe(e) + ">";
			}
		}
		return UNRESOLVED;
	}

	/**
	 * Possible entrances by the region each was first seen in, as master keeps them. A version that keeps them in one
	 * list is read the same way, so the two only differ where the entrances themselves differ: a list read as a list
	 * would differ on every step with an entrance, and every such step would look like an entrance change.
	 */
	private static Object byRegion(Object possible)
	{
		if (!(possible instanceof Collection)) return possible;
		Map<Integer, List<Object>> regions = new TreeMap<>();
		for (Object entrance : (Collection<?>) possible)
		{
			Object point = call(entrance, "getInitialWorldPoint");
			int region = point instanceof WorldPoint ? ((WorldPoint) point).getRegionID() : -1;
			regions.computeIfAbsent(region, k -> new ArrayList<>()).add(entrance);
		}
		return regions;
	}

	/** The value and where it came from, or null when nothing in the graph has that name. */
	private Object[] resolve(String path)
	{
		if (path.startsWith("static:")) return resolveStatic(path.substring("static:".length()));
		String[] parts = path.split("\\.");
		String head = parts[0];
		String typeFilter = null;
		int colon = head.indexOf(':');
		if (colon >= 0)
		{
			typeFilter = head.substring(colon + 1);
			head = head.substring(0, colon);
		}
		for (Object owner : graph())
		{
			Object[] value = member(owner, head, typeFilter);
			if (value == null) continue;
			Object current = value[0];
			for (int i = 1; i < parts.length && current != null; i++)
			{
				Object[] next = member(current, parts[i], null);
				if (next == null) return null;
				current = next[0];
			}
			return new Object[]{current, owner.getClass().getSimpleName() + "." + path};
		}
		return null;
	}

	/** A static field, named relative to com.escapecrystalnotify, or null when this version has no such field. */
	private Object[] resolveStatic(String path)
	{
		int dot = path.lastIndexOf('.');
		Class<?> owner = session.version.loadAny("com.escapecrystalnotify." + path.substring(0, dot));
		if (owner == null) return null;
		try
		{
			Field field = owner.getDeclaredField(path.substring(dot + 1));
			if (!Modifier.isStatic(field.getModifiers())) return null;
			field.setAccessible(true);
			return new Object[]{field.get(null), owner.getSimpleName() + "." + field.getName()};
		}
		catch (NoSuchFieldException e)
		{
			return null;
		}
		catch (IllegalAccessException e)
		{
			throw new IllegalStateException(e);
		}
	}

	private Object[] member(Object owner, String name, String typeFilter)
	{
		boolean method = name.endsWith("()");
		String bare = method ? name.substring(0, name.length() - 2) : name;
		for (Class<?> c = owner.getClass(); c != null && c != Object.class; c = c.getSuperclass())
		{
			try
			{
				if (method)
				{
					Method m = c.getDeclaredMethod(bare);
					m.setAccessible(true);
					try
					{
						return new Object[]{m.invoke(owner)};
					}
					catch (java.lang.reflect.InvocationTargetException e)
					{
						return new Object[]{"<threw " + Session.describe(e.getCause()) + ">"};
					}
				}
				Field field = c.getDeclaredField(bare);
				if (Modifier.isStatic(field.getModifiers())) continue;
				field.setAccessible(true);
				Object value = field.get(owner);
				if (typeFilter != null && (value == null || !value.getClass().getSimpleName().equals(typeFilter))) return null;
				return new Object[]{value};
			}
			catch (NoSuchMethodException | NoSuchFieldException ignored)
			{
				// Look in the superclass.
			}
			catch (IllegalAccessException e)
			{
				throw new IllegalStateException(e);
			}
		}
		return null;
	}

	/** The plugin and every plugin object it reaches through fields, breadth first, so the plugin is searched first. */
	List<Object> graph()
	{
		if (graph != null) return graph;
		List<Object> found = new ArrayList<>();
		Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		Deque<Object> queue = new ArrayDeque<>();
		queue.add(session.plugin);
		while (!queue.isEmpty())
		{
			Object owner = queue.removeFirst();
			if (!seen.add(owner)) continue;
			found.add(owner);
			for (Class<?> c = owner.getClass(); c != null && isPlugin(c); c = c.getSuperclass())
			{
				for (Field field : c.getDeclaredFields())
				{
					if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
					field.setAccessible(true);
					try
					{
						Object value = field.get(owner);
						if (value != null && isPlugin(value.getClass()) && !value.getClass().isEnum()) queue.addLast(value);
					}
					catch (IllegalAccessException e)
					{
						throw new IllegalStateException(e);
					}
				}
			}
		}
		graph = found;
		return graph;
	}

	private static boolean isPlugin(Class<?> type)
	{
		return type.getName().startsWith("com.escapecrystalnotify.") && !type.getName().contains(".differential.");
	}

	// ---- Describing values ----

	/** A value read from the plugin: collections are sorted, entrances and regions named. */
	String text(Object value)
	{
		if (value == null) return "null";
		if (value instanceof Map)
		{
			Map<?, ?> map = (Map<?, ?>) value;
			TreeMap<String, String> sorted = new TreeMap<>(Snapshots::naturalCompare);
			for (Map.Entry<?, ?> entry : map.entrySet()) sorted.put(text(entry.getKey()), text(entry.getValue()));
			return sorted.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).collect(Collectors.joining("; ", "{", "}"));
		}
		if (value instanceof Collection)
		{
			List<String> items = new ArrayList<>();
			for (Object item : (Collection<?>) value) items.add(text(item));
			items.sort(Snapshots::naturalCompare);
			return "[" + String.join(", ", items) + "]";
		}
		if (value.getClass().isArray()) return describeArray(value);
		if (isPlugin(value.getClass()) && value.getClass().getSimpleName().endsWith("LocatedEntrance")) return describeEntrance(value);
		if (regionTable != null && regionTable.isInstance(value)) return String.valueOf(callFirst(value, "getName", "getRegionName"));
		return describe(value);
	}

	/** A value from outside the plugin, written the same way in both versions. */
	static String describe(Object value)
	{
		if (value == null) return "null";
		if (value instanceof Enum) return ((Enum<?>) value).name();
		if (value instanceof WorldPoint)
		{
			WorldPoint point = (WorldPoint) value;
			return point.getX() + "," + point.getY() + "," + point.getPlane();
		}
		if (value instanceof LocalPoint)
		{
			LocalPoint point = (LocalPoint) value;
			return "local " + point.getX() + "," + point.getY();
		}
		if (value instanceof Color) return String.format("#%08X", ((Color) value).getRGB());
		if (value instanceof java.lang.reflect.Proxy || java.lang.reflect.Proxy.isProxyClass(value.getClass())) return value.toString();
		if (value instanceof Number || value instanceof Boolean || value instanceof CharSequence) return value.toString();
		if (value.getClass().isArray()) return describeArray(value);
		String text = value.toString();
		// Hide identity hash codes, which differ from run to run.
		return text.matches(".*@[0-9a-f]{4,}$") ? value.getClass().getSimpleName() : text;
	}

	private static String describeArray(Object array)
	{
		int length = java.lang.reflect.Array.getLength(array);
		List<String> items = new ArrayList<>();
		for (int i = 0; i < length; i++) items.add(describe(java.lang.reflect.Array.get(array, i)));
		return "[" + String.join(", ", items) + "]";
	}

	private String describeEntrance(Object located)
	{
		Object target = call(located, "getTarget");
		Object definition = call(located, "getDefinition");
		StringBuilder text = new StringBuilder();
		text.append(call(target, "getId")).append(" at ").append(describe(call(located, "getInitialWorldPoint")));
		text.append(" owner=").append(owner(definition));
		for (String flag : List.of("canHighlight", "canDeprioritize", "isPrioritized", "shouldDeprioritizeForLogoutBug",
			"hasMoved", "hasChangedTargetId", "isEntranceInValidChunk"))
		{
			Object set = call(located, flag);
			// The deprioritising rules moved from the located entrance to its definition.
			if (set == null) set = call(definition, flag);
			// Versions without the method highlight every entrance.
			if (set == null && flag.equals("canHighlight")) set = true;
			if (Boolean.TRUE.equals(set)) text.append(' ').append(flag);
		}
		for (String flag : List.of("isClosest", "isDebug", "isBossInstanced", "isEscapeCrystalDisabled", "isLogoutBugPossible"))
		{
			Object set = call(definition, flag);
			// Whether a boss is only dangerous in its instance moved from its entrance to its area.
			if (set == null && flag.equals("isBossInstanced")) set = call(ownerArea(definition), "isOnlyInInstance");
			if (Boolean.TRUE.equals(set)) text.append(' ').append(flag.substring(2));
		}
		return text.toString();
	}

	/** The table entry an entrance belongs to, or null. */
	private Object ownerArea(Object definition)
	{
		if (definition == null || regionEntries == null) return null;
		for (Object region : regionEntries)
		{
			if (callFirst(region, "getEntrance", "getRegionEntrance") == definition) return region;
		}
		return null;
	}

	/** The boss an entrance belongs to, or the region that lists it when it belongs to no boss. */
	private String owner(Object definition)
	{
		if (definition == null) return "none";
		if (encounters != null)
		{
			Object encounter = callStatic(encounters, "forEntrance", definition);
			if (encounter != null) return String.valueOf(callFirst(encounter, "getName", "getRegionName"));
		}
		if (regionEntries != null)
		{
			for (Object region : regionEntries)
			{
				if (callFirst(region, "getEntrance", "getRegionEntrance") == definition)
				{
					return String.valueOf(callFirst(region, "getName", "getRegionName")).replaceFirst(" Entrance$", "");
				}
			}
		}
		return "unowned";
	}

	static Object call(Object owner, String method)
	{
		if (owner == null) return null;
		for (Class<?> c = owner.getClass(); c != null; c = c.getSuperclass())
		{
			try
			{
				Method m = c.getDeclaredMethod(method);
				m.setAccessible(true);
				return m.invoke(owner);
			}
			catch (NoSuchMethodException ignored)
			{
				// Try the superclass.
			}
			catch (ReflectiveOperationException e)
			{
				return "<threw " + Session.describe(e.getCause() != null ? e.getCause() : e) + ">";
			}
		}
		return null;
	}

	/**
	 * Calls the first of these methods the owner has, for a method renamed between versions, such as an area's
	 * getName, which was getRegionName.
	 */
	static Object callFirst(Object owner, String... methods)
	{
		if (owner == null) return null;
		for (String method : methods)
		{
			for (Class<?> c = owner.getClass(); c != null; c = c.getSuperclass())
			{
				try
				{
					c.getDeclaredMethod(method);
					return call(owner, method);
				}
				catch (NoSuchMethodException ignored)
				{
					// Try the superclass, then the next name.
				}
			}
		}
		return null;
	}

	static Object callStatic(Class<?> type, String method, Object argument)
	{
		for (Method m : type.getDeclaredMethods())
		{
			if (!m.getName().equals(method) || m.getParameterCount() != 1 || !Modifier.isStatic(m.getModifiers())) continue;
			if (!m.getParameterTypes()[0].isInstance(argument)) continue;
			try
			{
				m.setAccessible(true);
				return m.invoke(null, argument);
			}
			catch (ReflectiveOperationException e)
			{
				return null;
			}
		}
		return null;
	}

	static int naturalCompare(String a, String b)
	{
		boolean aNumber = a.matches("-?\\d+");
		boolean bNumber = b.matches("-?\\d+");
		if (aNumber && bNumber) return Long.compare(Long.parseLong(a), Long.parseLong(b));
		return a.compareTo(b);
	}

	// ---- Behaviour ----

	static String describeMenuEntry(MenuEntry entry)
	{
		StringBuilder text = new StringBuilder();
		text.append(entry.getOption()).append('|').append(entry.getTarget()).append('|').append(describe(entry.getType()))
			.append('|').append(entry.getIdentifier());
		if (entry.isDeprioritized()) text.append("|deprioritized");
		return text.toString();
	}

	private void render(Map<String, String> values)
	{
		// Overlays that share a role are drawn together, in registration order, each with its own graphics as
		// RuneLite's overlay renderer gives it.
		Map<String, List<Overlay>> byRole = new TreeMap<>();
		for (Overlay overlay : session.overlays) byRole.computeIfAbsent(Roles.overlay(overlay), k -> new ArrayList<>()).add(overlay);
		for (Map.Entry<String, List<Overlay>> group : byRole.entrySet())
		{
			String role = group.getKey();
			if (Roles.UNCOMPARED_RENDERS.contains(role)) continue;
			Arrays.fill(((DataBufferInt) canvas.getRaster().getDataBuffer()).getData(), 0);
			session.outlines.clear();
			Set<String> results = new LinkedHashSet<>();
			for (Overlay overlay : group.getValue())
			{
				Graphics2D graphics = canvas.createGraphics();
				try
				{
					if (overlay instanceof WidgetItemOverlay) results.add(renderItems((WidgetItemOverlay) overlay, graphics));
					else
					{
						Dimension size = overlay.render(graphics);
						results.add(size == null ? "nothing" : size.width + "x" + size.height);
						// RuneLite's overlay renderer places the overlay; here every panel sits at the top left.
						overlay.getBounds().setBounds(0, 0, size == null ? 0 : size.width, size == null ? 0 : size.height);
					}
				}
				catch (Throwable thrown)
				{
					results.add("threw " + Session.describe(thrown));
				}
				finally
				{
					graphics.dispose();
				}
				if (overlay instanceof OverlayPanel) values.put("render." + role + ".text", panelText((OverlayPanel) overlay));
				if (!overlay.getMenuEntries().isEmpty())
				{
					values.put("render." + role + ".menu", overlay.getMenuEntries().stream()
						.map(e -> e.getOption() + "|" + e.getTarget() + "|" + describe(e.getMenuAction())).collect(Collectors.joining(" / ")));
				}
			}
			values.put("render." + role, String.join(" + ", results));
			if (!session.outlines.isEmpty()) values.put("render." + role + ".outlines", String.join(" / ", session.outlines));
			values.put("pixels." + role, imageHash(canvas));
			dumpImage(role);
		}
	}

	/**
	 * Item overlays draw through RuneLite's widget item internals, which the fake does not build, so each held
	 * item is drawn directly in an inventory slot or an equipment slot instead.
	 */
	private String renderItems(WidgetItemOverlay overlay, Graphics2D graphics)
	{
		int drawn = 0;
		int slot = 0;
		for (int containerId : new int[]{net.runelite.api.gameval.InventoryID.INV, net.runelite.api.gameval.InventoryID.WORN})
		{
			net.runelite.api.ItemContainer container = session.game.container(containerId);
			if (container == null) continue;
			for (net.runelite.api.Item item : container.getItems())
			{
				Rectangle bounds = new Rectangle(20 + (slot % 4) * 42, 20 + (slot / 4) * 36, 36, 32);
				slot++;
				net.runelite.api.widgets.Widget widget = Stubs.deep(net.runelite.api.widgets.Widget.class, "slot" + slot);
				overlay.renderItemOverlay(graphics, item.getId(), new net.runelite.api.widgets.WidgetItem(item.getId(), 1, bounds, widget, bounds));
				drawn++;
			}
		}
		return drawn == 0 ? "no items" : drawn + " items";
	}

	/** What a side panel shows: its labels, buttons, fields and spinner values, in layout order. */
	private static String panelContents(java.awt.Container panel)
	{
		List<String> parts = new ArrayList<>();
		collect(panel, parts);
		return String.join(" | ", parts);
	}

	private static void collect(java.awt.Component component, List<String> parts)
	{
		if (!component.isVisible()) return;
		if (component instanceof javax.swing.JSpinner) parts.add("[" + ((javax.swing.JSpinner) component).getValue() + "]");
		else if (component instanceof javax.swing.text.JTextComponent)
		{
			String text = ((javax.swing.text.JTextComponent) component).getText();
			if (!text.isEmpty()) parts.add("'" + text + "'");
		}
		else if (component instanceof javax.swing.JLabel)
		{
			String text = ((javax.swing.JLabel) component).getText();
			if (text != null && !text.isEmpty()) parts.add(text);
		}
		else if (component instanceof javax.swing.AbstractButton)
		{
			String text = ((javax.swing.AbstractButton) component).getText();
			if (text != null && !text.isEmpty()) parts.add("(" + text + ")");
		}
		else if (component instanceof javax.swing.JComboBox)
		{
			parts.add("<" + ((javax.swing.JComboBox<?>) component).getSelectedItem() + ">");
		}
		if (component instanceof javax.swing.JSpinner || component instanceof javax.swing.JComboBox) return;
		if (component instanceof java.awt.Container)
		{
			for (java.awt.Component child : ((java.awt.Container) component).getComponents()) collect(child, parts);
		}
	}

	/**
	 * A panel component's property, through its getter or, when it has none, its field. RuneLite's
	 * {@code LineComponent} has setters but no getters, so reading getters alone saw no text at all.
	 */
	static Object property(Object owner, String name)
	{
		Object value = call(owner, "get" + Character.toUpperCase(name.charAt(0)) + name.substring(1));
		if (value != null) return value;
		for (Class<?> c = owner.getClass(); c != null && c != Object.class; c = c.getSuperclass())
		{
			try
			{
				java.lang.reflect.Field field = c.getDeclaredField(name);
				field.setAccessible(true);
				return field.get(owner);
			}
			catch (NoSuchFieldException ignored)
			{
				// Try the superclass.
			}
			catch (IllegalAccessException e)
			{
				return null;
			}
		}
		return null;
	}

	private static String panelText(OverlayPanel panel)
	{
		List<String> lines = new ArrayList<>();
		for (Object child : panel.getPanelComponent().getChildren())
		{
			List<String> parts = new ArrayList<>();
			for (String name : List.of("text", "left", "right"))
			{
				Object text = property(child, name);
				if (text != null && !String.valueOf(text).isEmpty()) parts.add(String.valueOf(text));
			}
			for (String name : List.of("color", "leftColor", "rightColor"))
			{
				Object colour = property(child, name);
				if (colour instanceof Color) parts.add(describe(colour));
			}
			lines.add(child.getClass().getSimpleName() + "(" + String.join(", ", parts) + ")");
		}
		return String.join(" / ", lines);
	}

	private int step;

	/** With DIFFERENTIAL_IMAGES set to a folder, saves every overlay drawing that drew something, for comparing by eye. */
	private void dumpImage(String role)
	{
		String folder = System.getenv("DIFFERENTIAL_IMAGES");
		if (folder == null) return;
		int[] pixels = ((DataBufferInt) canvas.getRaster().getDataBuffer()).getData();
		if (Arrays.stream(pixels).allMatch(p -> p == 0)) return;
		try
		{
			java.io.File file = new java.io.File(folder, session.version.name().replaceAll("[^A-Za-z0-9]+", "_") + "-" + step + "-" + role + ".png");
			file.getParentFile().mkdirs();
			javax.imageio.ImageIO.write(canvas, "png", file);
		}
		catch (java.io.IOException e)
		{
			throw new IllegalStateException(e);
		}
	}

	static String imageHash(java.awt.Image image)
	{
		if (!(image instanceof BufferedImage)) return image == null ? "none" : "unreadable";
		BufferedImage buffered = (BufferedImage) image;
		int[] pixels = buffered.getRGB(0, 0, buffered.getWidth(), buffered.getHeight(), null, 0, buffered.getWidth());
		long lit = Arrays.stream(pixels).filter(p -> (p >>> 24) != 0).count();
		return buffered.getWidth() + "x" + buffered.getHeight() + "/" + lit + "/" + Integer.toHexString(Arrays.hashCode(pixels));
	}
}
