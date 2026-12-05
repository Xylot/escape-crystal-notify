package com.escapecrystalnotify.differential;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Everything one version recorded for one scenario: a snapshot after each recorded step.
 *
 * <p>Golden files store each step as only the keys that changed since the step before, so a sweep of thousands
 * of samples stays small. Sweeps are gzipped; hand-written scenarios stay plain text so they can be read.
 */
public final class Trace
{
	public static final class Record
	{
		final String label;
		final Map<String, String> values;

		Record(String label, Map<String, String> values)
		{
			this.label = label;
			this.values = values;
		}
	}

	private static final String ABSENT = "\u2205";

	final String scenario;
	final String version;
	final List<Record> records = new ArrayList<>();

	Trace(String scenario, String version)
	{
		this.scenario = scenario;
		this.version = version;
	}

	void add(String label, Map<String, String> values)
	{
		records.add(new Record(label, values));
	}

	static String fileName(Scenario scenario)
	{
		return scenario.name.replaceAll("[^A-Za-z0-9._-]+", "-").replaceAll("-+", "-") + (scenario.sweep ? ".trace.gz" : ".trace");
	}

	void write(Path file) throws IOException
	{
		Files.createDirectories(file.getParent());
		try (OutputStream raw = Files.newOutputStream(file);
			OutputStream out = file.toString().endsWith(".gz") ? new GZIPOutputStream(raw) : raw;
			BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8)))
		{
			writer.write("# scenario " + scenario + "\n");
			writer.write("# recorded from " + version + "\n");
			Map<String, String> previous = new LinkedHashMap<>();
			for (Record record : records)
			{
				writer.write("@ " + escape(record.label) + "\n");
				for (Map.Entry<String, String> entry : record.values.entrySet())
				{
					if (!entry.getValue().equals(previous.get(entry.getKey())))
					{
						writer.write(entry.getKey() + "=" + escape(entry.getValue()) + "\n");
					}
				}
				for (String key : previous.keySet())
				{
					if (!record.values.containsKey(key)) writer.write(key + "=" + ABSENT + "\n");
				}
				previous = record.values;
			}
		}
	}

	static Trace read(Path file) throws IOException
	{
		try (InputStream raw = Files.newInputStream(file);
			InputStream in = file.toString().endsWith(".gz") ? new GZIPInputStream(raw) : raw;
			BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
		{
			Trace trace = null;
			String version = "golden";
			Map<String, String> current = new LinkedHashMap<>();
			String label = null;
			String line;
			while ((line = reader.readLine()) != null)
			{
				if (line.startsWith("# scenario "))
				{
					trace = new Trace(line.substring("# scenario ".length()), version);
				}
				else if (line.startsWith("# recorded from "))
				{
					version = "golden (" + line.substring("# recorded from ".length()) + ")";
					trace = new Trace(trace.scenario, version);
				}
				else if (line.startsWith("@ "))
				{
					if (label != null) trace.add(label, new LinkedHashMap<>(current));
					label = unescape(line.substring(2));
				}
				else if (!line.isEmpty())
				{
					int equals = line.indexOf('=');
					String key = line.substring(0, equals);
					String value = unescape(line.substring(equals + 1));
					if (ABSENT.equals(value)) current.remove(key);
					else current.put(key, value);
				}
			}
			if (trace != null && label != null) trace.add(label, new LinkedHashMap<>(current));
			return trace;
		}
	}

	private static String escape(String text)
	{
		return text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r");
	}

	private static String unescape(String text)
	{
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < text.length(); i++)
		{
			char c = text.charAt(i);
			if (c == '\\' && i + 1 < text.length())
			{
				char next = text.charAt(++i);
				out.append(next == 'n' ? '\n' : next == 'r' ? '\r' : next);
			}
			else
			{
				out.append(c);
			}
		}
		return out.toString();
	}
}
