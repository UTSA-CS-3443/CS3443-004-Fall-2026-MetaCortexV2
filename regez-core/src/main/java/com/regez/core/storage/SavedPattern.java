package com.regez.core.storage;

import java.time.Instant;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Purpose: An immutable saved pattern entry. A pattern that does not
 *          compile is still a valid entry; it just carries a warning
 *          so the list can show a warning icon.
 */
public final class SavedPattern {

    private final String name;
    private final String pattern;
    private final int flags;
    private final Instant created;
    private final Instant updated;
    private final boolean warning;

    SavedPattern(String name, String pattern, int flags, Instant created, Instant updated) {
        this.name = Objects.requireNonNull(name, "name");
        this.pattern = Objects.requireNonNull(pattern, "pattern");
        this.flags = flags;
        this.created = Objects.requireNonNull(created, "created");
        this.updated = Objects.requireNonNull(updated, "updated");
        this.warning = !compiles(pattern, flags);
    }

    private static boolean compiles(String pattern, int flags) {
        try {
            Pattern.compile(pattern, flags);
            return true;
        } catch (IllegalArgumentException e) {
            // Covers PatternSyntaxException and unknown flag bits.
            return false;
        }
    }

    /** @return the display name the pattern was saved under */
    public String getName() {
        return name;
    }

    /** @return the regular expression text */
    public String getPattern() {
        return pattern;
    }

    /** @return the Java Pattern flags saved with the expression */
    public int getFlags() {
        return flags;
    }

    /** @return when the entry was first saved */
    public Instant getCreated() {
        return created;
    }

    /** @return when the entry was last changed */
    public Instant getUpdated() {
        return updated;
    }

    /** @return true if the pattern does not compile with its flags */
    public boolean hasWarning() {
        return warning;
    }
}
