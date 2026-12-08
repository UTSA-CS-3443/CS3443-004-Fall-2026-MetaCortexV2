package com.regez.core.model.testing;

/**
 * Purpose: Shared test fixture for a pattern that triggers
 *          catastrophic backtracking. Used across test classes
 *          to verify timeout and overflow handling.
 */
public final class CatastrophicPattern {

    /**
     * A regex that causes catastrophic backtracking on {@link #TEXT}.
     * Plain {@code (a+)+$} no longer blows up: JDK 20+ memoizes simple
     * nested loops. The backreference defeats that, so this is still
     * exponential on JDK 21.
     */
    public static final String REGEX = "(a+)+\\1$";

    /** Input that triggers catastrophic backtracking with {@link #REGEX}. */
    public static final String TEXT = "a".repeat(30) + "b";

    private CatastrophicPattern() {}
}
