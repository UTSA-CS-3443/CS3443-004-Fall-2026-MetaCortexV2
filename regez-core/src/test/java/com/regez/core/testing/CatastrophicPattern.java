package com.regez.core.testing;

/**
 * Purpose: Shared test fixture for a pattern that triggers
 *          catastrophic backtracking. Used across test classes
 *          to verify timeout and overflow handling.
 */
public final class CatastrophicPattern {

    /** A regex that causes catastrophic backtracking on {@link #TEXT}. */
    public static final String REGEX = "(a+)+\\1$";

    /** Input that triggers catastrophic backtracking with {@link #REGEX}. */
    public static final String TEXT = "a".repeat(30) + "b";

    private CatastrophicPattern() {}
}
