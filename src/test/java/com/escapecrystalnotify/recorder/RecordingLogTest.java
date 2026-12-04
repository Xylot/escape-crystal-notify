package com.escapecrystalnotify.recorder;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.StringWriter;
import org.junit.Test;

public class RecordingLogTest
{
	@Test
	public void countsAreWrittenBeforeTheNextLineInOrder() throws IOException
	{
		StringWriter out = new StringWriter();
		RecordingLog log = new RecordingLog(RecordingLog.to(out));
		log.context("state=LOGGED_IN");
		log.count("ClientTick");
		log.count("BeforeRender");
		log.count("ClientTick");
		log.line("t=1", "GameTick");
		log.close();
		assertEquals("@ state=LOGGED_IN\n~ ClientTickx2 BeforeRenderx1\nt=1 GameTick\n", out.toString());
	}

	@Test
	public void contextIsWrittenOnlyWhenItChanges() throws IOException
	{
		StringWriter out = new StringWriter();
		RecordingLog log = new RecordingLog(RecordingLog.to(out));
		log.context("state=LOADING");
		log.count("GameObjectSpawned");
		log.context("state=LOADING");
		log.count("GameObjectSpawned");
		log.context("state=LOGGED_IN");
		log.line("t=2", "GameStateChanged LOGGED_IN");
		log.close();
		assertEquals("@ state=LOADING\n~ GameObjectSpawnedx2\n@ state=LOGGED_IN\nt=2 GameStateChanged LOGGED_IN\n", out.toString());
	}

	@Test
	public void closingWritesCountsLeftOver() throws IOException
	{
		StringWriter out = new StringWriter();
		RecordingLog log = new RecordingLog(RecordingLog.to(out));
		log.count("ClientTick");
		log.close();
		assertEquals("~ ClientTickx1\n", out.toString());
	}

	@Test
	public void bufferDropsOldLinesButKeepsWhereThePlayerWas() throws IOException
	{
		long[] now = {0};
		RollingBuffer buffer = new RollingBuffer(10, () -> now[0]);
		buffer.write("@ state=LOGGED_IN player=1");
		buffer.write("t=1 GameTick");
		now[0] = 20;
		buffer.write("t=2 GameTick");
		StringWriter out = new StringWriter();
		buffer.saveTo(out);
		assertEquals("@ state=LOGGED_IN player=1\nt=2 GameTick\n", out.toString());
	}

	@Test
	public void bufferDoesNotRepeatAContextItStillHolds() throws IOException
	{
		long[] now = {0};
		RollingBuffer buffer = new RollingBuffer(10, () -> now[0]);
		buffer.write("@ state=LOADING");
		now[0] = 20;
		buffer.write("@ state=LOGGED_IN");
		buffer.write("t=2 GameTick");
		StringWriter out = new StringWriter();
		buffer.saveTo(out);
		assertEquals("@ state=LOGGED_IN\nt=2 GameTick\n", out.toString());
	}

	@Test
	public void idsAreParsedLeniently()
	{
		assertEquals(java.util.Set.of(1, 23, 456), ClientRecorderPlugin.parseIds(" 1, 23,,abc, 456 "));
	}
}
