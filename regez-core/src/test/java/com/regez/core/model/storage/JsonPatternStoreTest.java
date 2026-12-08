package com.regez.core.model.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Purpose: Tests for JsonPatternStore covering CRUD, duplicate names,
 *          warning flags, one-time seeding, restart persistence, and
 *          corrupt-file recovery.
 */
class JsonPatternStoreTest {

    @TempDir
    Path tempDir;

    private Path patternsFile;
    private Path settingsFile;

    @BeforeEach
    void setUp() {
        patternsFile = tempDir.resolve("patterns.json");
        settingsFile = tempDir.resolve("settings.json");
    }

    private JsonPatternStore open() {
        return new JsonPatternStore(patternsFile, new JsonSettings(settingsFile));
    }

    private JsonPatternStore openAt(String instant) {
        return new JsonPatternStore(
                patternsFile, new JsonSettings(settingsFile), Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
    }

    @Test
    void firstLaunchSeedsTheTwoExamples() {
        List<SavedPattern> all = open().getAll();

        assertEquals(
                List.of("Email address", "US ZIP code"),
                all.stream().map(SavedPattern::getName).toList());
        all.forEach(p -> assertFalse(p.hasWarning(), p.getName()));
    }

    @Test
    void seedingDoesNotRepeatAfterExamplesAreDeleted() {
        JsonPatternStore store = open();
        store.delete("Email address");
        store.delete("US ZIP code");

        assertTrue(open().getAll().isEmpty());
    }

    @Test
    void seedingDoesNotDuplicateOnSecondLaunch() {
        open();

        assertEquals(2, open().getAll().size());
    }

    @Test
    void seedingSkipsAnExampleNameThatIsAlreadyTaken() throws IOException {
        // Simulates a crash after the patterns were written but before
        // the seeded flag was.
        open();
        Files.writeString(settingsFile, "{\"schemaVersion\":1,\"examplesSeeded\":false,\"theme\":\"light\"}");

        assertEquals(2, open().getAll().size());
    }

    @Test
    void createStoresAndSurvivesRestart() {
        open().create("Digits", "\\d+", Pattern.CASE_INSENSITIVE);

        SavedPattern loaded = open().find("Digits").orElseThrow();

        assertEquals("\\d+", loaded.getPattern());
        assertEquals(Pattern.CASE_INSENSITIVE, loaded.getFlags());
        assertFalse(loaded.hasWarning());
    }

    @Test
    void duplicateNameIsRejectedCaseInsensitively() {
        JsonPatternStore store = open();
        store.create("Digits", "\\d+", 0);

        assertTrue(store.exists("  digits "));
        assertThrows(DuplicatePatternNameException.class, () -> store.create("DIGITS", "\\d", 0));
        assertEquals("\\d+", store.find("Digits").orElseThrow().getPattern());
    }

    @Test
    void rejectsBlankNameAndNullPattern() {
        JsonPatternStore store = open();

        assertThrows(IllegalArgumentException.class, () -> store.create(" ", "a", 0));
        assertThrows(IllegalArgumentException.class, () -> store.create(null, "a", 0));
        assertThrows(IllegalArgumentException.class, () -> store.create("x", null, 0));
    }

    @Test
    void invalidPatternIsStoredWithAWarning() {
        SavedPattern saved = open().create("Broken", "(unclosed", 0);

        assertTrue(saved.hasWarning());
        assertTrue(open().find("Broken").orElseThrow().hasWarning());
    }

    @Test
    void invalidFlagsAreStoredWithAWarning() {
        assertTrue(open().create("Bad flags", "a", 1 << 30).hasWarning());
    }

    @Test
    void updateKeepsCreatedAndBumpsUpdated() {
        openAt("2026-01-01T00:00:00Z").create("Digits", "\\d+", 0);

        SavedPattern updated = openAt("2026-02-01T00:00:00Z").update("digits", "\\d{3}", Pattern.MULTILINE);

        SavedPattern reloaded = open().find("Digits").orElseThrow();
        assertEquals("Digits", reloaded.getName());
        assertEquals("\\d{3}", reloaded.getPattern());
        assertEquals(Pattern.MULTILINE, reloaded.getFlags());
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), reloaded.getCreated());
        assertEquals(Instant.parse("2026-02-01T00:00:00Z"), reloaded.getUpdated());
        assertEquals(updated.getUpdated(), reloaded.getUpdated());
    }

    @Test
    void updateCanFixAWarning() {
        JsonPatternStore store = open();
        store.create("Broken", "(unclosed", 0);

        assertFalse(store.update("Broken", "(closed)", 0).hasWarning());
    }

    @Test
    void updateOfMissingNameIsRejected() {
        JsonPatternStore store = open();

        assertThrows(IllegalArgumentException.class, () -> store.update("Nope", "a", 0));
    }

    @Test
    void deleteRemovesTheEntryAndPersists() {
        JsonPatternStore store = open();
        store.create("Digits", "\\d+", 0);

        assertTrue(store.delete("DIGITS"));
        assertFalse(store.delete("Digits"));

        assertFalse(open().exists("Digits"));
    }

    @Test
    void corruptFileIsBackedUpAndReplacedWithAFreshStore() throws IOException {
        Files.writeString(patternsFile, "{ this is not json");

        JsonPatternStore store = open();

        assertEquals("{ this is not json", Files.readString(tempDir.resolve("patterns.json.bak")));
        // The seeded flag was never set, so the fresh store still gets its examples.
        assertEquals(2, store.getAll().size());
        store.create("After", "a", 0);
        assertTrue(open().exists("After"));
    }

    @Test
    void entryMissingRequiredFieldsCountsAsCorrupt() throws IOException {
        Files.writeString(patternsFile, "{\"schemaVersion\":1,\"patterns\":[{\"name\":\"x\"}]}");

        open();

        assertTrue(Files.exists(tempDir.resolve("patterns.json.bak")));
    }

    @Test
    void duplicateNamesInTheFileCountAsCorrupt() throws IOException {
        String entry = "{\"name\":\"x\",\"pattern\":\"a\",\"flags\":0,"
                + "\"created\":\"2026-01-01T00:00:00Z\",\"updated\":\"2026-01-01T00:00:00Z\"}";
        Files.writeString(patternsFile, "{\"schemaVersion\":1,\"patterns\":[" + entry + "," + entry + "]}");

        open();

        assertTrue(Files.exists(tempDir.resolve("patterns.json.bak")));
    }

    @Test
    void failedWriteLeavesTheStoreUnchanged() throws IOException {
        JsonPatternStore store = open();
        // Replace the file with a non-empty directory so the rename fails.
        Files.delete(patternsFile);
        Files.createDirectory(patternsFile);
        Files.createFile(patternsFile.resolve("blocker"));

        assertThrows(UncheckedIOException.class, () -> store.create("Nope", "a", 0));
        assertFalse(store.exists("Nope"));
    }
}
