package com.escapecrystalnotify.differential;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

/**
 * One build of the plugin, loaded in a class loader of its own so that the baseline and the candidate can share
 * class names in one JVM. The harness itself never links against plugin classes; it reaches them by name. The
 * scenario tests are the exception: they use {@link #current()}, the build on their own class path.
 */
public final class PluginVersion
{
	public static final String PLUGIN = "com.escapecrystalnotify.EscapeCrystalNotifyPlugin";
	public static final String CONFIG = "com.escapecrystalnotify.EscapeCrystalNotifyConfig";

	private final String name;
	private final ClassLoader loader;

	private PluginVersion(String name, ClassLoader loader)
	{
		this.name = name;
		this.loader = loader;
	}

	/** The baseline named by the Gradle task, or null when the run has none (golden mode). */
	public static PluginVersion baseline()
	{
		String path = System.getProperty("differential.baseline.path");
		if (path == null || path.isEmpty() || !new File(path.split(File.pathSeparator)[0]).isDirectory()) return null;
		return new PluginVersion(System.getProperty("differential.baseline.name", "baseline"), new BaselineLoader(urls(path)));
	}

	public static PluginVersion candidate()
	{
		String path = System.getProperty("differential.candidate.path");
		if (path == null || path.isEmpty()) throw new IllegalStateException("differential.candidate.path is not set; run ./gradlew differentialTest");
		return new PluginVersion("working tree", new CandidateLoader(urls(path)));
	}

	/**
	 * The build on this class path, loaded by the harness's own class loader, for tests that compile against the
	 * plugin and pass it objects of its own classes, such as the scenario tests.
	 */
	public static PluginVersion current()
	{
		return new PluginVersion("this build", PluginVersion.class.getClassLoader());
	}

	public String name()
	{
		return name;
	}

	public ClassLoader loader()
	{
		return loader;
	}

	public Class<?> load(String className) throws ClassNotFoundException
	{
		return Class.forName(className, true, loader);
	}

	/** The first of these classes that this version has, or null. */
	public Class<?> loadAny(String... classNames)
	{
		for (String className : classNames)
		{
			try
			{
				return load(className);
			}
			catch (ClassNotFoundException ignored)
			{
				// Try the next name.
			}
		}
		return null;
	}

	@Override
	public String toString()
	{
		return name;
	}

	private static URL[] urls(String path)
	{
		List<URL> urls = new ArrayList<>();
		for (String part : path.split(File.pathSeparator))
		{
			if (part.isEmpty()) continue;
			try
			{
				urls.add(new File(part).toURI().toURL());
			}
			catch (MalformedURLException e)
			{
				throw new IllegalArgumentException(part, e);
			}
		}
		return urls.toArray(new URL[0]);
	}

	/**
	 * Separate loader classes so JaCoCo can be told to skip the baseline by loader name, and so stack traces
	 * show which version a class came from.
	 */
	/**
	 * Loads the plugin's own classes from the baseline first, and everything else, RuneLite and the harness, from
	 * the harness's class path. The differential suite's class path has no plugin classes, but the scenario tests'
	 * has the working tree's, which a parent-first loader would hand out in place of the baseline's.
	 */
	static final class BaselineLoader extends URLClassLoader
	{
		private static final String PLUGIN_PACKAGE = "com.escapecrystalnotify.";

		BaselineLoader(URL[] urls)
		{
			super(urls, PluginVersion.class.getClassLoader());
		}

		@Override
		protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException
		{
			if (!name.startsWith(PLUGIN_PACKAGE) || name.startsWith(PLUGIN_PACKAGE + "differential.")
				|| name.startsWith(PLUGIN_PACKAGE + "scenario."))
			{
				return super.loadClass(name, resolve);
			}
			synchronized (getClassLoadingLock(name))
			{
				Class<?> loaded = findLoadedClass(name);
				if (loaded == null)
				{
					try
					{
						loaded = findClass(name);
					}
					catch (ClassNotFoundException notInBaseline)
					{
						return super.loadClass(name, resolve);
					}
				}
				if (resolve) resolveClass(loaded);
				return loaded;
			}
		}
	}

	static final class CandidateLoader extends URLClassLoader
	{
		CandidateLoader(URL[] urls)
		{
			super(urls, PluginVersion.class.getClassLoader());
		}
	}
}
