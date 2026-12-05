package com.escapecrystalnotify.scenario;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig.InactivityTimeFormat;
import com.escapecrystalnotify.location.areas.AreaType;
import com.escapecrystalnotify.scenario.Place.Area;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * Whole scenarios drawn at random from everything the other tests split up, half of them drawn again until they
 * notify something, played end to end and checked against
 * all three steps of {@link Rules} together. The other tests assume each step reads only its own inputs; a change
 * that makes one step depend on another's inputs shows up here.
 * <p>
 * The same seed always draws the same scenarios. Set {@code -Dscenario.samples} and {@code -Dscenario.seed} to
 * draw more or others; a failure names its seed and index.
 */
public class RandomSampleTest
{
	static final int TICKS_WATCHED = 4;
	static final long SEED = Long.getLong("scenario.seed", 20261204L);
	static final int SAMPLES = Integer.getInteger("scenario.samples", 2000);

	static final class Sample
	{
		final int index;
		final Area area;
		final Place place;
		final Player player;
		final Config config;

		Sample(int index, Area area, Place place, Player player, Config config)
		{
			this.index = index;
			this.area = area;
			this.place = place;
			this.player = player;
			this.config = config;
		}

		@Override
		public String toString()
		{
			return "#" + index + " " + area + " at " + place + (place.instanced ? "" : " (not instanced)") + " | " + player + " | " + config;
		}
	}

	static List<Sample> samples()
	{
		Random random = new Random(SEED);
		List<Area> kinds = SyntheticAreas.allKinds();
		List<Sample> samples = new ArrayList<>();
		for (int i = 0; i < SAMPLES; i++)
		{
			// Most whole scenarios notify nothing, so every other one is drawn again until it notifies something.
			Sample sample = draw(random, kinds, i);
			while (i % 2 == 1 && Rules.onArrival(sample.player, sample.config, sample.place, TICKS_WATCHED).isEmpty())
			{
				sample = draw(random, kinds, i);
			}
			samples.add(sample);
		}
		return samples;
	}

	private static Sample draw(Random random, List<Area> kinds, int i)
	{
		Area area = kinds.get(random.nextInt(kinds.size()));
		Place place = SyntheticAreas.place(area, area.hasEntrance && random.nextBoolean(), random.nextBoolean());
		Crystal crystal = Crystal.at(pick(random, Crystal.Location.values())).active(random.nextBoolean())
			.leftClick(random.nextBoolean()).delay(pick(random, SingleInputsTest.DELAYS));
		Player player = Player.of(pick(random, Account.values())).with(crystal).with(pick(random, Player.Quests.values()))
			.with(pick(random, Player.Diary.values())).with(pick(random, Player.Combat.values()));
		InactivityTimeFormat format = pick(random, InactivityTimeFormat.values());
		int thresholdTicks = random.nextInt(3) == 0 ? 0 : random.nextInt(crystal.delayTicks * 2 + 1);
		int threshold = format == InactivityTimeFormat.GAME_TICKS ? thresholdTicks : (int) Math.round(thresholdTicks * 0.6);
		Config config = Config.DEFAULTS.with("random #" + i, c ->
		{
			c.requireHardcore = random.nextBoolean();
			c.types = EnumSet.noneOf(AreaType.class);
			for (AreaType type : AreaType.values()) if (random.nextBoolean()) c.types.add(type);
			c.teleportDisabled = random.nextBoolean();
			c.everywhere = random.nextBoolean();
			c.excludeZulrahWithDiary = random.nextBoolean();
			c.groupHardcoreRegionsSafe = random.nextBoolean();
			if (random.nextInt(4) == 0) c.excluded.add(place.regionId());
			if (random.nextInt(4) == 0) c.included.add(place.regionId());
			c.requireCombat = random.nextBoolean();
			c.notifyMissing = random.nextBoolean();
			c.notifyInactive = random.nextBoolean();
			c.notifyLeftClick = random.nextBoolean();
			c.threshold = threshold;
			c.timeFormat = format;
			c.graceSeconds = pick(random, new int[]{0, 10, 60});
		});
		return new Sample(i, area, place, player, config);
	}

	@Test
	public void randomWholeScenarios() throws Exception
	{
		List<String> failures = Parallel.run(samples(), sample ->
		{
			try (Game game = Game.start(sample.player, sample.config, SyntheticAreas.table(sample.area)))
			{
				List<String> actual = game.arriveAndWait(sample.place, TICKS_WATCHED);
				List<String> expected = Rules.onArrival(sample.player, sample.config, sample.place, TICKS_WATCHED);
				return actual.equals(expected) ? List.of() : List.of(sample + ": expected " + expected + ", got " + actual);
			}
		});
		assertTrue("seed " + SEED + ", " + failures.size() + " of " + SAMPLES + " differ:\n" + String.join("\n", failures), failures.isEmpty());
	}

	private static <T> T pick(Random random, T[] values)
	{
		return values[random.nextInt(values.length)];
	}

	private static int pick(Random random, int[] values)
	{
		return values[random.nextInt(values.length)];
	}
}
