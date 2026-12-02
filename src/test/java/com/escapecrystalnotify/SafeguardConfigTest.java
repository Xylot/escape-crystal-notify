package com.escapecrystalnotify;

import com.escapecrystalnotify.location.SupportedAreas;
import com.escapecrystalnotify.location.regions.SafeguardDefinition;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.runelite.client.config.ConfigSection;
import org.junit.Test;
import static org.junit.Assert.*;

/** The config interface's generated safeguard sections, and the section order around them. */
public class SafeguardConfigTest
{
	@Test
	public void theCommittedSafeguardSectionsAreUpToDate() throws Exception
	{
		String source = Files.readString(SafeguardConfigGenerator.CONFIG, StandardCharsets.UTF_8);
		assertEquals("Run ./gradlew generateSafeguardConfig and commit the result",
			source.replace("\r\n", "\n"), SafeguardConfigGenerator.regenerate(source).replace("\r\n", "\n"));
	}

	/** Sections keep their committed order, and a boss without one yet goes after the last. */
	@Test
	public void aNewBossIsAppendedAfterTheLastSection()
	{
		SafeguardDefinition leviathan = com.escapecrystalnotify.location.SupportedAreas.BOSS_THE_LEVIATHAN.definition().getSafeguard();
		SafeguardDefinition doom = com.escapecrystalnotify.location.SupportedAreas.BOSS_DOOM_OF_MOKHAIOTL.definition().getSafeguard();
		assertEquals(List.of(leviathan, doom), SafeguardConfigGenerator.inSettingsOrder(
			"name = \"Leviathan Safeguards\" ... name = \"Doom Safeguards\""));
		assertEquals("Only Doom committed, so Leviathan is new", List.of(doom, leviathan),
			SafeguardConfigGenerator.inSettingsOrder("name = \"Doom Safeguards\""));
	}

	/** Every section has its own position, and together they run 1, 2, 3... with no gaps, safeguards included. */
	@Test
	public void sectionPositionsRunWithoutGapsOrRepeats()
	{
		List<Integer> positions = new ArrayList<>();
		for (Field field : EscapeCrystalNotifyConfig.class.getDeclaredFields())
		{
			ConfigSection section = field.getAnnotation(ConfigSection.class);
			if (section != null) positions.add(section.position());
		}
		positions.sort(null);
		int first = positions.get(0);
		for (int i = 0; i < positions.size(); i++)
		{
			assertEquals("Section positions " + positions, first + i, (int) positions.get(i));
		}
		assertEquals(SafeguardConfigGenerator.FIRST_POSITION + SafeguardDefinition.all().size(),
			EscapeCrystalNotifyConfig.AFTER_SAFEGUARD_SECTIONS);
	}
}
