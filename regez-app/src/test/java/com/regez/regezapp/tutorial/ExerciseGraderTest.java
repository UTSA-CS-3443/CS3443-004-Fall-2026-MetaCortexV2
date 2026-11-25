/* *************************************************
 *  Purpose: Tests ExerciseGrader, which grades in the
 *           background and drops cancelled results
 *           (TUT-6).
 ************************************************* */

package com.regez.regezapp.tutorial;

import static com.regez.regezapp.tutorial.ExerciseFixtures.HEX_DIGIT;
import static com.regez.regezapp.tutorial.ExerciseFixtures.PASSING_PATTERN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.grading.GradeResult;
import com.regez.core.grading.Grader;
import com.regez.core.matching.MatchService;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;

class ExerciseGraderTest {

    private static final Executor SAME_THREAD = Runnable::run;

    private final List<GradeResult> delivered = new ArrayList<>();
    private final List<Runnable> queuedResults = new ArrayList<>();

    @Test
    void deliversTheGrade() {
        ExerciseGrader grader = new ExerciseGrader(new Grader(new MatchService()), SAME_THREAD, SAME_THREAD);

        grader.grade(HEX_DIGIT, PASSING_PATTERN, delivered::add);

        assertEquals(1, delivered.size());
        assertTrue(delivered.get(0).passed());
    }

    @Test
    void cancelledGradeIsNotDelivered() {
        ExerciseGrader grader = new ExerciseGrader(new Grader(new MatchService()), SAME_THREAD, queuedResults::add);
        Runnable cancel = grader.grade(HEX_DIGIT, PASSING_PATTERN, delivered::add);

        cancel.run();
        queuedResults.forEach(Runnable::run);

        assertTrue(delivered.isEmpty());
    }

    @Test
    void nullArgumentsAreRejected() {
        ExerciseGrader grader = new ExerciseGrader(new Grader(new MatchService()), SAME_THREAD, SAME_THREAD);

        assertThrows(NullPointerException.class, () -> grader.grade(null, "a", delivered::add));
        assertThrows(NullPointerException.class, () -> grader.grade(HEX_DIGIT, null, delivered::add));
        assertThrows(NullPointerException.class, () -> grader.grade(HEX_DIGIT, "a", null));
        assertThrows(NullPointerException.class, () -> new ExerciseGrader(null, SAME_THREAD, SAME_THREAD));
    }
}
