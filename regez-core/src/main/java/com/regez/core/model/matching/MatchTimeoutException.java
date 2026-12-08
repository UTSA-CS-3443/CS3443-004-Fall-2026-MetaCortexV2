package com.regez.core.model.matching;

/**
 * Purpose: Thrown by {@link TimeoutCharSequence} when a match runs
 *          past its deadline, so the regex engine stops instead of
 *          freezing the application.
 */
public class MatchTimeoutException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Constructs a MatchTimeoutException for the given time limit.
     *
     * @param timeoutMillis the time limit that was exceeded, in milliseconds
     */
    public MatchTimeoutException(long timeoutMillis) {
        super("Match exceeded the " + timeoutMillis + " ms time limit");
    }
}
