/* *************************************************
 *  Purpose: Converts between the string flag set
 *           used by the Workspace and the int
 *           bitmask used by java.util.regex.Pattern
 *           and Settings. Lives in regez-core so the
 *           app never touches java.util.regex itself.
 ************************************************* */

package com.regez.core.matching;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Maps single-character flag names ("i", "m", "s", "x")
 * to their java.util.regex.Pattern constants and back.
 */
public final class RegexFlags {

    /**
     * Ordered map of flag character to Pattern constant.
     * Insertion order matches the toggle display order.
     */
    public static final Map<String, Integer> FLAG_MAP;

    static {
        LinkedHashMap<String, Integer> map = new LinkedHashMap<>();
        map.put("i", Pattern.CASE_INSENSITIVE);
        map.put("m", Pattern.MULTILINE);
        map.put("s", Pattern.DOTALL);
        map.put("x", Pattern.COMMENTS);
        FLAG_MAP = Collections.unmodifiableMap(map);
    }

    private RegexFlags() {}

    /**
     * Converts a set of flag characters to a Pattern flags bitmask.
     *
     * @param flags set of flag characters (e.g. {"i", "m"})
     * @return bitwise OR of the corresponding Pattern constants
     */
    public static int toBitmask(Set<String> flags) {
        int mask = 0;
        for (String flag : flags) {
            Integer bit = FLAG_MAP.get(flag);
            if (bit != null) {
                mask |= bit;
            }
        }
        return mask;
    }

    /**
     * Converts a Pattern flags bitmask to a set of flag characters.
     *
     * @param bitmask bitwise OR of Pattern flag constants
     * @return set of flag characters that are set in the bitmask
     */
    public static Set<String> fromBitmask(int bitmask) {
        return FLAG_MAP.entrySet().stream()
                .filter(e -> (bitmask & e.getValue()) != 0)
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }
}
