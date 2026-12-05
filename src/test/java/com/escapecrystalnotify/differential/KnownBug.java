package com.escapecrystalnotify.differential;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.rules.TestRule;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;

/**
 * Marks a test that states the right behaviour for a bug that is not fixed yet. With {@link Rule} in place, the
 * test passes while its assertion still fails, so the build stays green and the bug stays written down. Once the
 * bug is fixed the assertion passes, and the rule fails the test until the marker is removed, so a fix is never
 * left unchecked. Anything other than a failed assertion, such as an exception from the harness, still fails.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface KnownBug
{
	/** What is wrong, in a sentence. */
	String value();

	final class Rule implements TestRule
	{
		@Override
		public Statement apply(Statement base, Description description)
		{
			KnownBug bug = description.getAnnotation(KnownBug.class);
			if (bug == null) return base;
			return new Statement()
			{
				@Override
				public void evaluate() throws Throwable
				{
					try
					{
						base.evaluate();
					}
					catch (AssertionError stillBroken)
					{
						System.out.println("Known bug still present in " + description.getMethodName() + ": " + bug.value()
							+ "\n  because: " + stillBroken.getMessage());
						return;
					}
					throw new AssertionError("Known bug appears fixed: " + bug.value()
						+ ". Remove @KnownBug from " + description.getMethodName() + " so the test guards the fix.");
				}
			};
		}
	}
}
