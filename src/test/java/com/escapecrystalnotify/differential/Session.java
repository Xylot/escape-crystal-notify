package com.escapecrystalnotify.differential;

import com.escapecrystalnotify.testing.Stubs;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;
import com.google.inject.name.Named;
import com.google.inject.testing.fieldbinder.Bind;
import com.google.inject.testing.fieldbinder.BoundFieldModule;
import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.game.chatbox.ChatboxTextInput;
import net.runelite.client.input.KeyListener;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.infobox.InfoBox;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import net.runelite.client.util.AsyncBufferedImage;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

/**
 * One plugin instance of one version, built through Guice the way RuneLite builds it, with every RuneLite
 * service replaced by a recording stand-in. Events go to the plugin's {@code @Subscribe} methods (and to
 * anything the plugin registers on the event bus) in priority order, exactly as the event bus would call them.
 */
public final class Session implements AutoCloseable
{
	final PluginVersion version;
	final FakeGame game;
	final Settings settings;
	final boolean developerMode;
	final Plugin plugin;
	final Class<?> configType;

	/** What the plugin did during the current step: notifications, config writes, overlays added and so on. */
	final List<String> outputs = new ArrayList<>();
	/** Exceptions the plugin threw during the current step, by handler. */
	final Map<String, String> errors = new LinkedHashMap<>();
	/** Outline calls made while overlays render. */
	final List<String> outlines = new ArrayList<>();

	final List<Overlay> overlays = new ArrayList<>();
	final List<InfoBox> infoBoxes = new ArrayList<>();
	final List<NavigationButton> navigation = new ArrayList<>();
	final List<KeyListener> keyListeners = new ArrayList<>();
	final List<Object> subscribers = new ArrayList<>();
	private final Deque<Object> clientThreadQueue = new ArrayDeque<>();
	final Map<String, FakeGame.Entity> named = new HashMap<>();

	public Session(PluginVersion version, FakeGame game, Settings settings, boolean developerMode) throws Exception
	{
		this(version, game, settings, developerMode, binder -> {});
	}

	/**
	 * As above, with more bindings for the plugin's injector, such as an area table of the test's own. Only for a
	 * version loaded with {@link PluginVersion#current()}, whose classes the caller can name.
	 */
	public Session(PluginVersion version, FakeGame game, Settings settings, boolean developerMode, Module extra) throws Exception
	{
		this.version = version;
		this.game = game;
		this.settings = settings;
		this.developerMode = developerMode;
		this.configType = version.load(PluginVersion.CONFIG);
		game.setRecorder(outputs::add);
		Class<?> pluginType = version.load(PluginVersion.PLUGIN);

		Object config = settings.configProxy(configType);
		ClientThread clientThread = clientThread();
		ConfigManager configManager = configManager(config);
		Services services = new Services();
		services.client = game.client();
		services.clientThread = clientThread;
		services.configManager = configManager;
		services.notifier = notifier();
		services.overlayManager = overlayManager();
		services.infoBoxManager = infoBoxManager();
		services.clientToolbar = clientToolbar();
		services.chatboxPanelManager = chatbox();
		services.itemManager = itemManager(clientThread);
		services.keyManager = keyManager();
		services.eventBus = eventBus();
		services.modelOutlineRenderer = outlineRenderer();
		services.developerMode = developerMode;
		services.clock = game.clock();

		// The config interface is loaded per version, so it cannot be a typed @Bind field.
		Injector injector = Guice.createInjector(BoundFieldModule.of(services), binder -> bindConfig(binder, configType, config), extra);
		this.plugin = (Plugin) injector.getInstance(pluginType);
		subscribers.add(plugin);
		run("startUp", () -> invokeLifecycle("startUp"));
		flush();
	}

	@SuppressWarnings("unchecked")
	private static <T> void bindConfig(com.google.inject.Binder binder, Class<T> type, Object config)
	{
		binder.bind(type).toInstance((T) config);
	}

	/** Every RuneLite service the plugin can inject, as RuneLite's own plugin tests bind them. */
	static final class Services
	{
		@Bind Client client;
		@Bind ClientThread clientThread;
		@Bind ConfigManager configManager;
		@Bind Notifier notifier;
		@Bind OverlayManager overlayManager;
		@Bind InfoBoxManager infoBoxManager;
		@Bind ClientToolbar clientToolbar;
		@Bind ChatboxPanelManager chatboxPanelManager;
		@Bind ItemManager itemManager;
		@Bind KeyManager keyManager;
		@Bind EventBus eventBus;
		@Bind ModelOutlineRenderer modelOutlineRenderer;
		@Bind MouseManager mouseManager = mock(MouseManager.class);
		@Bind SpriteManager spriteManager = mock(SpriteManager.class);
		@Bind TooltipManager tooltipManager = mock(TooltipManager.class);
		@Bind SkillIconManager skillIconManager = mock(SkillIconManager.class);
		@Bind RuneLiteConfig runeLiteConfig = Stubs.deep(RuneLiteConfig.class, "runeliteConfig");
		@Bind ScheduledExecutorService executor = mock(ScheduledExecutorService.class);
		@Bind @Named("developerMode") boolean developerMode;
		/** The fake game's clock, for a version that injects one instead of reading the system time. */
		@Bind java.time.Clock clock;
	}

	// ---- Driving the plugin ----

	/** Sends an event to every subscriber, recording any exception under the handler's name. */
	public void post(Object event)
	{
		List<Object[]> calls = new ArrayList<>();
		for (Object subscriber : List.copyOf(subscribers))
		{
			for (Method method : handlers(subscriber.getClass(), event.getClass())) calls.add(new Object[]{subscriber, method});
		}
		calls.sort(Comparator.comparingDouble((Object[] call) -> -((Method) call[1]).getAnnotation(Subscribe.class).priority()));
		for (Object[] call : calls)
		{
			Method method = (Method) call[1];
			run(method.getName(), () -> method.invoke(call[0], event));
		}
	}

	public void shutDown()
	{
		run("shutDown", () -> invokeLifecycle("shutDown"));
		flush();
	}

	public void startUp()
	{
		run("startUp", () -> invokeLifecycle("startUp"));
		flush();
	}

	/** Runs everything the plugin queued for the client thread or the Swing thread. */
	public void flush()
	{
		for (int round = 0; round < 10; round++)
		{
			boolean ran = false;
			while (!clientThreadQueue.isEmpty())
			{
				Object task = clientThreadQueue.removeFirst();
				ran = true;
				if (task instanceof Runnable) run("clientThread", ((Runnable) task)::run);
				else if (task instanceof BooleanSupplier)
				{
					BooleanSupplier supplier = (BooleanSupplier) task;
					boolean[] done = {false};
					run("clientThread", () -> done[0] = supplier.getAsBoolean());
					if (!done[0] && round < 9) clientThreadQueue.addLast(task);
				}
			}
			waitForSwing();
			if (!ran) return;
		}
	}

	/**
	 * Waits until the Swing thread has run everything queued before now. A latch with a time limit is used
	 * rather than invokeAndWait, which was seen to miss its wake-up with many scenarios running at once; a
	 * timeout is recorded as an error, so it shows up as a difference instead of hanging the run.
	 */
	private void waitForSwing()
	{
		java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
		SwingUtilities.invokeLater(done::countDown);
		try
		{
			if (!done.await(30, java.util.concurrent.TimeUnit.SECONDS)) errors.merge("swing", "timed out", (a, b) -> a);
		}
		catch (InterruptedException e)
		{
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		}
	}

	public void pressKey(int keyCode)
	{
		java.awt.event.KeyEvent event = keyEvent(java.awt.event.KeyEvent.KEY_PRESSED, keyCode);
		for (KeyListener listener : List.copyOf(keyListeners)) run("keyPressed", () -> listener.keyPressed(event));
	}

	public void releaseKey(int keyCode)
	{
		java.awt.event.KeyEvent event = keyEvent(java.awt.event.KeyEvent.KEY_RELEASED, keyCode);
		for (KeyListener listener : List.copyOf(keyListeners)) run("keyReleased", () -> listener.keyReleased(event));
	}

	private static java.awt.event.KeyEvent keyEvent(int id, int keyCode)
	{
		return new java.awt.event.KeyEvent(new java.awt.Canvas(), id, 0L, 0, keyCode, java.awt.event.KeyEvent.CHAR_UNDEFINED);
	}

	/** Starts a new step: forgets what the previous step produced. */
	public void beginStep()
	{
		outputs.clear();
		errors.clear();
	}

	/** What the plugin did since the step began, such as "notify You are missing an escape crystal!". */
	public List<String> outputs()
	{
		return Collections.unmodifiableList(outputs);
	}

	/** The overlays the plugin has registered, in registration order. */
	public List<Overlay> overlays()
	{
		return Collections.unmodifiableList(overlays);
	}

	/** The info boxes the plugin has added. */
	public List<InfoBox> infoBoxes()
	{
		return Collections.unmodifiableList(infoBoxes);
	}

	/** The model outlines drawn since this was last cleared, one line per draw call. */
	public List<String> outlines()
	{
		return outlines;
	}

	/** The object or NPC spawned under this name, as the plugin sees it. */
	public Object entity(String name)
	{
		FakeGame.Entity entity = named.get(name);
		if (entity == null) throw new IllegalArgumentException("Nothing called " + name + " is spawned");
		return entity.proxy;
	}

	/** The names of every object and NPC spawned and still there. */
	public java.util.Set<String> entityNames()
	{
		return new java.util.TreeSet<>(named.keySet());
	}

	/** The saved settings the plugin reads. */
	public Settings settings()
	{
		return settings;
	}

	/** Exceptions the plugin threw since the step began, by handler. */
	public Map<String, String> errors()
	{
		return Collections.unmodifiableMap(errors);
	}

	@Override
	public void close()
	{
		shutDown();
	}

	interface Action
	{
		void run() throws Throwable;
	}

	void run(String handler, Action action)
	{
		try
		{
			action.run();
		}
		catch (Throwable thrown)
		{
			Throwable cause = thrown instanceof InvocationTargetException ? thrown.getCause() : thrown;
			if (System.getenv("DIFFERENTIAL_DEBUG") != null && !errors.containsKey(handler))
			{
				System.out.println("[" + version + "] " + handler + " threw:");
				cause.printStackTrace(System.out);
			}
			errors.merge(handler, describe(cause), (a, b) -> a);
		}
	}

	/** The exception and the first plugin frame it came from, which stays the same between runs. */
	static String describe(Throwable thrown)
	{
		String where = "";
		for (StackTraceElement frame : thrown.getStackTrace())
		{
			if (frame.getClassName().startsWith("com.escapecrystalnotify.") && !frame.getClassName().contains(".differential."))
			{
				where = " at " + Roles.plainName(frame.getClassName().substring(frame.getClassName().lastIndexOf('.') + 1))
					+ "." + frame.getMethodName();
				break;
			}
		}
		return thrown.getClass().getSimpleName() + where;
	}

	private void invokeLifecycle(String name) throws Exception
	{
		Method method = Plugin.class.getDeclaredMethod(name);
		method.setAccessible(true);
		method.invoke(plugin);
	}

	private final Map<String, List<Method>> resolved = new HashMap<>();
	private Object chatboxDone;
	private final Map<String, Object> profiles = new HashMap<>();
	private Object profile;

	/** Submits text to the chatbox input the plugin opened last, as pressing enter does. */
	@SuppressWarnings("unchecked")
	void submitChatbox(String text)
	{
		Object done = chatboxDone;
		if (done instanceof Predicate)
		{
			run("chatboxDone", () -> outputs.add("chatbox.accepted " + ((Predicate<String>) done).test(text)));
		}
		else if (done instanceof java.util.function.Consumer)
		{
			run("chatboxDone", () -> ((java.util.function.Consumer<String>) done).accept(text));
		}
		else
		{
			outputs.add("chatbox.none");
		}
		flush();
	}

	void switchProfile(String name)
	{
		profile = profiles.computeIfAbsent(name, n -> mock(net.runelite.client.config.ConfigProfile.class, "profile " + n));
	}

	private List<Method> handlers(Class<?> type, Class<?> eventType)
	{
		return resolved.computeIfAbsent(type.getName() + "#" + eventType.getName(), key ->
		{
			List<Method> found = new ArrayList<>();
			for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass())
			{
				for (Method method : c.getDeclaredMethods())
				{
					if (method.getAnnotation(Subscribe.class) == null || method.getParameterCount() != 1) continue;
					if (Modifier.isStatic(method.getModifiers())) continue;
					if (!method.getParameterTypes()[0].isAssignableFrom(eventType)) continue;
					method.setAccessible(true);
					found.add(method);
				}
			}
			return found;
		});
	}

	// ---- Recording services ----

	private ClientThread clientThread()
	{
		ClientThread thread = mock(ClientThread.class);
		doAnswer(call ->
		{
			Object task = call.getArgument(0);
			if (task instanceof Runnable) ((Runnable) task).run();
			else if (task instanceof BooleanSupplier && !((BooleanSupplier) task).getAsBoolean()) clientThreadQueue.addLast(task);
			return null;
		}).when(thread).invoke(any(Runnable.class));
		doAnswer(call ->
		{
			BooleanSupplier task = call.getArgument(0);
			if (!task.getAsBoolean()) clientThreadQueue.addLast(task);
			return null;
		}).when(thread).invoke(any(BooleanSupplier.class));
		doAnswer(call -> clientThreadQueue.offerLast(call.getArgument(0))).when(thread).invokeLater(any(Runnable.class));
		doAnswer(call -> clientThreadQueue.offerLast(call.getArgument(0))).when(thread).invokeLater(any(BooleanSupplier.class));
		doAnswer(call -> clientThreadQueue.offerLast(call.getArgument(0))).when(thread).invokeAtTickEnd(any(Runnable.class));
		return thread;
	}

	private ConfigManager configManager(Object config)
	{
		ConfigManager manager = mock(ConfigManager.class);
		doAnswer(call -> settings.get(call.getArgument(0), call.getArgument(1)))
			.when(manager).getConfiguration(anyString(), anyString());
		doAnswer(call -> settings.get(call.getArgument(0), call.getArgument(1)))
			.when(manager).getRSProfileConfiguration(anyString(), anyString());
		doAnswer(call ->
		{
			String value = settings.get(call.getArgument(0), call.getArgument(1));
			return value == null ? null : Settings.convert(value, (java.lang.reflect.Type) call.getArgument(2));
		}).when(manager).getConfiguration(anyString(), anyString(), any(java.lang.reflect.Type.class));
		doAnswer(call ->
		{
			String value = String.valueOf(call.getArgument(2, Object.class));
			settings.put(call.getArgument(0), call.getArgument(1), value);
			outputs.add("config.set " + call.getArgument(0) + "." + call.getArgument(1) + "=" + value);
			return null;
		}).when(manager).setConfiguration(anyString(), anyString(), any(Object.class));
		doAnswer(call ->
		{
			settings.put(call.getArgument(0), call.getArgument(1), String.valueOf((Object) call.getArgument(2)));
			outputs.add("config.set " + call.getArgument(0) + "." + call.getArgument(1) + "=" + call.getArgument(2));
			return null;
		}).when(manager).setConfiguration(anyString(), anyString(), anyString());
		doAnswer(call ->
		{
			settings.put(call.getArgument(0), call.getArgument(1), null);
			outputs.add("config.unset " + call.getArgument(0) + "." + call.getArgument(1));
			return null;
		}).when(manager).unsetConfiguration(anyString(), anyString());
		doAnswer(call -> config).when(manager).getConfig(any());
		doAnswer(call -> "rsprofile").when(manager).getRSProfileKey();
		switchProfile("default");
		doAnswer(call -> profile).when(manager).getProfile();
		return manager;
	}

	private Notifier notifier()
	{
		Notifier notifier = mock(Notifier.class);
		doAnswer(call ->
		{
			outputs.add("notify " + call.getArgument(0));
			return null;
		}).when(notifier).notify(anyString());
		doAnswer(call ->
		{
			outputs.add("notify " + call.getArgument(0));
			return null;
		}).when(notifier).notify(anyString(), any());
		doAnswer(call ->
		{
			net.runelite.client.config.Notification notification = call.getArgument(0);
			String state = notification == null ? "null" : notification.isEnabled() ? "on" : "off";
			outputs.add("notify[" + state + "] " + call.getArgument(1));
			return null;
		}).when(notifier).notify(any(net.runelite.client.config.Notification.class), anyString());
		return notifier;
	}

	/** True while an overlay with this role is registered; see {@link Roles}. */
	private boolean hasRole(String role)
	{
		return overlays.stream().anyMatch(overlay -> Roles.overlay(overlay).equals(role));
	}

	private OverlayManager overlayManager()
	{
		OverlayManager manager = mock(OverlayManager.class);
		doAnswer(call ->
		{
			Overlay overlay = call.getArgument(0);
			if (overlays.contains(overlay)) return false;
			boolean roleShown = hasRole(Roles.overlay(overlay));
			overlays.add(overlay);
			if (!roleShown) outputs.add("overlay+ " + Roles.overlay(overlay));
			return true;
		}).when(manager).add(any(Overlay.class));
		doAnswer(call ->
		{
			Overlay overlay = call.getArgument(0);
			boolean removed = overlays.remove(overlay);
			if (removed && !hasRole(Roles.overlay(overlay))) outputs.add("overlay- " + Roles.overlay(overlay));
			return removed;
		}).when(manager).remove(any(Overlay.class));
		doAnswer(call ->
		{
			Predicate<Overlay> filter = call.getArgument(0);
			boolean removed = false;
			for (Overlay overlay : List.copyOf(overlays))
			{
				if (!filter.test(overlay)) continue;
				overlays.remove(overlay);
				if (!hasRole(Roles.overlay(overlay))) outputs.add("overlay- " + Roles.overlay(overlay));
				removed = true;
			}
			return removed;
		}).when(manager).removeIf(any());
		return manager;
	}

	private InfoBoxManager infoBoxManager()
	{
		InfoBoxManager manager = mock(InfoBoxManager.class);
		doAnswer(call ->
		{
			InfoBox box = call.getArgument(0);
			infoBoxes.add(box);
			outputs.add("infobox+");
			return null;
		}).when(manager).addInfoBox(any());
		doAnswer(call ->
		{
			boolean removed = infoBoxes.remove((InfoBox) call.getArgument(0));
			if (removed) outputs.add("infobox-");
			return removed;
		}).when(manager).removeInfoBox(any());
		doAnswer(call ->
		{
			Predicate<InfoBox> filter = call.getArgument(0);
			boolean removed = false;
			for (InfoBox box : List.copyOf(infoBoxes))
			{
				if (!filter.test(box)) continue;
				infoBoxes.remove(box);
				outputs.add("infobox-");
				removed = true;
			}
			return removed;
		}).when(manager).removeIf(any());
		doAnswer(call -> new ArrayList<>(infoBoxes)).when(manager).getInfoBoxes();
		return manager;
	}

	private ClientToolbar clientToolbar()
	{
		ClientToolbar toolbar = mock(ClientToolbar.class);
		doAnswer(call ->
		{
			// The client ignores a button that is already shown, so adding one again is not recorded.
			NavigationButton button = call.getArgument(0);
			if (navigation.contains(button)) return null;
			navigation.add(button);
			outputs.add("nav+ " + button.getTooltip());
			return null;
		}).when(toolbar).addNavigation(any());
		doAnswer(call ->
		{
			NavigationButton button = call.getArgument(0);
			if (navigation.remove(button)) outputs.add("nav- " + button.getTooltip());
			return null;
		}).when(toolbar).removeNavigation(any());
		return toolbar;
	}

	private ChatboxPanelManager chatbox()
	{
		ChatboxPanelManager manager = mock(ChatboxPanelManager.class);
		doAnswer(call ->
		{
			outputs.add("chatbox.input " + call.getArgument(0));
			chatboxDone = null;
			return mock(ChatboxTextInput.class, input ->
			{
				String name = input.getMethod().getName();
				if (name.equals("onDone")) chatboxDone = input.getArgument(0);
				if (name.equals("value")) outputs.add("chatbox.value " + input.getArgument(0));
				if (input.getMethod().getReturnType().isInstance(input.getMock())) return input.getMock();
				Object zero = Stubs.zero(input.getMethod().getReturnType());
				return zero == Stubs.UNHANDLED ? null : zero;
			});
		}).when(manager).openTextInput(anyString());
		return manager;
	}

	private ItemManager itemManager(ClientThread clientThread)
	{
		ItemManager manager = mock(ItemManager.class);
		doAnswer(call -> itemImage(clientThread, call.getArgument(0))).when(manager).getImage(anyInt());
		doAnswer(call -> itemImage(clientThread, call.getArgument(0))).when(manager).getImage(anyInt(), anyInt(), any(Boolean.class));
		return manager;
	}

	/** A small image whose colour depends on the item, so swapping items changes what gets drawn. */
	private static AsyncBufferedImage itemImage(ClientThread clientThread, int itemId)
	{
		AsyncBufferedImage image = new AsyncBufferedImage(clientThread, 36, 32, BufferedImage.TYPE_INT_ARGB);
		int colour = 0xFF000000 | ((itemId * 0x9E3779B1) & 0xFFFFFF);
		for (int x = 4; x < 32; x++) for (int y = 4; y < 28; y++) image.setRGB(x, y, colour);
		// As if already cached: code waiting for the image to load runs straight away.
		image.loaded();
		return image;
	}

	private KeyManager keyManager()
	{
		KeyManager manager = mock(KeyManager.class);
		doAnswer(call -> keyListeners.add(call.getArgument(0))).when(manager).registerKeyListener(any());
		doAnswer(call -> keyListeners.remove((KeyListener) call.getArgument(0))).when(manager).unregisterKeyListener(any());
		return manager;
	}

	private EventBus eventBus()
	{
		EventBus bus = mock(EventBus.class);
		doAnswer(call ->
		{
			Object subscriber = call.getArgument(0);
			if (!subscribers.contains(subscriber)) subscribers.add(subscriber);
			return null;
		}).when(bus).register(any());
		doAnswer(call -> subscribers.remove(call.getArgument(0, Object.class))).when(bus).unregister(any());
		doAnswer(call ->
		{
			post(call.getArgument(0));
			return null;
		}).when(bus).post(any());
		return bus;
	}

	private ModelOutlineRenderer outlineRenderer()
	{
		return mock(ModelOutlineRenderer.class, call ->
		{
			if (call.getMethod().getName().startsWith("draw"))
			{
				StringBuilder line = new StringBuilder(call.getMethod().getName());
				for (Object argument : call.getArguments()) line.append(' ').append(Snapshots.describe(argument));
				outlines.add(line.toString());
			}
			return Stubs.zero(call.getMethod().getReturnType()) == Stubs.UNHANDLED ? null : Stubs.zero(call.getMethod().getReturnType());
		});
	}
}
