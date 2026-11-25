/* *************************************************
 *  Purpose: Shared test exercise and grading helper
 *           for the Tutorial exercise tests.
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.content.Exercise;
import com.regez.core.content.TestString;
import com.regez.core.grading.GradeResult;
import com.regez.core.grading.Grader;
import com.regez.core.matching.MatchMode;
import com.regez.core.matching.MatchService;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Builds a small hex-digit exercise and grades patterns against it. */
final class ExerciseFixtures {

    /** Fails on "F" with this message, so feedback tests can check it. */
    static final String UPPERCASE_FAILURE = "Uppercase F failed. Your class only allows lowercase a to f.";

    /** A pattern that passes every case of {@link #HEX_DIGIT}. */
    static final String PASSING_PATTERN = "^[0-9a-fA-F]$";

    /** A pattern that fails only the "F" case. */
    static final String LOWERCASE_ONLY_PATTERN = "^[0-9a-f]$";

    /** A pattern that does not compile. */
    static final String INVALID_PATTERN = "[a-";

    /** Three should-match strings and one should-not-match string, graded as a full match. */
    static final Exercise HEX_DIGIT = new Exercise(
            "2.1",
            "A hex digit",
            "Match one hex digit.",
            MatchMode.FIND,
            List.of(
                    new TestString("a", "The letter a is a hex digit."),
                    new TestString("7", "The digit 7 is a hex digit."),
                    new TestString("F", UPPERCASE_FAILURE)),
            List.of(new TestString("g", "The letter g is not a hex digit.")),
            null,
            PASSING_PATTERN,
            null);

    private static final Grader GRADER = new Grader(new MatchService());
    private static final int NO_FLAGS = 0;

    private ExerciseFixtures() {}

    /**
     * Grades a pattern against {@link #HEX_DIGIT} in the calling thread.
     *
     * @param pattern the pattern
     * @return the grade
     */
    static GradeResult grade(String pattern) {
        return GRADER.grade(
                pattern, NO_FLAGS, HEX_DIGIT.toGradeTestCases(), HEX_DIGIT.matchMode(), new AtomicBoolean());
    }
}
