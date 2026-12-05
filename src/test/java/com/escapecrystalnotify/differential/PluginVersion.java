package com.escapecrystalnotify.differential;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

/**
 * One build of the plugin, loaded in a class loader of its own so that the baseline and the candidate can share
 * class names in one JVM. The harness itself never links against plugin classes; it reaches them by name
 * ({@code HarnessSelfTest} checks its imports). The scenario tests are the exception: they use {@link #current()},
 * the build on their own class path.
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
		// Run from an IDE without the Gradle task's settings: the working tree is on this class path already, and
		// the loader takes only the plugin's own classes and resources from it.
		if (path == null || path.isEmpty()) path = System.getProperty("java.class.path");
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
	 * Loads the plugin's own classes only from its URLs, its resources from them first, and everything else,
	 * RuneLite and the test code, from the class path. That class path also holds the working tree (all test code
	 * shares src/test with the plugin on its class path), which a parent-first loader would hand out in place of
	 * this version's, and a child-first one in place of a class this version doesn't have.
	 * The test code's own packages always come from the class path, so both versions share one harness.
	 */
	abstract static class IsolatingLoader extends URLClassLoader
	{
		private static final String PLUGIN_PACKAGE = "com.escapecrystalnotify.";
		private static final String[] SHARED = {PLUGIN_PACKAGE + "differential.", PLUGIN_PACKAGE + "scenario.",
			PLUGIN_PACKAGE + "testing."};

		IsolatingLoader(URL[] urls)
		{
			super(urls, PluginVersion.class.getClassLoader());
		}

		static boolean ownClass(String name)
		{
			if (!name.startsWith(PLUGIN_PACKAGE)) return false;
			for (String shared : SHARED)
			{
				if (name.startsWith(shared)) return false;
			}
			return true;
		}

		@Override
		protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException
		{
			if (!ownClass(name)) return super.loadClass(name, resolve);
			synchronized (getClassLoadingLock(name))
			{
				Class<?> loaded = findLoadedClass(name);
				// Never the class path's copy: a class this version lacks must be missing, not the working tree's,
				// or loadAny("NewName", "OldName") would hand the baseline the working tree's class.
				if (loaded == null) loaded = findClass(name);
				if (resolve) resolveClass(loaded);
				return loaded;
			}
		}

		/** This version's resources, such as its crystal images, before any of the same name on the class path. */
		@Override
		public URL getResource(String name)
		{
			URL own = findResource(name);
			return own != null ? own : super.getResource(name);
		}
	}

	/**
	 * Separate loader classes so JaCoCo can be told to skip the baseline by loader name, and so stack traces
	 * show which version a class came from.
	 */
	static final class BaselineLoader extends IsolatingLoader
	{
		BaselineLoader(URL[] urls)
		{
			super(urls);
		}
	}

	static final class CandidateLoader extends IsolatingLoader
	{
		CandidateLoader(URL[] urls)
		{
			super(urls);
		}
	}
}
