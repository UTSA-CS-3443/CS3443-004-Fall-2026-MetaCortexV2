package com.regez.core.model.testing;

/**
 * Purpose: Shared test fixture for a pattern that triggers a
 *          StackOverflowError in the Java regex engine. Used
 *          across test classes to verify overflow handling.
 */
public final class StackOverflowPattern {

    /** A regex that causes a StackOverflowError on {@link #TEXT}. */
    public static final String REGEX = "(a|aa)+b";

    /** Input that triggers a stack overflow with {@link #REGEX}. */
    public static final String TEXT = "a".repeat(50_000);

    private StackOverflowPattern() {}
}
