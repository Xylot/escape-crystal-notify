package com.escapecrystalnotify.scenario;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Plays many independent sessions on every core and gathers what each reports as wrong. */
final class Parallel
{
	/** One session's work: returns its mismatches, empty when everything was as expected. */
	interface Work<T>
	{
		List<String> play(T input) throws Exception;
	}

	private Parallel()
	{
	}

	/** Runs the work for every input; returns every mismatch, and each exception as one, in input order. */
	static <T> List<String> run(List<T> inputs, Work<T> work) throws InterruptedException
	{
		ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, Runtime.getRuntime().availableProcessors()), runnable ->
		{
			Thread thread = new Thread(runnable, "scenario");
			thread.setDaemon(true);
			return thread;
		});
		try
		{
			List<Future<List<String>>> results = new ArrayList<>();
			for (T input : inputs) results.add(pool.submit(() -> work.play(input)));
			List<String> failures = new ArrayList<>();
			for (int i = 0; i < inputs.size(); i++)
			{
				try
				{
					failures.addAll(results.get(i).get());
				}
				catch (java.util.concurrent.ExecutionException e)
				{
					failures.add(inputs.get(i) + ": threw " + e.getCause());
				}
			}
			return failures;
		}
		finally
		{
			pool.shutdownNow();
		}
	}
}
