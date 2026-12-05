package com.escapecrystalnotify.differential;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.Test;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Guards the sample space. The harness reads each version's region table by reflection, by field and method
 * name, so renaming or moving something in the table could quietly drop regions or entrances from what the
 * harness sees, and every run would still pass. This compares what it reads from the working tree with a saved
 * copy, fact by fact, so any change to the table, intended or not, has to be looked at and saved on purpose.
 */
public class CatalogTest
{
	/** The working tree's table as last saved. Save it again with {@code -PupdateCatalog}. */
	static final Path SAVED = Paths.get(System.getProperty("differential.candidateCatalog",
		"src/test/resources/com/escapecrystalnotify/differential/candidate-catalog.txt"));

	@Test
	public void theWorkingTreesTableReadsAsSaved() throws IOException
	{
		Set<String> actual = Catalog.of(Suite.CANDIDATE).facts();
		if (Boolean.getBoolean("differential.updateCatalog"))
		{
			Files.createDirectories(SAVED.getParent());
			Files.write(SAVED, actual, StandardCharsets.UTF_8);
			return;
		}
		if (!Files.exists(SAVED)) fail("No saved catalog at " + SAVED + "; save one with -PupdateCatalog");
		Set<String> saved = new TreeSet<>(Files.readAllLines(SAVED, StandardCharsets.UTF_8));
		saved.removeIf(String::isEmpty);

		Set<String> lost = new TreeSet<>(saved);
		lost.removeAll(actual);
		Set<String> added = new TreeSet<>(actual);
		added.removeAll(saved);
		if (lost.isEmpty() && added.isEmpty()) return;
		List<String> message = new ArrayList<>();
		message.add("The harness reads the working tree's region table differently from the saved copy. If the table was"
			+ " meant to change, save it again with -PupdateCatalog. If not, a rename may have hidden part of the table"
			+ " from the harness (see Catalog.of).");
		lost.stream().limit(40).forEach(fact -> message.add("  lost:  " + fact));
		if (lost.size() > 40) message.add("  ... " + (lost.size() - 40) + " more lost");
		added.stream().limit(40).forEach(fact -> message.add("  added: " + fact));
		if (added.size() > 40) message.add("  ... " + (added.size() - 40) + " more added");
		fail(String.join("\n", message));
	}

	/** Every kind of fact must be read at all, or a rename has hidden a whole field rather than one value. */
	@Test
	public void everyPartOfTheTableIsRead()
	{
		Catalog catalog = Catalog.of(Suite.CANDIDATE);
		Set<String> facts = catalog.facts();
		for (String kind : List.of("region ", "chunk ", "plane ", "entrance "))
		{
			assertTrue("Nothing read for '" + kind.trim() + "'", facts.stream().anyMatch(f -> f.startsWith(kind)));
		}
		assertTrue("No entrance has chunks", facts.stream().anyMatch(f -> f.startsWith("entrance ") && f.contains(" chunk ")));
		assertTrue("No entrance has regions", facts.stream().anyMatch(f -> f.startsWith("entrance ") && f.contains(" region ")));
		assertTrue("No entrance has a floor", catalog.entrances.values().stream().anyMatch(e -> e.plane >= 0));
		assertTrue("No NPC entrances", catalog.entrances.values().stream().anyMatch(e -> e.type.equals("NPC")));
	}
}
