/* *************************************************
 *  Purpose: Tests RegexFlags conversion between
 *           string flag sets and Pattern bitmasks.
 ************************************************* */

package com.regez.core.model.matching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class RegexFlagsTest {

    /** Verify each single flag converts to its Pattern constant. */
    @Test
    void toBitmaskSingleFlag() {
        assertEquals(Pattern.CASE_INSENSITIVE, RegexFlags.toBitmask(Set.of("i")));
        assertEquals(Pattern.MULTILINE, RegexFlags.toBitmask(Set.of("m")));
        assertEquals(Pattern.DOTALL, RegexFlags.toBitmask(Set.of("s")));
        assertEquals(Pattern.COMMENTS, RegexFlags.toBitmask(Set.of("x")));
    }

    /** Verify multiple flags combine with bitwise OR. */
    @Test
    void toBitmaskMultipleFlags() {
        int expected = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE;
        assertEquals(expected, RegexFlags.toBitmask(Set.of("i", "m")));
    }

    /** Verify all four flags combine correctly. */
    @Test
    void toBitmaskAllFlags() {
        int expected = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE | Pattern.DOTALL | Pattern.COMMENTS;
        assertEquals(expected, RegexFlags.toBitmask(Set.of("i", "m", "s", "x")));
    }

    /** Verify empty set produces a zero bitmask. */
    @Test
    void toBitmaskEmptySet() {
        assertEquals(0, RegexFlags.toBitmask(Collections.emptySet()));
    }

    /** Verify unrecognized flag characters are silently skipped. */
    @Test
    void toBitmaskIgnoresUnknownFlags() {
        assertEquals(Pattern.CASE_INSENSITIVE, RegexFlags.toBitmask(Set.of("i", "g", "z")));
    }

    /** Verify each Pattern constant maps back to its flag character. */
    @Test
    void fromBitmaskSingleFlag() {
        assertEquals(Set.of("i"), RegexFlags.fromBitmask(Pattern.CASE_INSENSITIVE));
        assertEquals(Set.of("m"), RegexFlags.fromBitmask(Pattern.MULTILINE));
        assertEquals(Set.of("s"), RegexFlags.fromBitmask(Pattern.DOTALL));
        assertEquals(Set.of("x"), RegexFlags.fromBitmask(Pattern.COMMENTS));
    }

    /** Verify a combined bitmask produces the correct flag set. */
    @Test
    void fromBitmaskMultipleFlags() {
        int bitmask = Pattern.CASE_INSENSITIVE | Pattern.DOTALL;
        assertEquals(Set.of("i", "s"), RegexFlags.fromBitmask(bitmask));
    }

    /** Verify all four bits map back to all four flags. */
    @Test
    void fromBitmaskAllFlags() {
        int bitmask = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE | Pattern.DOTALL | Pattern.COMMENTS;
        assertEquals(Set.of("i", "m", "s", "x"), RegexFlags.fromBitmask(bitmask));
    }

    /** Verify zero bitmask produces an empty set. */
    @Test
    void fromBitmaskZero() {
        assertTrue(RegexFlags.fromBitmask(0).isEmpty());
    }

    /** Verify Pattern bits not in FLAG_MAP are ignored. */
    @Test
    void fromBitmaskIgnoresUnmappedBits() {
        int bitmask = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        assertEquals(Set.of("i"), RegexFlags.fromBitmask(bitmask));
    }

    /** Verify toBitmask -> fromBitmask round-trip preserves the flag set. */
    @Test
    void roundTrip() {
        Set<String> original = Set.of("i", "m", "x");
        assertEquals(original, RegexFlags.fromBitmask(RegexFlags.toBitmask(original)));
    }
}
