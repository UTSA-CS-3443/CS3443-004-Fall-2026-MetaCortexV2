package com.regez.core.model.storage;

import java.util.Objects;

/**
 * Purpose: Why a saved pattern does not compile: the regex engine's
 *          description and the index it reported, so screens can show
 *          the error without compiling the pattern themselves.
 *
 * @param description what went wrong, e.g. "Unclosed group"
 * @param index the 0-based position Java reported, which may equal the
 *     pattern length for errors at the very end, or {@link #NO_INDEX}
 *     when the error has no position (such as undefined flag bits)
 */
public record PatternError(String description, int index) {

    /** Index value for an error that has no position in the pattern. */
    public static final int NO_INDEX = -1;

    /**
     * Validates the error.
     *
     * @throws NullPointerException if description is null
     * @throws IllegalArgumentException if index is below {@link #NO_INDEX}
     */
    public PatternError {
        Objects.requireNonNull(description, "description");
        if (index < NO_INDEX) {
            throw new IllegalArgumentException("Index must be " + NO_INDEX + " or more: " + index);
        }
    }

    /** @return true when the error points at a position in the pattern */
    public boolean hasIndex() {
        return index != NO_INDEX;
    }
}
