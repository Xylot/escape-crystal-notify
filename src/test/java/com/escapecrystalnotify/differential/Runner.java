package com.escapecrystalnotify.differential;

import java.util.Map;
import java.util.function.Consumer;

/** Plays a scenario against one plugin version and records a trace. */
public final class Runner
{
	private Runner()
	{
	}

	public static Trace run(PluginVersion version, Scenario scenario) throws Exception
	{
		return run(version, scenario, null);
	}

	/** Runs the scenario; {@code probes} receives where each probe key was read from. */
	public static Trace run(PluginVersion version, Scenario scenario, Consumer<Map<String, String>> probes) throws Exception
	{
		if (scenario.custom != null) return scenario.custom.apply(version);
		FakeGame game = new FakeGame();
		game.movePlayer(scenario.start);
		game.recentre();
		Scenario.applyAccount(game, scenario.account);
		for (Consumer<FakeGame> change : scenario.setup) change.accept(game);

		Trace trace = new Trace(scenario.name, version.name());
		Session session = new Session(version, game, scenario.settings.copy(), scenario.developerMode);
		try
		{
			Driver driver = new Driver(session);
			Snapshots snapshots = new Snapshots(session);

			// Start-up output is kept so the first record shows what the plugin registered.
			if (!scenario.startedWhileLoggedIn) driver.login();
			driver.tick();
			if (scenario.mutation != null) scenario.mutation.accept(session);
			trace.add("login", snapshots.take(scenario.detail));

			for (Scenario.Step step : scenario.steps)
			{
				session.beginStep();
				session.run("step", () -> step.action.accept(driver));
				session.flush();
				if (step.record) trace.add(step.label, snapshots.take(scenario.detail));
			}
			if (probes != null) probes.accept(snapshots.resolvedBy());
		}
		finally
		{
			session.close();
		}
		return trace;
	}
}
