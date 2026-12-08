/* *************************************************
 *  Purpose: Converts between the string flag set
 *           used by the Workspace and the int
 *           bitmask used by java.util.regex.Pattern
 *           and Settings. Lives in regez-core so the
 *           app never touches java.util.regex itself.
 ************************************************* */

package com.regez.core.model.matching;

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
     * Constants set for each Pattern constant from java.util.regex.Pattern
     * This is done to avoid manually entering strings which often leads to bugs
     */
    public static final int CASE_INSENSITIVE = Pattern.CASE_INSENSITIVE;

    public static final int MULTILINE = Pattern.MULTILINE;
    public static final int DOTALL = Pattern.DOTALL;
    public static final int COMMENTS = Pattern.COMMENTS;

    /**
     * Ordered map of flag character to Pattern constant.
     * Insertion order matches the toggle display order.
     */
    public static final Map<String, Integer> FLAG_MAP;

    static {
        LinkedHashMap<String, Integer> map = new LinkedHashMap<>();
        map.put("i", CASE_INSENSITIVE);
        map.put("m", MULTILINE);
        map.put("s", DOTALL);
        map.put("x", COMMENTS);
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
