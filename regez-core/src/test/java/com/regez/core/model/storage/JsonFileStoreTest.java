package com.regez.core.model.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.grading.ExerciseStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Purpose: Tests for the shared JSON file handling: every flavour of
 *          corrupt file is backed up and replaced, and writes leave
 *          no temp files behind.
 */
class JsonFileStoreTest {

    @TempDir
    Path tempDir;

    private ProgressStore open(Path file) {
        return new JsonProgressStore(file);
    }

    private void assertBackedUpAndReplaced(Path file, byte[] original) throws IOException {
        Path backup = tempDir.resolve(file.getFileName() + ".bak");
        assertArrayEquals(original, Files.readAllBytes(backup));
        assertTrue(Files.readString(file).contains("\"schemaVersion\": 1"));
    }

    @Test
    void emptyFileIsCorrupt() throws IOException {
        Path file = tempDir.resolve("progress.json");
        Files.write(file, new byte[0]);

        open(file);

        assertBackedUpAndReplaced(file, new byte[0]);
    }

    @Test
    void invalidUtf8IsCorrupt() throws IOException {
        Path file = tempDir.resolve("progress.json");
        byte[] garbage = {(byte) 0xC3, (byte) 0x28, (byte) 0xFF};
        Files.write(file, garbage);

        open(file);

        assertBackedUpAndReplaced(file, garbage);
    }

    @Test
    void jsonThatIsNotAnObjectIsCorrupt() throws IOException {
        Path file = tempDir.resolve("progress.json");
        Files.writeString(file, "[1, 2, 3]");

        open(file);

        assertBackedUpAndReplaced(file, "[1, 2, 3]".getBytes());
    }

    @Test
    void missingSchemaVersionIsCorrupt() throws IOException {
        Path file = tempDir.resolve("progress.json");
        Files.writeString(file, "{\"exercises\":{}}");

        open(file);

        assertBackedUpAndReplaced(file, "{\"exercises\":{}}".getBytes());
    }

    @Test
    void newerSchemaVersionIsBackedUpRatherThanOverwritten() throws IOException {
        Path file = tempDir.resolve("progress.json");
        String future = "{\"schemaVersion\":99,\"exercises\":{}}";
        Files.writeString(file, future);

        open(file);

        assertBackedUpAndReplaced(file, future.getBytes());
    }

    @Test
    void unknownStatusStringIsCorrupt() throws IOException {
        Path file = tempDir.resolve("progress.json");
        String bad = "{\"schemaVersion\":1,\"exercises\":{\"a\":{\"status\":\"DONE\",\"lastPattern\":\"x\"}}}";
        Files.writeString(file, bad);

        open(file);

        assertBackedUpAndReplaced(file, bad.getBytes());
    }

    @Test
    void anOlderBackupIsReplacedByTheNewest() throws IOException {
        Path file = tempDir.resolve("progress.json");
        Files.writeString(file, "first");
        open(file);
        Files.writeString(file, "second");

        open(file);

        assertEquals("second", Files.readString(tempDir.resolve("progress.json.bak")));
    }

    @Test
    void validFileIsNotBackedUp() {
        Path file = tempDir.resolve("progress.json");
        open(file).save("a", ExerciseStatus.SOLVED, "x");

        open(file);

        assertFalse(Files.exists(tempDir.resolve("progress.json.bak")));
    }

    @Test
    void writesLeaveNoTempFilesBehind() throws IOException {
        Path file = tempDir.resolve("nested/dir/progress.json");
        ProgressStore store = open(file);
        store.save("a", ExerciseStatus.IN_PROGRESS, "x");
        store.save("b", ExerciseStatus.SOLVED, "y");

        try (Stream<Path> files = Files.list(file.getParent())) {
            assertEquals(
                    List.of("progress.json"),
                    files.map(p -> p.getFileName().toString()).toList());
        }
    }
}
