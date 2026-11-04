package dev.claudelib.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.claudelib.api.menu.Slots;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlotsTest {

    @Test
    void parsesRangesAndLists() {
        assertEquals(List.of(0, 1, 2, 9), Slots.parse("0-2, 9"));
        assertEquals(List.of(10, 11, 12, 4), Slots.parseAll(List.of("10-12", "4", "11")));
    }

    @Test
    void rejectsGarbage() {
        assertThrows(IllegalArgumentException.class, () -> Slots.parse("a-b"));
        assertThrows(IllegalArgumentException.class, () -> Slots.parse("5-1"));
        assertThrows(IllegalArgumentException.class, () -> Slots.parse(""));
    }
}
