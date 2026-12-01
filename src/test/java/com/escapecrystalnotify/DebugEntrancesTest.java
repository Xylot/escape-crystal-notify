package com.escapecrystalnotify;

import com.escapecrystalnotify.util.IdParser;
import com.escapecrystalnotify.location.regions.EntranceDefinition;
import com.escapecrystalnotify.location.regions.EntranceTargetType;
import com.escapecrystalnotify.location.regions.EntranceWarningMode;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class DebugEntrancesTest {
    @Test
    public void acceptsWhitespaceAndEmptySeparators() {
        assertEquals(Set.of(123, 456, 789), IdParser.parseIds(" ,123, 456,,\t789\r\n, "));
        assertEquals(Set.of(123, 456), IdParser.parseIds("123\u00a0456"));
        assertTrue(IdParser.parseIds(" ,\t\n,, ").isEmpty());
    }

    @Test
    public void parsesListsAndToleratesInvalidInput() {
        assertEquals(Set.of(123, 456, 789), IdParser.parseIds("123, 456\n789,123, bad,-1,999999999999"));
        assertTrue(IdParser.parseIds("").isEmpty());
        assertTrue(IdParser.parseIds(null).isEmpty());
    }

    @Test
    public void normalDefinitionsAreNotDebugEntrances() {
        EntranceDefinition definition = new EntranceDefinition(
            EntranceWarningMode.DEPRIORITIZED_WITH_HIGHLIGHT, null,
            EntranceTargetType.GAME_OBJECT, 123);
        assertFalse(definition.isDebug());
        assertTrue(EntranceDefinition.debug(123).isDebug());
        assertArrayEquals(new int[]{123}, EntranceDefinition.debug(123).getEntranceIds());
    }

}
