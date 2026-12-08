package com.regez.core.model.storage;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Purpose: An immutable saved pattern entry. A pattern that does not
 *          compile is still a valid entry; it carries the compile error
 *          so the list can show a warning icon and explain it.
 */
public final class SavedPattern {

    /** Description used when the saved flags contain undefined bits. */
    static final String INVALID_FLAGS_DESCRIPTION = "The saved flags are not valid";

    private final String name;
    private final String pattern;
    private final int flags;
    private final Instant created;
    private final Instant updated;
    private final PatternError error;

    SavedPattern(String name, String pattern, int flags, Instant created, Instant updated) {
        this.name = Objects.requireNonNull(name, "name");
        this.pattern = Objects.requireNonNull(pattern, "pattern");
        this.flags = flags;
        this.created = Objects.requireNonNull(created, "created");
        this.updated = Objects.requireNonNull(updated, "updated");
        this.error = findError(pattern, flags);
    }

    /**
     * Compiles the pattern once to find out whether, and why, it fails.
     *
     * @param pattern the regular expression text
     * @param flags the Java Pattern flags
     * @return the error, or null if the pattern compiles
     */
    private static PatternError findError(String pattern, int flags) {
        try {
            Pattern.compile(pattern, flags);
            return null;
        } catch (PatternSyntaxException e) {
            return new PatternError(e.getDescription(), Math.max(e.getIndex(), PatternError.NO_INDEX));
        } catch (IllegalArgumentException e) {
            // Pattern.compile throws this only for undefined flag bits.
            return new PatternError(INVALID_FLAGS_DESCRIPTION, PatternError.NO_INDEX);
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
        return error != null;
    }

    /** @return why the pattern does not compile, or empty if it does */
    public Optional<PatternError> getError() {
        return Optional.ofNullable(error);
    }
}
