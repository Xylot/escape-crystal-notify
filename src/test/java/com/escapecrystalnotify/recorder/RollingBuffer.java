package com.escapecrystalnotify.recorder;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.LongSupplier;

/**
 * Keeps the last stretch of a recording in memory, so something that happens without warning can still be saved
 * after it. Lines older than the window are dropped; the last context line dropped is kept, so a saved buffer
 * still starts by saying where the player was.
 */
final class RollingBuffer implements RecordingLog.Sink
{
	/** A cap on lines, whatever the window, so a flood of events can't use up the client's memory. */
	static final int MAX_LINES = 200_000;

	private static final class Line
	{
		final long nanos;
		final String text;

		Line(long nanos, String text)
		{
			this.nanos = nanos;
			this.text = text;
		}
	}

	private final long windowNanos;
	private final LongSupplier clock;
	private final Deque<Line> lines = new ArrayDeque<>();
	private String droppedContext;

	RollingBuffer(long windowNanos, LongSupplier clock)
	{
		this.windowNanos = windowNanos;
		this.clock = clock;
	}

	@Override
	public synchronized void write(String text)
	{
		long now = clock.getAsLong();
		lines.addLast(new Line(now, text));
		while (!lines.isEmpty() && (lines.size() > MAX_LINES || now - lines.peekFirst().nanos > windowNanos))
		{
			Line dropped = lines.removeFirst();
			if (dropped.text.startsWith("@ ")) droppedContext = dropped.text;
		}
	}

	/** Writes what the buffer holds, oldest first. */
	synchronized void saveTo(Writer out) throws IOException
	{
		boolean startsWithContext = !lines.isEmpty() && lines.peekFirst().text.startsWith("@ ");
		if (droppedContext != null && !startsWithContext)
		{
			out.write(droppedContext);
			out.write('\n');
		}
		for (Line line : lines)
		{
			out.write(line.text);
			out.write('\n');
		}
	}

	synchronized int size()
	{
		return lines.size();
	}
}
