package com.regez.core.model.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.regez.core.model.grading.ExerciseStatus;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for InMemoryProgressStore covering defaults,
 *          replacing entries, and argument checks.
 */
class InMemoryProgressStoreTest {

    private final ProgressStore store = new InMemoryProgressStore();

    @Test
    void untouchedExerciseIsNotStarted() {
        assertEquals(new ExerciseProgress(ExerciseStatus.NOT_STARTED, ""), store.get("ex-1"));
    }

    @Test
    void saveReplacesTheEarlierEntry() {
        store.save("ex-1", ExerciseStatus.IN_PROGRESS, "a");
        store.save("ex-1", ExerciseStatus.SOLVED, "b");

        assertEquals(new ExerciseProgress(ExerciseStatus.SOLVED, "b"), store.get("ex-1"));
    }

    @Test
    void rejectsBadArguments() {
        assertThrows(IllegalArgumentException.class, () -> store.get(" "));
        assertThrows(IllegalArgumentException.class, () -> store.get(null));
        assertThrows(IllegalArgumentException.class, () -> store.save(null, ExerciseStatus.SOLVED, "a"));
        assertThrows(IllegalArgumentException.class, () -> store.save("a", null, "a"));
        assertThrows(IllegalArgumentException.class, () -> store.save("a", ExerciseStatus.SOLVED, null));
    }
}
