package com.escapecrystalnotify.testing;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.Array;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import net.runelite.api.coords.WorldPoint;

/**
 * Interface proxies for tests. Two kinds:
 * <ul>
 * <li>{@link #proxy}, {@link #deep} and {@link #bean}, for the fake game: a proxy answers the methods its handler
 * knows and falls back to a harmless default for the rest: zero, false, an empty array or collection, and for
 * RuneLite interfaces another such proxy. Only RuneLite types are stubbed, never JDK ones, since an endless
 * {@code PathIterator} or {@code Iterator} would hang drawing code.</li>
 * <li>{@link #answering} and {@link #located}, for unit tests: answers by method name, and anything unanswered
 * is null, or zero or false where the method returns a primitive.</li>
 * </ul>
 * Every stub is equal only to itself, hashes by identity and names itself in {@code toString}.
 */
public final class Stubs
{
	/** What a handler returns for a method it does not answer itself. */
	public static final Object UNHANDLED = new Object();

	public interface Handler
	{
		Object handle(Object proxy, Method method, Object[] args) throws Throwable;
	}

	private Stubs()
	{
	}

	public static <T> T proxy(Class<T> type, String label, Handler handler)
	{
		Map<Method, Object> nested = new HashMap<>();
		InvocationHandler invocation = (proxy, method, args) ->
		{
			Object[] safeArgs = args == null ? new Object[0] : args;
			switch (method.getName())
			{
				case "equals":
					if (safeArgs.length == 1 && method.getParameterTypes()[0] == Object.class) return proxy == safeArgs[0];
					break;
				case "hashCode":
					if (safeArgs.length == 0) return System.identityHashCode(proxy);
					break;
				case "toString":
					if (safeArgs.length == 0) return label;
					break;
				default:
			}
			Object answer = handler == null ? UNHANDLED : handler.handle(proxy, method, safeArgs);
			if (answer != UNHANDLED) return answer;
			if (method.isDefault()) return invokeDefault(proxy, method, safeArgs);
			return fallback(method, label, nested);
		};
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, invocation));
	}

	public static <T> T deep(Class<T> type, String label)
	{
		return proxy(type, label, null);
	}

	/**
	 * A stub answering each call by method name and arguments (an empty array when there are none). A null answer
	 * is null, or zero or false for a primitive, as a real client never gives null there.
	 */
	public static <T> T answering(Class<T> type, BiFunction<String, Object[], Object> answer)
	{
		return proxy(type, type.getSimpleName(), (proxy, method, args) ->
		{
			Object value = answer.apply(method.getName(), args);
			if (value != null) return value;
			return method.getReturnType().isPrimitive() ? zero(method.getReturnType()) : null;
		});
	}

	/** A scene entity, such as an NPC or game object, with this ID on this tile and nothing else set. */
	public static <T> T located(Class<T> type, int id, WorldPoint location)
	{
		return answering(type, (name, args) ->
		{
			switch (name)
			{
				case "getId": return id;
				case "getWorldLocation": return location;
				default: return null;
			}
		});
	}

	private static Object fallback(Method method, String label, Map<Method, Object> nested)
	{
		Class<?> type = method.getReturnType();
		Object value = zero(type);
		if (value != UNHANDLED) return value;
		if (type.isInterface() && type.getName().startsWith("net.runelite."))
		{
			// One stub per method, so repeated calls see the same object.
			return nested.computeIfAbsent(method, m -> deep(type, label + "." + m.getName() + "()"));
		}
		return null;
	}

	/** The default for a type, or {@link #UNHANDLED} when there is none but null or a stub. */
	public static Object zero(Class<?> type)
	{
		if (type == void.class) return null;
		if (type == boolean.class) return false;
		if (type == int.class) return 0;
		if (type == long.class) return 0L;
		if (type == double.class) return 0d;
		if (type == float.class) return 0f;
		if (type == short.class) return (short) 0;
		if (type == byte.class) return (byte) 0;
		if (type == char.class) return (char) 0;
		if (type.isArray()) return Array.newInstance(type.getComponentType(), 0);
		if (type == List.class || type == java.util.Collection.class || type == Iterable.class) return Collections.emptyList();
		if (type == Set.class) return Collections.emptySet();
		if (type == Map.class) return Collections.emptyMap();
		if (type == Optional.class) return Optional.empty();
		if (type == Stream.class) return Stream.empty();
		return UNHANDLED;
	}

	private static Object invokeDefault(Object proxy, Method method, Object[] args) throws Throwable
	{
		Class<?> declaring = method.getDeclaringClass();
		try
		{
			return MethodHandles.privateLookupIn(declaring, MethodHandles.lookup())
				.unreflectSpecial(method, declaring)
				.bindTo(proxy)
				.invokeWithArguments(args);
		}
		catch (InvocationTargetException e)
		{
			throw e.getCause();
		}
	}

	/**
	 * A proxy that stores what its setters are given and returns it from the matching getters, for value-like
	 * interfaces such as {@code MenuEntry}. Fluent setters return the proxy.
	 */
	public static <T> T bean(Class<T> type, String label, Map<String, Object> properties)
	{
		return proxy(type, label, (proxy, method, args) ->
		{
			String name = method.getName();
			if (name.startsWith("set") && args.length == 1 && name.length() > 3)
			{
				properties.put(property(name.substring(3)), args[0]);
				return method.getReturnType().isInstance(proxy) ? proxy : null;
			}
			if (name.equals("onClick") && args.length == 1)
			{
				properties.put("onClick", args[0]);
				return method.getReturnType().isInstance(proxy) ? proxy : null;
			}
			String key = null;
			if (name.startsWith("get") && args.length == 0 && name.length() > 3) key = property(name.substring(3));
			if (name.startsWith("is") && args.length == 0 && name.length() > 2) key = property(name.substring(2));
			if (key != null && properties.containsKey(key)) return properties.get(key);
			if (key != null && method.getReturnType() == String.class) return "";
			// An unset reference, such as a menu entry's NPC, is null as in the client, never a stub.
			if (key != null && !method.getReturnType().isPrimitive() && !method.getReturnType().isArray()) return null;
			return UNHANDLED;
		});
	}

	private static String property(String suffix)
	{
		return Character.toLowerCase(suffix.charAt(0)) + suffix.substring(1);
	}
}
