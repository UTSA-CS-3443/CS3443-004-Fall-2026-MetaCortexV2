/* *************************************************
 *  Purpose: Tests RegexFlags conversion between
 *           string flag sets and Pattern bitmasks.
 ************************************************* */

package com.regez.regezapp.workspace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class RegexFlagsTest {

    @Test
    void toBitmaskSingleFlag() {
        assertEquals(Pattern.CASE_INSENSITIVE, RegexFlags.toBitmask(Set.of("i")));
        assertEquals(Pattern.MULTILINE, RegexFlags.toBitmask(Set.of("m")));
        assertEquals(Pattern.DOTALL, RegexFlags.toBitmask(Set.of("s")));
        assertEquals(Pattern.COMMENTS, RegexFlags.toBitmask(Set.of("x")));
    }

    @Test
    void toBitmaskMultipleFlags() {
        int expected = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE;
        assertEquals(expected, RegexFlags.toBitmask(Set.of("i", "m")));
    }

    @Test
    void toBitmaskAllFlags() {
        int expected = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE | Pattern.DOTALL | Pattern.COMMENTS;
        assertEquals(expected, RegexFlags.toBitmask(Set.of("i", "m", "s", "x")));
    }

    @Test
    void toBitmaskEmptySet() {
        assertEquals(0, RegexFlags.toBitmask(Collections.emptySet()));
    }

    @Test
    void toBitmaskIgnoresUnknownFlags() {
        assertEquals(Pattern.CASE_INSENSITIVE, RegexFlags.toBitmask(Set.of("i", "g", "z")));
    }

    @Test
    void fromBitmaskSingleFlag() {
        assertEquals(Set.of("i"), RegexFlags.fromBitmask(Pattern.CASE_INSENSITIVE));
        assertEquals(Set.of("m"), RegexFlags.fromBitmask(Pattern.MULTILINE));
        assertEquals(Set.of("s"), RegexFlags.fromBitmask(Pattern.DOTALL));
        assertEquals(Set.of("x"), RegexFlags.fromBitmask(Pattern.COMMENTS));
    }

    @Test
    void fromBitmaskMultipleFlags() {
        int bitmask = Pattern.CASE_INSENSITIVE | Pattern.DOTALL;
        assertEquals(Set.of("i", "s"), RegexFlags.fromBitmask(bitmask));
    }

    @Test
    void fromBitmaskAllFlags() {
        int bitmask = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE | Pattern.DOTALL | Pattern.COMMENTS;
        assertEquals(Set.of("i", "m", "s", "x"), RegexFlags.fromBitmask(bitmask));
    }

    @Test
    void fromBitmaskZero() {
        assertTrue(RegexFlags.fromBitmask(0).isEmpty());
    }

    @Test
    void fromBitmaskIgnoresUnmappedBits() {
        int bitmask = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        assertEquals(Set.of("i"), RegexFlags.fromBitmask(bitmask));
    }

    @Test
    void roundTrip() {
        Set<String> original = Set.of("i", "m", "x");
        assertEquals(original, RegexFlags.fromBitmask(RegexFlags.toBitmask(original)));
    }
}
