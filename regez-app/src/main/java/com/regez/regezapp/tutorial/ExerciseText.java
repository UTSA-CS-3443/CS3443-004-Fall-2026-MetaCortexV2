/* *************************************************
 *  Purpose: Builds the words an exercise shows: its
 *           collapsed summary, the passing count, each
 *           test string's outcome, and the feedback
 *           line (TUT-4, TUT-6, TUT-8, TUT-12).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.grading.ExerciseStatus;
import com.regez.core.grading.GradeResult;
import com.regez.core.grading.TestCaseOutcome;
import java.util.Objects;

/**
 * Text for the exercise accordion. Core grades the pattern; this class
 * only words the result.
 */
final class ExerciseText {

    private static final String SOLVED_LABEL = "Solved";
    private static final String NOT_STARTED_LABEL = "Not started";
    private static final String PASSING_FORMAT = "%d of %d passing";
    private static final String PASS_LABEL = "Pass";
    private static final String FAIL_LABEL = "Fail";
    private static final String NOT_CHECKED_LABEL = "Not checked";
    private static final String EMPTY_STRING_LABEL = "(empty string)";
    private static final String ALL_PASSING_MESSAGE = "Every case passes. Press Submit to mark it solved.";
    private static final String SOLVED_MESSAGE = "Solved. Every case passes.";

    /** How the feedback line is styled. */
    enum FeedbackKind {
        /** Nothing to say yet, such as before a pattern is typed. */
        NONE,
        /** The pattern does not compile (TUT-12). */
        ERROR,
        /** The pattern ran too long or was too complex. */
        WARNING,
        /** A test string fails (TUT-8). */
        FAILURE,
        /** Every test string passes. */
        SUCCESS
    }

    /**
     * The feedback line's text and style.
     *
     * @param kind how the line is styled
     * @param text what it says; empty for {@link FeedbackKind#NONE}
     */
    record Feedback(FeedbackKind kind, String text) {

        /**
         * Validates the feedback.
         *
         * @throws NullPointerException if kind or text is null
         */
        Feedback {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(text, "text");
        }
    }

    private ExerciseText() {}

    /**
     * Describes how many test strings pass.
     *
     * @param passedCount the number passing
     * @param totalCount the number of test strings
     * @return text such as "4 of 5 passing"
     */
    static String passingSummary(int passedCount, int totalCount) {
        return String.format(PASSING_FORMAT, passedCount, totalCount);
    }

    /**
     * Describes an exercise on its collapsed row (TUT-4).
     *
     * @param status the exercise's saved status
     * @param result the grade of its current pattern, or null if not graded yet
     * @param totalCount the number of test strings
     * @return "Solved"; "n of m passing" for a graded pattern or an exercise
     *     already submitted; otherwise "Not started"
     * @throws NullPointerException if status is null
     */
    static String collapsedSummary(ExerciseStatus status, GradeResult result, int totalCount) {
        Objects.requireNonNull(status, "status");
        if (status == ExerciseStatus.SOLVED) {
            return SOLVED_LABEL;
        }
        if (result != null && result.wasAttempted()) {
            return passingSummary(result.passedTests(), totalCount);
        }
        if (status == ExerciseStatus.IN_PROGRESS) {
            return passingSummary(0, totalCount);
        }
        return NOT_STARTED_LABEL;
    }

    /**
     * Names a test string's outcome, so pass and fail are not shown by
     * color alone (TUT-6).
     *
     * @param outcome the outcome
     * @return "Pass", "Fail", or "Not checked"
     * @throws NullPointerException if outcome is null
     */
    static String outcomeLabel(TestCaseOutcome outcome) {
        return switch (Objects.requireNonNull(outcome, "outcome")) {
            case PASS -> PASS_LABEL;
            case FAIL -> FAIL_LABEL;
            case NEUTRAL -> NOT_CHECKED_LABEL;
        };
    }

    /**
     * Shows a test string so that an empty one is still visible.
     *
     * @param testString the test string
     * @return the string, or "(empty string)" if it is empty
     * @throws NullPointerException if testString is null
     */
    static String displayString(String testString) {
        return Objects.requireNonNull(testString, "testString").isEmpty() ? EMPTY_STRING_LABEL : testString;
    }

    /**
     * Builds the feedback line for a grade (TUT-8, TUT-12).
     *
     * @param result the grade of the current pattern, or null if not graded yet
     * @param status the exercise's saved status
     * @return the syntax error for an invalid pattern, the timeout warning,
     *     the first failure's message, a success line, or nothing
     * @throws NullPointerException if status is null
     */
    static Feedback feedback(GradeResult result, ExerciseStatus status) {
        Objects.requireNonNull(status, "status");
        if (result == null) {
            return none();
        }
        return switch (result.status()) {
            case EMPTY_PATTERN, CANCELLED -> none();
            case INVALID_PATTERN -> new Feedback(FeedbackKind.ERROR, result.patternError());
            case TIMED_OUT, TOO_COMPLEX -> new Feedback(
                    FeedbackKind.WARNING, textOrEmpty(result.firstFeedbackMessage()));
            case COMPLETED -> completedFeedback(result, status);
        };
    }

    /**
     * Builds the feedback for a pattern that ran on every test string.
     *
     * @param result the grade
     * @param status the exercise's saved status
     * @return the first failure, or a success line
     */
    private static Feedback completedFeedback(GradeResult result, ExerciseStatus status) {
        if (!result.passed()) {
            return new Feedback(FeedbackKind.FAILURE, textOrEmpty(result.firstFailureMessage()));
        }
        String message = status == ExerciseStatus.SOLVED ? SOLVED_MESSAGE : ALL_PASSING_MESSAGE;
        return new Feedback(FeedbackKind.SUCCESS, message);
    }

    /** @return feedback that shows nothing */
    private static Feedback none() {
        return new Feedback(FeedbackKind.NONE, "");
    }

    /**
     * Replaces a missing message with empty text.
     *
     * @param message the message, or null
     * @return the message, or empty text
     */
    private static String textOrEmpty(String message) {
        return message == null ? "" : message;
    }
}
