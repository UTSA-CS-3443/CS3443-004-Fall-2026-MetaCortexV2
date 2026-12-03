/* *************************************************
 *  Purpose: Shared test exercise and grading helper
 *           for the Tutorial exercise tests.
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.content.Exercise;
import com.regez.core.model.content.TestString;
import com.regez.core.model.grading.GradeResult;
import com.regez.core.model.grading.GradeStatus;
import com.regez.core.model.grading.GradeTestCase;
import com.regez.core.model.grading.GradeTestCaseResult;
import com.regez.core.model.grading.Grader;
import com.regez.core.model.grading.TestCaseOutcome;
import com.regez.core.model.matching.MatchMode;
import com.regez.core.model.matching.MatchService;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Holds a small hex-digit exercise and grades patterns against it. */
public final class ExerciseFixtures {

    /** The custom failure message of the "F" should-match case (TUT-8). */
    static final String UPPERCASE_FAILURE = "Uppercase F failed. Your class only allows lowercase a to f.";

    /** A pattern that passes every case of {@link #HEX_DIGIT}. */
    public static final String PASSING_PATTERN = "^[0-9a-fA-F]$";

    /** The exercise's solution: passes every case, and differs from {@link #PASSING_PATTERN}. */
    static final String SOLUTION = "^[\\da-fA-F]$";

    /** A pattern that fails only the "F" case. */
    public static final String LOWERCASE_ONLY_PATTERN = "^[0-9a-f]$";

    /** A pattern that does not compile. */
    static final String INVALID_PATTERN = "[a-";

    /**
     * Three should-match strings and one should-not-match string, graded in
     * find mode; the test patterns are anchored with ^ and $.
     */
    public static final Exercise HEX_DIGIT = new Exercise(
            "2.1",
            "A hex digit",
            "Match one hex digit.",
            MatchMode.FIND,
            List.of(
                    new TestString("a", "The letter a is a hex digit."),
                    new TestString("7", "The digit 7 is a hex digit."),
                    new TestString("F", UPPERCASE_FAILURE)),
            List.of(new TestString("g", "The letter g is not a hex digit.")),
            "Allow both lowercase and uppercase letters a to f.",
            SOLUTION,
            "[\\da-fA-F] matches one digit or one letter a to f in either case.");

    private static final Grader GRADER = new Grader(new MatchService());
    private static final int NO_FLAGS = 0;

    /** The warning the grader attaches to cases it did not run. */
    static final String STOPPED_WARNING = "This pattern took too long and was stopped.";

    private ExerciseFixtures() {}

    /**
     * Builds a grade where the first case passed, the second failed, and
     * the pattern then ran too long, so the rest were not checked.
     *
     * @return the timed-out grade
     */
    static GradeResult timedOut() {
        List<GradeTestCase> cases = HEX_DIGIT.toGradeTestCases();
        List<GradeTestCaseResult> results = List.of(
                new GradeTestCaseResult(cases.get(0), TestCaseOutcome.PASS, null),
                new GradeTestCaseResult(cases.get(1), TestCaseOutcome.FAIL, "The digit 7 is a hex digit."),
                new GradeTestCaseResult(cases.get(2), TestCaseOutcome.NEUTRAL, STOPPED_WARNING),
                new GradeTestCaseResult(cases.get(3), TestCaseOutcome.NEUTRAL, STOPPED_WARNING));
        return new GradeResult(results, GradeStatus.TIMED_OUT, null);
    }

    /**
     * Grades a pattern against {@link #HEX_DIGIT} in the calling thread.
     *
     * @param pattern the pattern
     * @return the grade
     */
    public static GradeResult grade(String pattern) {
        return GRADER.grade(
                pattern, NO_FLAGS, HEX_DIGIT.toGradeTestCases(), HEX_DIGIT.matchMode(), new AtomicBoolean());
    }
}
