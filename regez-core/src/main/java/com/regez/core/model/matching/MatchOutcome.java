package com.regez.core.model.matching;

/**
 * Purpose: Describes how testing one string against a pattern ended:
 *          with an answer, or cut short by the time limit, the regex
 *          engine's stack, or the caller's cancel flag.
 */
public enum MatchOutcome {

    /** The match ran to completion and the pattern matched. */
    MATCHED(null),

    /** The match ran to completion and the pattern did not match. */
    NOT_MATCHED(null),

    /** The match ran past its time limit and was stopped. */
    TIMED_OUT(MatchService.TIMEOUT_WARNING),

    /** The regex engine overflowed its stack. */
    TOO_COMPLEX(MatchService.TOO_COMPLEX_WARNING),

    /** The caller set the cancel flag. */
    CANCELLED(null);

    private final String warning;

    /**
     * Creates an outcome with the warning it shows, if any.
     *
     * @param warning the user-facing warning text, or null
     */
    MatchOutcome(String warning) {
        this.warning = warning;
    }

    /**
     * Returns the warning to show the user for this outcome.
     *
     * @return the warning text, or null when there is nothing to warn about
     */
    public String warning() {
        return warning;
    }

    /**
     * Tells whether the match ran to completion and gave an answer.
     *
     * @return true for MATCHED and NOT_MATCHED, false when the match was cut short
     */
    public boolean isConclusive() {
        return this == MATCHED || this == NOT_MATCHED;
    }
}
