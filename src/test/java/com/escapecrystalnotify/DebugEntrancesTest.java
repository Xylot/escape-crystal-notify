package com.escapecrystalnotify;

import com.escapecrystalnotify.util.IdParser;
import com.escapecrystalnotify.entrance.RegionEntrance;
import com.escapecrystalnotify.entrance.RegionEntranceObjectType;
import com.escapecrystalnotify.entrance.RegionEntranceOverlayType;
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
        RegionEntrance definition = new RegionEntrance(
            RegionEntranceOverlayType.DEPRIORITIZED_WITH_HIGHLIGHT, null,
            RegionEntranceObjectType.GAME_OBJECT, 123);
        assertFalse(definition.isDebug());
        assertFalse(new RegionEntrance(123, false).isDebug());
        assertArrayEquals(new int[]{123}, new RegionEntrance(123, true).getEntranceIds());
    }

}
