/* *************************************************
 *  Purpose: Tests that JsonContentLoader parses lesson
 *           and reference JSON into domain objects and
 *           reports every content defect as a
 *           ContentLoadException naming the file.
 ************************************************* */
package com.regez.core.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.matching.MatchMode;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class JsonContentLoaderTest {

    private static final String FIXTURE_ROOT = ContentFiles.CONTENT_ROOT + "test-fixtures/";
    private static final String VALID_LESSON = "valid.json";

    private final JsonContentLoader loader = new JsonContentLoader();

    @Test
    void loadsEveryRegisteredLesson() {
        List<Lesson> lessons = loader.loadLessons();

        assertEquals(ContentFiles.LESSON_FILES.size(), lessons.size());
    }

    @Test
    void lessonsHaveExercises() {
        List<Lesson> lessons = loader.loadLessons();

        for (Lesson lesson : lessons) {
            assertFalse(lesson.exercises().isEmpty(), lesson.id() + " has no exercises");
        }
    }

    @Test
    void firstLessonParsedCorrectly() {
        Lesson first = loader.loadLessons().get(0);

        assertEquals("lesson-01", first.id());
        assertEquals("Literals", first.title());
        assertFalse(first.explanation().isBlank());
        assertEquals(2, first.exercises().size());

        Exercise ex = first.exercises().get(0);
        assertEquals("1.1", ex.id());
        assertEquals("Find a word", ex.title());
        assertEquals(MatchMode.FIND, ex.matchMode());
        assertEquals("cat", ex.solution());
        assertEquals(3, ex.shouldMatch().size());
        assertEquals(3, ex.shouldNotMatch().size());
    }

    @Test
    void bundledLessonsIncludeHintsAndSolutionNotes() {
        List<Exercise> exercises = loader.loadLessons().stream()
                .flatMap(l -> l.exercises().stream())
                .toList();

        assertTrue(exercises.stream().anyMatch(e -> e.hint() != null), "No bundled exercise has a hint");
        assertTrue(
                exercises.stream().anyMatch(e -> e.solutionNote() != null), "No bundled exercise has a solution note");
    }

    @Test
    void loadsReferenceCategories() {
        List<ReferenceCategory> categories = loader.loadReferenceCategories();

        assertFalse(categories.isEmpty());
        assertTrue(categories.size() >= 5, "Expected at least 5 reference categories");

        for (ReferenceCategory cat : categories) {
            assertFalse(cat.category().isBlank());
            assertFalse(cat.tokens().isEmpty(), cat.category() + " has no tokens");
        }
    }

    @Test
    void referenceTokensHaveInsertFieldWhereExpected() {
        List<ReferenceCategory> categories = loader.loadReferenceCategories();
        ReferenceToken quantifier = categories.stream()
                .flatMap(c -> c.tokens().stream())
                .filter(t -> t.token().equals("{n}"))
                .findFirst()
                .orElse(null);

        assertNotNull(quantifier, "{n} token should exist in reference");
        assertEquals("{3}", quantifier.insert());
    }

    @Test
    void returnedListsAreUnmodifiable() {
        List<Lesson> lessons = loader.loadLessons();
        List<ReferenceCategory> categories = loader.loadReferenceCategories();

        assertThrows(UnsupportedOperationException.class, () -> lessons.add(null));
        assertThrows(UnsupportedOperationException.class, () -> categories.add(null));
    }

    @Test
    void fixtureLessonFieldsAreParsed() {
        Lesson lesson = loadFixtureLesson(VALID_LESSON);

        assertEquals("lesson-01", lesson.id());
        assertEquals("Fixture lesson", lesson.title());
        assertEquals("A lesson used by loader tests.", lesson.explanation());

        Exercise fullMatch = lesson.exercises().get(0);
        assertEquals(MatchMode.FULL_MATCH, fullMatch.matchMode());
        assertEquals("cat", fullMatch.solution());
        assertEquals("Full-match mode rejects extra text.", fullMatch.solutionNote());
        assertEquals(List.of(new TestString("cat", "Should match cat")), fullMatch.shouldMatch());
        assertEquals(List.of(new TestString("cats", "Should not match cats")), fullMatch.shouldNotMatch());

        Exercise find = lesson.exercises().get(1);
        assertEquals(MatchMode.FIND, find.matchMode());
    }

    @Test
    void explicitNullOptionalFieldIsTreatedAsAbsent() {
        Exercise exercise = loadFixtureLesson(VALID_LESSON).exercises().get(0);

        assertNull(exercise.hint());
    }

    @Test
    void absentOptionalFieldsAreNull() {
        Exercise exercise = loadFixtureLesson(VALID_LESSON).exercises().get(1);

        assertNull(exercise.hint());
        assertNull(exercise.solutionNote());
    }

    @Test
    void fixtureReferenceTokensParseInsertWhenPresentOrNull() {
        List<ReferenceToken> tokens = fixtureLoader("reference-valid/", List.of())
                .loadReferenceCategories()
                .get(0)
                .tokens();

        assertEquals(new ReferenceToken("{n}", "Exactly n times", "{3}"), tokens.get(0));
        assertEquals(new ReferenceToken("*", "Zero or more times", null), tokens.get(1));
        assertEquals(new ReferenceToken("+", "One or more times", null), tokens.get(2));
    }

    @Test
    void missingLessonFileThrowsNamingPath() {
        ContentLoadException e = assertThrows(ContentLoadException.class, () -> loadFixtureLesson("absent.json"));

        assertTrue(e.getMessage().contains("Resource not found"), e.getMessage());
        assertTrue(e.getMessage().contains("absent.json"), e.getMessage());
    }

    @Test
    void missingReferenceFileThrowsNamingPath() {
        JsonContentLoader noReference = fixtureLoader("", List.of());

        ContentLoadException e = assertThrows(ContentLoadException.class, noReference::loadReferenceCategories);

        assertTrue(e.getMessage().contains("Resource not found"), e.getMessage());
        assertTrue(e.getMessage().contains(ContentFiles.REFERENCE_FILE), e.getMessage());
    }

    @Test
    void malformedJsonKeepsParserCause() {
        ContentLoadException e = assertThrows(ContentLoadException.class, () -> loadFixtureLesson("malformed.json"));

        assertTrue(e.getMessage().contains("Malformed JSON"), e.getMessage());
        assertNotNull(e.getCause(), "Parser exception should be kept as the cause");
    }

    @Test
    void recordRejectionKeepsCause() {
        ContentLoadException e = assertThrows(ContentLoadException.class, () -> loadFixtureLesson("blank-title.json"));

        assertTrue(e.getCause() instanceof IllegalArgumentException, "Record exception should be kept as the cause");
    }

    @TestFactory
    Stream<DynamicTest> defectiveLessonThrowsContentLoadExceptionNamingFile() {
        return Stream.of(
                        new Defect("empty.json", "expected a JSON object"),
                        new Defect("top-level-array.json", "expected a JSON object"),
                        new Defect("malformed.json", "Malformed JSON"),
                        new Defect("missing-schema-version.json", "missing required field 'schema-version'"),
                        new Defect("unsupported-schema-version.json", "unsupported schema-version"),
                        new Defect("missing-title.json", "missing required field 'title'"),
                        new Defect("null-title.json", "missing required field 'title'"),
                        new Defect("title-not-string.json", "field 'title' must be a string"),
                        new Defect("blank-title.json", "Lesson title must not be null or blank"),
                        new Defect("exercises-not-array.json", "field 'exercises' must be an array"),
                        new Defect("exercise-not-object.json", "exercises[2]: expected a JSON object"),
                        new Defect("exercise-trailing-comma.json", "exercises[2]: expected a JSON object"),
                        new Defect("solution-array.json", "exercise 1.1: field 'solution' must be a string"),
                        new Defect("solution-number.json", "exercise 1.1: field 'solution' must be a string"),
                        new Defect("hint-not-string.json", "exercise 1.1: field 'hint' must be a string"),
                        new Defect("unknown-match-mode.json", "unrecognized match-mode 'partial'"),
                        new Defect("empty-should-match.json", "exercise 1.1: Should-match list must not be"),
                        new Defect(
                                "missing-failure-message.json",
                                "should-match[0]: missing required field 'failure-message'"))
                .map(defect -> DynamicTest.dynamicTest(
                        defect.file(),
                        () -> assertThrowsWithMessage(
                                () -> loadFixtureLesson(defect.file()), defect.file(), defect.expectedMessage())));
    }

    @TestFactory
    Stream<DynamicTest> defectiveReferenceThrowsContentLoadExceptionNamingFile() {
        return Stream.of(
                        new Defect("reference-blank-meaning/", "tokens[0]: Meaning must not be null or blank"),
                        new Defect("reference-token-not-object/", "tokens[0]: expected a JSON object"))
                .map(defect -> DynamicTest.dynamicTest(
                        defect.file(),
                        () -> assertThrowsWithMessage(
                                () -> fixtureLoader(defect.file(), List.of()).loadReferenceCategories(),
                                ContentFiles.REFERENCE_FILE,
                                defect.expectedMessage())));
    }

    /**
     * A defective fixture and the text its error message must contain.
     *
     * @param file the fixture lesson file, or reference fixture directory
     * @param expectedMessage text the ContentLoadException message must contain
     */
    private record Defect(String file, String expectedMessage) {}

    /**
     * Creates a loader that reads from a fixture directory.
     *
     * @param subdirectory directory under the fixture root, with a trailing slash, or empty
     * @param lessonFiles lesson file names under that directory's lessons folder
     * @return the loader
     */
    private static JsonContentLoader fixtureLoader(String subdirectory, List<String> lessonFiles) {
        return new JsonContentLoader(FIXTURE_ROOT + subdirectory, lessonFiles);
    }

    /**
     * Loads a single fixture lesson file.
     *
     * @param file the lesson file name under the fixture lessons folder
     * @return the parsed lesson
     */
    private static Lesson loadFixtureLesson(String file) {
        return fixtureLoader("", List.of(file)).loadLessons().get(0);
    }

    /**
     * Asserts that loading throws a ContentLoadException whose message names
     * the file and contains the expected text.
     *
     * @param load the load call expected to fail
     * @param file the file name the message must contain
     * @param expectedMessage text the message must contain
     */
    private static void assertThrowsWithMessage(Runnable load, String file, String expectedMessage) {
        ContentLoadException e = assertThrows(ContentLoadException.class, load::run);
        assertTrue(e.getMessage().contains(file), "Message should name " + file + ": " + e.getMessage());
        assertTrue(
                e.getMessage().contains(expectedMessage),
                "Message should contain '" + expectedMessage + "': " + e.getMessage());
    }
}
