package com.escapecrystalnotify.recorder;

import com.google.inject.Provides;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import javax.inject.Inject;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.TileObject;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.CommandExecuted;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.PlayerDespawned;
import net.runelite.api.events.PlayerSpawned;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.events.WorldViewLoaded;
import net.runelite.api.events.WorldViewUnloaded;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.RuneLite;
import net.runelite.client.RuneLiteProperties;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.input.KeyManager;
import net.runelite.client.util.HotkeyListener;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

/**
 * Records what the real client sends, so the differential suite's fake client can be checked against it. Loaded
 * only by the dev launcher in src/test, never shipped. It writes the events Escape Crystal Notify subscribes to, in
 * the order they arrive, with the game state and the values of the client calls the plugin makes. See
 * docs/differential-tests.md, "Recording the real client".
 *
 * <p>Start and stop with the "Recording" setting, or in game with {@code ::rec start <name>}, {@code ::rec stop}
 * and {@code ::rec mark <text>}. A rolling buffer keeps the last minute or so all the time; {@code ::rec save <name>}
 * or the save hotkey writes it out, for something that happens without warning.
 */
@PluginDescriptor(
	name = "Escape Crystal Recorder",
	description = "Records client events for the differential suite (development only)",
	tags = {"escape", "crystal", "developer"}
)
public class ClientRecorderPlugin extends Plugin
{
	/** The varbits the plugin reads, by name, so their changes are written instead of counted. */
	private static final int[] PLUGIN_VARBITS = {
		VarbitID.IRONMAN,
		VarbitID.CUTSCENE_STATUS,
		VarbitID.HOLDING_INVENTORY_CONTAINS_TELEPORT_CRYSTAL,
		VarbitID.HOLDING_INVENTORY_LOCATION,
		VarbitID.RAIDS_CLIENT_PROGRESS,
		VarbitID.RAIDS_TIMER,
		VarbitID.TELEPORT_CRYSTAL_AFK_DELAY,
		VarbitID.TELEPORT_CRYSTAL_AFK_MODE,
		VarbitID.TELEPORT_CRYSTAL_ROL,
		VarbitID.WESTERN_DIARY_ELITE_COMPLETE,
		VarbitID.ZULRAH_REVIVE,
	};
	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(ClientRecorderPlugin.class);
	private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ClientRecorderConfig config;

	private RecordingLog recording;
	private Path file;
	private RollingBuffer bufferLines;
	private RecordingLog buffer;
	private final long startNanos = System.nanoTime();
	private final Map<Integer, String> watchedVarbits = new LinkedHashMap<>();
	private final Set<Integer> watchedIds = new HashSet<>();
	private int radius;
	private boolean allVarbits;

	@Inject
	private KeyManager keyManager;

	private final HotkeyListener saveHotkey = new HotkeyListener(() -> config.saveBufferHotkey())
	{
		@Override
		public void hotkeyPressed()
		{
			clientThread.invoke(() -> saveBuffer(config.name()));
		}
	};

	@Provides
	ClientRecorderConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ClientRecorderConfig.class);
	}

	@Override
	protected void startUp()
	{
		// A recording never resumes from an earlier run of the client.
		configManager.setConfiguration(ClientRecorderConfig.GROUP, ClientRecorderConfig.RECORDING, false);
		readSettings();
		startBuffer();
		keyManager.registerKeyListener(saveHotkey);
	}

	@Override
	protected void shutDown()
	{
		keyManager.unregisterKeyListener(saveHotkey);
		clientThread.invoke(() ->
		{
			stop();
			buffer = null;
			bufferLines = null;
		});
	}

	// ---- Starting and stopping ----

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!ClientRecorderConfig.GROUP.equals(event.getGroup())) return;
		// The settings panel changes these on the Swing thread; events are written on the client thread.
		String key = event.getKey();
		boolean on = Boolean.parseBoolean(event.getNewValue());
		clientThread.invoke(() ->
		{
			if (ClientRecorderConfig.RECORDING.equals(key))
			{
				if (on) start();
				else stop();
				return;
			}
			if (ClientRecorderConfig.NAME.equals(key)) return;
			readSettings();
			if (ClientRecorderConfig.BUFFER_SECONDS.equals(key)) startBuffer();
		});
	}

	@Subscribe
	public void onCommandExecuted(CommandExecuted event)
	{
		if (!event.getCommand().equalsIgnoreCase("rec")) return;
		String[] args = event.getArguments();
		String action = args.length == 0 ? "" : args[0].toLowerCase();
		String rest = String.join(" ", java.util.Arrays.copyOfRange(args, Math.min(1, args.length), args.length));
		switch (action)
		{
			case "start":
				if (!rest.isEmpty()) configManager.setConfiguration(ClientRecorderConfig.GROUP, ClientRecorderConfig.NAME, rest);
				configManager.setConfiguration(ClientRecorderConfig.GROUP, ClientRecorderConfig.RECORDING, true);
				break;
			case "stop":
				configManager.setConfiguration(ClientRecorderConfig.GROUP, ClientRecorderConfig.RECORDING, false);
				break;
			case "save":
				saveBuffer(rest.isEmpty() ? config.name() : rest);
				break;
			case "mark":
				if (recording != null) recording.comment("mark " + rest);
				if (buffer != null) buffer.comment("mark " + rest);
				say(recording == null && buffer == null ? "Not recording." : "Marked: " + rest);
				break;
			default:
				say((recording == null ? "Not recording" : "Recording to " + file)
					+ (bufferLines == null ? "; no rolling buffer." : "; rolling buffer holds " + bufferLines.size() + " lines.")
					+ " ::rec start <name>, stop, save <name>, mark <text>");
		}
	}

	private void start()
	{
		if (recording != null) return;
		try
		{
			file = newFile(config.name());
			recording = new RecordingLog(RecordingLog.to(Files.newBufferedWriter(file, StandardCharsets.UTF_8)));
		}
		catch (IOException e)
		{
			LOGGER.warn("Could not start a recording", e);
			say("Could not start a recording: " + e.getMessage());
			return;
		}
		header(recording, "recording");
		write(recording, "start " + probes());
		say("Recording to " + file);
	}

	private void stop()
	{
		if (recording == null) return;
		write(recording, "stop " + probes());
		try
		{
			recording.close();
		}
		catch (IOException e)
		{
			LOGGER.warn("Could not finish the recording", e);
		}
		recording = null;
		say("Saved " + file);
	}

	/** Starts the rolling buffer afresh, or turns it off when its window is zero. */
	private void startBuffer()
	{
		int seconds = config.bufferSeconds();
		if (seconds <= 0)
		{
			buffer = null;
			bufferLines = null;
			return;
		}
		bufferLines = new RollingBuffer(seconds * 1_000_000_000L, System::nanoTime);
		buffer = new RecordingLog(bufferLines);
	}

	/** Saves what the rolling buffer holds as a recording of its own; the buffer carries on. */
	private void saveBuffer(String name)
	{
		if (buffer == null)
		{
			say("The rolling buffer is off; set how many seconds it keeps.");
			return;
		}
		write(buffer, "save " + probes());
		buffer.flushCounts();
		try
		{
			Path saved = newFile(name + "-buffer");
			try (java.io.Writer out = Files.newBufferedWriter(saved, StandardCharsets.UTF_8))
			{
				RecordingLog head = new RecordingLog(RecordingLog.to(out));
				header(head, "the last " + config.bufferSeconds() + " seconds of the rolling buffer");
				head.flushCounts();
				bufferLines.saveTo(out);
			}
			say("Saved the last " + config.bufferSeconds() + " seconds to " + saved);
		}
		catch (IOException e)
		{
			LOGGER.warn("Could not save the rolling buffer", e);
			say("Could not save the rolling buffer: " + e.getMessage());
		}
	}

	private Path newFile(String name) throws IOException
	{
		String safe = name.trim().replaceAll("[^A-Za-z0-9._-]+", "-");
		if (safe.isEmpty()) safe = "recording";
		Path folder = folder();
		Files.createDirectories(folder);
		return folder.resolve(safe + "-" + LocalDateTime.now().format(FILE_TIME) + ".log");
	}

	private void header(RecordingLog target, String what)
	{
		target.comment("Escape Crystal Notify client recording: " + config.name() + ", " + what);
		target.comment("runelite " + RuneLiteProperties.getVersion() + ", written " + LocalDateTime.now()
			+ ", +ms counts from when the recorder started");
		target.comment("radius " + radius + ", watched ids " + watchedIds + ", varbits " + watchedVarbits.values()
			+ (allVarbits ? ", every varbit" : ""));
	}

	private void readSettings()
	{
		radius = config.radius();
		allVarbits = config.allVarbits();
		watchedIds.clear();
		watchedIds.addAll(parseIds(config.watchedIds()));
		watchedVarbits.clear();
		Set<Integer> varbits = new HashSet<>(parseIds(config.watchedVarbits()));
		for (int id : PLUGIN_VARBITS) varbits.add(id);
		Map<Integer, String> names = varbitNames(varbits);
		for (int id : varbits) watchedVarbits.put(id, names.getOrDefault(id, String.valueOf(id)));
	}

	/**
	 * Where recordings go: {@code -Drecorder.dir}, else {@code src/test/client-recordings} when the client was
	 * started from the project, else the RuneLite folder. Not under {@code src/test/resources}, which would put
	 * every recording on the tests' class path.
	 */
	private static Path folder()
	{
		String property = System.getProperty("recorder.dir");
		if (property != null) return Paths.get(property);
		Path project = Paths.get("src", "test");
		if (Files.isDirectory(project)) return project.resolve("client-recordings");
		return new File(RuneLite.RUNELITE_DIR, "escape-crystal-recordings").toPath();
	}

	static Set<Integer> parseIds(String text)
	{
		Set<Integer> ids = new HashSet<>();
		for (String part : text.split(","))
		{
			String trimmed = part.trim();
			if (trimmed.isEmpty()) continue;
			try
			{
				ids.add(Integer.parseInt(trimmed));
			}
			catch (NumberFormatException ignored)
			{
				// Not an ID; skipped.
			}
		}
		return ids;
	}

	private static Map<Integer, String> varbitNames(Set<Integer> ids)
	{
		Map<Integer, String> names = new LinkedHashMap<>();
		for (Field field : VarbitID.class.getFields())
		{
			if (!Modifier.isStatic(field.getModifiers()) || field.getType() != int.class) continue;
			try
			{
				int value = field.getInt(null);
				if (ids.contains(value)) names.putIfAbsent(value, field.getName());
			}
			catch (IllegalAccessException ignored)
			{
				// Public constants; not reached.
			}
		}
		return names;
	}

	private void say(String message)
	{
		clientThread.invoke(() -> client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", "[recorder] " + message, null));
	}

	// ---- Writing ----

	private boolean writing()
	{
		return recording != null || buffer != null;
	}

	private void line(String text)
	{
		if (!writing()) return;
		if (recording != null) write(recording, text);
		if (buffer != null) write(buffer, text);
	}

	private void write(RecordingLog target, String text)
	{
		target.context(context());
		target.line(String.format("t=%d c=%d +%dms", client.getTickCount(), client.getGameCycle(),
			(System.nanoTime() - startNanos) / 1_000_000), text);
	}

	private void count(String label)
	{
		if (!writing()) return;
		String context = context();
		for (RecordingLog target : new RecordingLog[]{recording, buffer})
		{
			if (target == null) continue;
			target.context(context);
			target.count(label);
		}
	}

	/** The game state and where the player is, as the plugin would read them. */
	private String context()
	{
		StringBuilder text = new StringBuilder("state=").append(client.getGameState());
		Player player = client.getLocalPlayer();
		if (player == null) text.append(" player=none");
		else
		{
			WorldPoint raw = player.getWorldLocation();
			text.append(" player=").append(point(raw));
			LocalPoint local = player.getLocalLocation();
			if (local != null && client.isInInstancedRegion())
			{
				WorldPoint real = WorldPoint.fromLocalInstance(client, local);
				text.append(" real=").append(point(real));
				raw = real;
			}
			text.append(" region=").append(raw.getRegionID());
		}
		if (client.isInInstancedRegion()) text.append(" instance");
		text.append(" world=").append(client.getWorld());
		return text.toString();
	}

	/** What the plugin reads when the game state changes: its varbits and whether its containers exist. */
	private String probes()
	{
		StringJoiner text = new StringJoiner(" ");
		Player player = client.getLocalPlayer();
		text.add("localPlayer=" + (player == null ? "none" : "yes"));
		text.add("inv=" + containerText(client.getItemContainer(InventoryID.INV)));
		text.add("worn=" + containerText(client.getItemContainer(InventoryID.WORN)));
		StringJoiner varbits = new StringJoiner(",", "varbits={", "}");
		watchedVarbits.forEach((id, name) -> varbits.add(name + "=" + client.getVarbitValue(id)));
		text.add(varbits.toString());
		text.add("worldTypes=" + client.getWorldType());
		return text.toString();
	}

	private static String containerText(ItemContainer container)
	{
		if (container == null) return "null";
		StringJoiner items = new StringJoiner(",", "[", "]");
		for (Item item : container.getItems()) if (item.getId() != -1) items.add(String.valueOf(item.getId()));
		return "slots=" + container.size() + items;
	}

	private static String point(WorldPoint point)
	{
		return point == null ? "null" : point.getX() + "," + point.getY() + "," + point.getPlane();
	}

	// ---- Time ----

	@Subscribe
	public void onGameTick(GameTick event)
	{
		Player player = client.getLocalPlayer();
		line("GameTick idle=" + client.getKeyboardIdleTicks() + "/" + client.getMouseIdleTicks()
			+ (player == null ? "" : " hp=" + player.getHealthScale() + "/" + player.getHealthRatio() + " anim=" + player.getAnimation()));
		if (recording != null) recording.flush();
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		count("ClientTick");
	}

	@Subscribe
	public void onBeforeRender(BeforeRender event)
	{
		count("BeforeRender");
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		line("GameStateChanged " + event.getGameState() + " " + probes());
	}

	// ---- Varbits and items ----

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		String name = watchedVarbits.get(event.getVarbitId());
		if (name == null && !allVarbits)
		{
			count(event.getVarbitId() == -1 ? "VarpChanged" : "VarbitChanged");
			return;
		}
		line("VarbitChanged varbit=" + (name == null ? event.getVarbitId() : name) + " varp=" + event.getVarpId()
			+ " value=" + event.getValue());
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		int id = event.getContainerId();
		if (id != InventoryID.INV && id != InventoryID.WORN)
		{
			count("ItemContainerChanged");
			return;
		}
		line("ItemContainerChanged " + (id == InventoryID.INV ? "inv" : "worn") + " " + containerText(event.getItemContainer()));
	}

	// ---- Scene objects ----

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		object("GameObjectSpawned", event.getGameObject());
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		object("GameObjectDespawned", event.getGameObject());
	}

	@Subscribe
	public void onWallObjectSpawned(WallObjectSpawned event)
	{
		object("WallObjectSpawned", event.getWallObject());
	}

	@Subscribe
	public void onWallObjectDespawned(WallObjectDespawned event)
	{
		object("WallObjectDespawned", event.getWallObject());
	}

	@Subscribe
	public void onDecorativeObjectSpawned(DecorativeObjectSpawned event)
	{
		object("DecorativeObjectSpawned", event.getDecorativeObject());
	}

	@Subscribe
	public void onDecorativeObjectDespawned(DecorativeObjectDespawned event)
	{
		object("DecorativeObjectDespawned", event.getDecorativeObject());
	}

	@Subscribe
	public void onGroundObjectSpawned(GroundObjectSpawned event)
	{
		object("GroundObjectSpawned", event.getGroundObject());
	}

	@Subscribe
	public void onGroundObjectDespawned(GroundObjectDespawned event)
	{
		object("GroundObjectDespawned", event.getGroundObject());
	}

	/** Writes an object near the player or with a watched ID, with its tiles; counts the rest. */
	private void object(String label, TileObject object)
	{
		if (!writing()) return;
		WorldPoint at = object.getWorldLocation();
		if (!watchedIds.contains(object.getId()) && !nearPlayer(at))
		{
			count(label);
			return;
		}
		StringBuilder text = new StringBuilder(label).append(" id=").append(object.getId()).append(" at=").append(point(at));
		if (object instanceof GameObject)
		{
			GameObject game = (GameObject) object;
			net.runelite.api.Point min = game.getSceneMinLocation();
			net.runelite.api.Point max = game.getSceneMaxLocation();
			if (min != null && max != null)
			{
				text.append(" scene=").append(min.getX()).append(',').append(min.getY())
					.append("..").append(max.getX()).append(',').append(max.getY());
			}
		}
		line(text.toString());
	}

	private boolean nearPlayer(WorldPoint at)
	{
		Player player = client.getLocalPlayer();
		if (player == null || at == null) return false;
		WorldPoint here = player.getWorldLocation();
		return here.getPlane() == at.getPlane()
			&& Math.max(Math.abs(here.getX() - at.getX()), Math.abs(here.getY() - at.getY())) <= radius;
	}

	// ---- Actors ----

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		line("NpcSpawned " + npc(event.getNpc()));
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		line("NpcDespawned " + npc(event.getNpc()));
	}

	@Subscribe
	public void onNpcChanged(NpcChanged event)
	{
		NPCComposition old = event.getOld();
		line("NpcChanged " + npc(event.getNpc()) + " old=" + (old == null ? "null" : old.getId()));
	}

	private static String npc(NPC npc)
	{
		return "id=" + npc.getId() + " index=" + npc.getIndex() + " name=" + npc.getName()
			+ " at=" + point(npc.getWorldLocation()) + " view=" + (npc.getWorldView() == null ? "null" : npc.getWorldView().getId());
	}

	@Subscribe
	public void onPlayerSpawned(PlayerSpawned event)
	{
		if (event.getPlayer() == client.getLocalPlayer()) line("PlayerSpawned local");
		else count("PlayerSpawned");
	}

	@Subscribe
	public void onPlayerDespawned(PlayerDespawned event)
	{
		if (event.getPlayer() == client.getLocalPlayer()) line("PlayerDespawned local");
		else count("PlayerDespawned");
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		if (event.getActor() == client.getLocalPlayer()) line("AnimationChanged local anim=" + event.getActor().getAnimation());
		else count("AnimationChanged");
	}

	// ---- Menus and interfaces ----

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		count("MenuEntryAdded");
	}

	@Subscribe
	public void onPostMenuSort(PostMenuSort event)
	{
		count("PostMenuSort");
	}

	@Subscribe
	public void onMenuOpened(MenuOpened event)
	{
		StringJoiner text = new StringJoiner(" | ", "MenuOpened ", "");
		for (MenuEntry entry : event.getMenuEntries()) text.add(entry(entry));
		line(text.toString());
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		line("MenuOptionClicked " + entry(event.getMenuEntry()));
	}

	private static String entry(MenuEntry entry)
	{
		String text = entry.getOption() + "/" + entry.getTarget() + " type=" + entry.getType() + " id=" + entry.getIdentifier()
			+ " p0=" + entry.getParam0() + " p1=" + entry.getParam1();
		NPC npc = entry.getNpc();
		if (npc != null) text += " npc=" + npc.getId() + "#" + npc.getIndex();
		if (entry.getWidget() != null) text += " widget=" + entry.getWidget().getId();
		return text;
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		line("WidgetLoaded group=" + event.getGroupId());
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		line("WidgetClosed group=" + event.getGroupId() + (event.isUnload() ? " unload" : ""));
	}

	@Subscribe
	public void onWorldViewLoaded(WorldViewLoaded event)
	{
		line("WorldViewLoaded id=" + event.getWorldView().getId());
	}

	@Subscribe
	public void onWorldViewUnloaded(WorldViewUnloaded event)
	{
		line("WorldViewUnloaded id=" + event.getWorldView().getId());
	}
}
