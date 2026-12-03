/* *************************************************
 *  Purpose: Builds what an exercise shows: its
 *           collapsed summary, the passing count, each
 *           test string's outcome, and the feedback
 *           line (TUT-4, TUT-6, TUT-8, TUT-12).
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.grading.ExerciseStatus;
import com.regez.core.model.grading.GradeResult;
import com.regez.core.model.grading.GradeStatus;
import com.regez.core.model.grading.GradeTestCaseResult;
import com.regez.core.model.grading.TestCaseOutcome;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Text for the exercise accordion. Core grades the pattern; this class
 * only words the result and maps it onto the chips.
 */
public final class ExerciseText {

    private static final String SOLVED_LABEL = "Solved";
    private static final String NOT_STARTED_LABEL = "Not started";
    private static final String PASSING_FORMAT = "%d of %d passing";
    private static final String PASS_LABEL = "Pass";
    private static final String FAIL_LABEL = "Fail";
    private static final String NOT_CHECKED_LABEL = "Not checked";
    private static final String EMPTY_STRING_LABEL = "(empty string)";
    private static final String ALL_PASSING_MESSAGE = "Every case passes. Press Submit to mark it solved.";
    private static final String SOLVED_MESSAGE = "Solved. Every case passes.";
    private static final String TIMED_OUT_MESSAGE = "This pattern took too long to check and was stopped.";
    private static final String TOO_COMPLEX_MESSAGE = "This pattern was too complex to check.";
    private static final String INVALID_FALLBACK = "This pattern is not valid.";
    private static final String FAILURE_FALLBACK = "A test string does not give the expected result.";

    /** Shown when grading itself failed unexpectedly. */
    public static final String GRADING_FAILED_MESSAGE = "This pattern could not be checked. Edit it or try again.";

    /** Shown when a Submit could not be saved. */
    public static final String SUBMIT_SAVE_FAILED_MESSAGE = "Your answer could not be saved. "
            + "Check that the RegEz storage folder can be read and written, then press Submit again.";

    /** Shown while the pattern could not be saved. */
    public static final String PATTERN_SAVE_FAILED_MESSAGE =
            "Your pattern is not being saved. " + "Check that the RegEz storage folder can be read and written.";

    /** How the feedback line is styled. */
    public enum FeedbackKind {
        /** Nothing to say yet, such as before a pattern is typed. */
        NONE,
        /** The pattern does not compile (TUT-12), or it could not be checked or saved. */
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
     * @param text what it says: empty exactly when kind is NONE
     */
    public record Feedback(FeedbackKind kind, String text) {

        /** Feedback that shows nothing. */
        static final Feedback NONE = new Feedback(FeedbackKind.NONE, "");

        /**
         * Validates the feedback.
         *
         * @throws NullPointerException if kind or text is null
         * @throws IllegalArgumentException if text is empty for a kind other
         *     than NONE, or not empty for NONE
         */
        public Feedback {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(text, "text");
            if ((kind == FeedbackKind.NONE) != text.isEmpty()) {
                throw new IllegalArgumentException("Text must be empty exactly when kind is NONE");
            }
        }
    }

    private ExerciseText() {}

    /**
     * Describes how many test strings pass.
     *
     * @param passedCount the number passing
     * @param totalCount the number of test strings
     * @return text such as "4 of 5 passing"
     * @throws IllegalArgumentException if passedCount is negative or above totalCount
     */
    public static String passingSummary(int passedCount, int totalCount) {
        if (passedCount < 0 || passedCount > totalCount) {
            throw new IllegalArgumentException("Passed count " + passedCount + " is outside 0 to " + totalCount);
        }
        return String.format(PASSING_FORMAT, passedCount, totalCount);
    }

    /**
     * Describes an exercise on its collapsed row (TUT-4).
     *
     * @param status the exercise's saved status
     * @param result the latest grade, or null if nothing was graded yet
     * @param totalCount the number of test strings
     * @return "Solved"; "n of m passing" for any attempted grade, including
     *     an invalid or stopped pattern, or for an exercise already
     *     submitted; otherwise "Not started"
     * @throws NullPointerException if status is null
     */
    public static String collapsedSummary(ExerciseStatus status, GradeResult result, int totalCount) {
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
     * Gives each chip its outcome. Chips are listed should-match first,
     * then should-not-match, which is the order
     * {@link com.regez.core.model.content.Exercise#toGradeTestCases} grades them
     * in, so they pair up by position.
     *
     * @param result the latest grade, or null if nothing was graded yet
     * @param chipCount the number of chips
     * @return one outcome per chip; "not checked" for every chip without a result
     */
    public static List<TestCaseOutcome> chipOutcomes(GradeResult result, int chipCount) {
        List<GradeTestCaseResult> results = result == null ? List.of() : result.results();
        List<TestCaseOutcome> outcomes = new ArrayList<>(chipCount);
        for (int i = 0; i < chipCount; i++) {
            outcomes.add(i < results.size() ? results.get(i).outcome() : TestCaseOutcome.NEUTRAL);
        }
        return List.copyOf(outcomes);
    }

    /**
     * Names a test string's outcome, so pass and fail are not shown by
     * color alone (TUT-6).
     *
     * @param outcome the outcome
     * @return "Pass", "Fail", or "Not checked"
     * @throws NullPointerException if outcome is null
     */
    public static String outcomeLabel(TestCaseOutcome outcome) {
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
    public static String displayString(String testString) {
        return Objects.requireNonNull(testString, "testString").isEmpty() ? EMPTY_STRING_LABEL : testString;
    }

    /**
     * Builds the feedback line for a grade (TUT-8, TUT-12).
     *
     * @param result the latest grade, or null if nothing was graded yet
     * @param status the exercise's saved status
     * @return the syntax error for an invalid pattern; the too-long or
     *     too-complex warning for a pattern that was stopped; the first
     *     failing test string's message; a success line; or nothing
     * @throws NullPointerException if status is null
     */
    public static Feedback feedback(GradeResult result, ExerciseStatus status) {
        Objects.requireNonNull(status, "status");
        if (result == null) {
            return Feedback.NONE;
        }
        return switch (result.status()) {
            case EMPTY_PATTERN, CANCELLED -> Feedback.NONE;
            case INVALID_PATTERN -> new Feedback(
                    FeedbackKind.ERROR, orFallback(result.patternError(), INVALID_FALLBACK));
            case TIMED_OUT, TOO_COMPLEX -> new Feedback(FeedbackKind.WARNING, stoppedMessage(result));
            case COMPLETED -> completedFeedback(result, status);
        };
    }

    /**
     * Finds why a pattern was stopped. The grader attaches the warning to
     * the cases it did not run, so it is read from those rather than from
     * {@link GradeResult#firstFeedbackMessage}, which prefers an earlier
     * failure.
     *
     * @param result a timed-out or too-complex grade
     * @return the warning, or a general one for the grade's status if none
     *     was attached
     */
    private static String stoppedMessage(GradeResult result) {
        String fallback = result.status() == GradeStatus.TOO_COMPLEX ? TOO_COMPLEX_MESSAGE : TIMED_OUT_MESSAGE;
        return result.results().stream()
                .filter(each -> each.outcome() == TestCaseOutcome.NEUTRAL)
                .map(GradeTestCaseResult::message)
                .filter(message -> message != null && !message.isBlank())
                .findFirst()
                .orElse(fallback);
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
            String failure = result.firstFailureMessage();
            return new Feedback(FeedbackKind.FAILURE, orFallback(failure, FAILURE_FALLBACK));
        }
        String message = status == ExerciseStatus.SOLVED ? SOLVED_MESSAGE : ALL_PASSING_MESSAGE;
        return new Feedback(FeedbackKind.SUCCESS, message);
    }

    /**
     * Uses a fallback when a message is missing or blank, so an error or
     * failure is never shown as an empty line.
     *
     * @param message the message, or null
     * @param fallback the text to use instead
     * @return the message, or the fallback
     */
    private static String orFallback(String message, String fallback) {
        return message == null || message.isBlank() ? fallback : message;
    }
}
