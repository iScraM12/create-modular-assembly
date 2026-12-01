// Create: Modular Assembly - tests for cleaning address text typed by players.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.book;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AddressTextTest {
    @Test
    void wildcardsAndControlCharactersAreRemoved() {
        assertEquals("f1/", AddressText.clean(" f1/* ", 24));
        assertEquals("gears", AddressText.clean("ge?ar{s}", 25));
        assertEquals("ab", AddressText.clean("a\tb", 10));
    }

    @Test
    void namesAreCutToCreatesLimit() {
        assertEquals(25, AddressText.clean("a".repeat(40), 25).length());
    }

    @Test
    void emptyRenamesAreDropped() {
        Map<String, String> renames = new LinkedHashMap<>();
        renames.put("deploy/cogwheel", " gears ");
        renames.put("press", "  ");
        renames.put(" ", "x");
        assertEquals(Map.of("deploy/cogwheel", "gears"), AddressText.cleanRenames(renames, 25));
    }
}
