package com.escapecrystalnotify.recorder;

import java.io.Closeable;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/**
 * The text of a client recording. Each event worth reading on its own is a line; frequent events (client ticks,
 * frames, the hundreds of scene objects a load sends) are only counted, and their counts are written as one
 * {@code ~} line just before the next line, so their order relative to everything else is kept. A {@code @} line
 * says where the player is and what state the game is in, written whenever that changes.
 */
final class RecordingLog implements Closeable
{
	/** Where the lines go: a file, or the rolling buffer. */
	interface Sink
	{
		void write(String line) throws IOException;

		default void flush() throws IOException
		{
		}

		default void close() throws IOException
		{
		}
	}

	private final Sink sink;
	private final Map<String, Integer> counts = new LinkedHashMap<>();
	private String context;

	RecordingLog(Sink sink)
	{
		this.sink = sink;
	}

	static Sink to(Writer out)
	{
		return new Sink()
		{
			@Override
			public void write(String line) throws IOException
			{
				out.write(line);
				out.write('\n');
			}

			@Override
			public void flush() throws IOException
			{
				out.flush();
			}

			@Override
			public void close() throws IOException
			{
				out.close();
			}
		};
	}

	/** A comment, such as the header or a marker typed during the recording. */
	synchronized void comment(String text)
	{
		flushCounts();
		write("# " + text);
	}

	/** Where the game is now; written only when it differs from the last one written. */
	synchronized void context(String text)
	{
		if (text.equals(context)) return;
		flushCounts();
		context = text;
		write("@ " + text);
	}

	synchronized void line(String stamp, String text)
	{
		flushCounts();
		write(stamp + " " + text);
	}

	/** Counts a frequent event instead of writing it. */
	synchronized void count(String label)
	{
		counts.merge(label, 1, Integer::sum);
	}

	/** Writes out what has been counted so far, as before saving the rolling buffer. */
	synchronized void flushCounts()
	{
		if (counts.isEmpty()) return;
		StringJoiner text = new StringJoiner(" ", "~ ", "");
		counts.forEach((label, count) -> text.add(label + "x" + count));
		counts.clear();
		write(text.toString());
	}

	synchronized void flush()
	{
		try
		{
			sink.flush();
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public synchronized void close() throws IOException
	{
		flushCounts();
		sink.close();
	}

	private void write(String text)
	{
		try
		{
			sink.write(text);
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}
}
