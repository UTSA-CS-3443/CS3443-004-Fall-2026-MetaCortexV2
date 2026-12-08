package com.regez.core.model.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.regez.core.model.grading.ExerciseStatus;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Purpose: Tests for JsonProgressStore covering defaults, saving,
 *          restart persistence, and argument checks.
 */
class JsonProgressStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void untouchedExerciseIsNotStarted() {
        ExerciseProgress progress = new JsonProgressStore(tempDir.resolve("progress.json")).get("ex-1");

        assertEquals(ExerciseStatus.NOT_STARTED, progress.status());
        assertEquals("", progress.lastPattern());
    }

    @Test
    void progressSurvivesASimulatedRestart() {
        Path file = tempDir.resolve("progress.json");
        ProgressStore first = new JsonProgressStore(file);
        first.save("ex-1", ExerciseStatus.IN_PROGRESS, "\\d+");
        first.save("ex-2", ExerciseStatus.SOLVED, "[a-z]+");
        first.save("ex-1", ExerciseStatus.SOLVED, "\\d{3}");

        ProgressStore second = new JsonProgressStore(file);

        assertEquals(new ExerciseProgress(ExerciseStatus.SOLVED, "\\d{3}"), second.get("ex-1"));
        assertEquals(new ExerciseProgress(ExerciseStatus.SOLVED, "[a-z]+"), second.get("ex-2"));
        assertEquals(ExerciseStatus.NOT_STARTED, second.get("ex-3").status());
    }

    @Test
    void statusLabelsMatchTheSpec() {
        assertEquals("Not started", ExerciseStatus.NOT_STARTED.getLabel());
        assertEquals("In progress", ExerciseStatus.IN_PROGRESS.getLabel());
        assertEquals("Solved", ExerciseStatus.SOLVED.getLabel());
    }

    @Test
    void failedWriteLeavesTheStoreUnchanged() throws IOException {
        Path file = tempDir.resolve("progress.json");
        JsonProgressStore store = new JsonProgressStore(file);
        store.save("ex-1", ExerciseStatus.IN_PROGRESS, "\\d+");
        // Replace the file with a non-empty directory so the rename fails.
        Files.delete(file);
        Files.createDirectory(file);
        Files.createFile(file.resolve("blocker"));

        // A brand-new id is rolled back out, an existing one is restored.
        assertThrows(UncheckedIOException.class, () -> store.save("ex-2", ExerciseStatus.SOLVED, "x"));
        assertThrows(UncheckedIOException.class, () -> store.save("ex-1", ExerciseStatus.SOLVED, "y"));

        assertEquals(ExerciseStatus.NOT_STARTED, store.get("ex-2").status());
        assertEquals(new ExerciseProgress(ExerciseStatus.IN_PROGRESS, "\\d+"), store.get("ex-1"));
    }

    @Test
    void rejectsBadArguments() {
        ProgressStore store = new JsonProgressStore(tempDir.resolve("progress.json"));

        assertThrows(IllegalArgumentException.class, () -> store.get(" "));
        assertThrows(IllegalArgumentException.class, () -> store.save(null, ExerciseStatus.SOLVED, "a"));
        assertThrows(IllegalArgumentException.class, () -> store.save("a", null, "a"));
        assertThrows(IllegalArgumentException.class, () -> store.save("a", ExerciseStatus.SOLVED, null));
    }
}
