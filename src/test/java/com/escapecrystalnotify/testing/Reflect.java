package com.escapecrystalnotify.testing;

import java.lang.reflect.Field;

/** Reads and writes private fields by name, for wiring objects as Guice would. Looks in superclasses too. */
public final class Reflect
{
	private Reflect()
	{
	}

	/** The field with this name in the type or a superclass, made accessible. */
	public static Field field(Class<?> type, String name) throws NoSuchFieldException
	{
		for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass())
		{
			try
			{
				Field field = c.getDeclaredField(name);
				field.setAccessible(true);
				return field;
			}
			catch (NoSuchFieldException ignored)
			{
				// Look in the superclass.
			}
		}
		throw new NoSuchFieldException(type.getName() + "." + name);
	}

	public static Object get(Object target, String name) throws ReflectiveOperationException
	{
		return field(target.getClass(), name).get(target);
	}

	public static void set(Object target, String name, Object value) throws ReflectiveOperationException
	{
		field(target.getClass(), name).set(target, value);
	}
}
