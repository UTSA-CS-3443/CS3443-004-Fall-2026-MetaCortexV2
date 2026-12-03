/* *************************************************
 *  Purpose: Tests that JsonContentLoader parses lesson
 *           and reference JSON into domain objects and
 *           reports the defects it detects as a
 *           ContentLoadException naming the file.
 ************************************************* */
package com.regez.core.model.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.regez.core.model.matching.MatchMode;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class JsonContentLoaderTest {

    private static final String FIXTURE_ROOT = ContentFiles.CONTENT_ROOT + "test-fixtures/";
    private static final String VALID_LESSON = "valid.json";
    private static final String VALID_REFERENCE_DIR = "reference-valid/";
    private static final String JSON_EXTENSION = ".json";

    /** Number of reference categories the product spec requires (REF-2). */
    private static final int REF_2_CATEGORY_COUNT = 6;

    /** Cuts the valid lesson off halfway, leaving unterminated JSON. */
    private static final UnaryOperator<String> TRUNCATED = text -> text.substring(0, text.length() / 2);

    private static final Consumer<JsonObject> BLANK_TITLE = lesson -> lesson.addProperty("title", "  ");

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

        assertEquals(REF_2_CATEGORY_COUNT, categories.size(), "REF-2 requires six reference categories");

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
        List<ReferenceToken> tokens = fixtureLoader(VALID_REFERENCE_DIR, List.of())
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
    void readFailureIsReportedAsUnreadableNotMalformed() {
        IOException readFailure = new IOException("disk error");
        JsonContentLoader failingRead =
                new JsonContentLoader(FIXTURE_ROOT, List.of(VALID_LESSON), path -> new InputStream() {
                    @Override
                    public int read() throws IOException {
                        throw readFailure;
                    }
                });

        ContentLoadException e = assertThrows(ContentLoadException.class, failingRead::loadLessons);

        assertTrue(e.getMessage().contains("Failed to read resource"), e.getMessage());
        assertTrue(e.getMessage().contains(VALID_LESSON), e.getMessage());
    }

    @Test
    void exerciseIdReusedInAnotherLessonThrowsNamingBothFiles() {
        String validLesson = readFixture(FIXTURE_ROOT + ContentFiles.LESSONS_DIR + VALID_LESSON);
        JsonContentLoader twoCopies = new JsonContentLoader(
                FIXTURE_ROOT, List.of("first.json", "second.json"), path -> toStream(validLesson));

        ContentLoadException e = assertThrows(ContentLoadException.class, twoCopies::loadLessons);

        assertTrue(
                e.getMessage().contains("second.json: duplicate exercise id '1.1', first used in first.json"),
                e.getMessage());
    }

    @Test
    void malformedJsonKeepsParserCause() {
        ContentLoadException e =
                assertThrows(ContentLoadException.class, () -> loadEditedLesson("malformed.json", TRUNCATED));

        assertTrue(e.getMessage().contains("Malformed JSON"), e.getMessage());
        assertNotNull(e.getCause(), "Parser exception should be kept as the cause");
    }

    @Test
    void recordRejectionKeepsCause() {
        ContentLoadException e = assertThrows(
                ContentLoadException.class, () -> loadEditedLesson("blank-title.json", objectEdit(BLANK_TITLE)));

        assertTrue(e.getCause() instanceof IllegalArgumentException, "Record exception should be kept as the cause");
    }

    /**
     * Defects in a lesson file's text that cannot be built by editing a
     * JSON object: invalid syntax, or a root that is not an object.
     *
     * @return one test per defect
     */
    @TestFactory
    Stream<DynamicTest> lessonTextDefectThrowsContentLoadExceptionNamingFile() {
        return Stream.of(
                        new TextDefect("empty", text -> "", "expected a JSON object"),
                        new TextDefect("top-level-array", text -> "[]", "expected a JSON object"),
                        new TextDefect("malformed", TRUNCATED, "Malformed JSON"),
                        new TextDefect("comment", text -> "// lesson metadata\n" + text, "Malformed JSON"),
                        new TextDefect(
                                "single-quotes",
                                text -> text.replace("\"title\": \"Fixture lesson\"", "'title': 'Fixture lesson'"),
                                "Malformed JSON"),
                        new TextDefect(
                                "unquoted-name",
                                text -> text.replace("\"title\": \"Fixture lesson\"", "title: \"Fixture lesson\""),
                                "Malformed JSON"),
                        new TextDefect(
                                "nan-value",
                                text -> text.replace("\"schema-version\": 1", "\"schema-version\": NaN"),
                                "Malformed JSON"),
                        new TextDefect("trailing-content", text -> text + " extra", "Malformed JSON"),
                        new TextDefect(
                                "exercise-trailing-comma", text -> insertBeforeLast(text, "]", ","), "Malformed JSON"))
                .map(defect -> lessonDefectTest(defect.name(), defect.edit(), defect.expectedMessage()));
    }

    /**
     * Defects in a lesson's fields and values, each made by one edit to the
     * parsed valid lesson.
     *
     * @return one test per defect
     */
    @TestFactory
    Stream<DynamicTest> lessonFieldDefectThrowsContentLoadExceptionNamingFile() {
        return Stream.of(
                        new ObjectDefect(
                                "missing-schema-version",
                                lesson -> lesson.remove("schema-version"),
                                "missing required field 'schema-version'"),
                        new ObjectDefect(
                                "unsupported-schema-version",
                                lesson -> lesson.addProperty("schema-version", 2),
                                "unsupported schema-version"),
                        new ObjectDefect(
                                "schema-version-fraction",
                                lesson -> lesson.addProperty("schema-version", 1.5),
                                "unsupported schema-version"),
                        new ObjectDefect(
                                "schema-version-overflow",
                                lesson -> lesson.addProperty("schema-version", 4294967297L),
                                "unsupported schema-version"),
                        new ObjectDefect(
                                "schema-version-huge-exponent",
                                lesson -> lesson.addProperty("schema-version", new BigDecimal("1e100000")),
                                "unsupported schema-version"),
                        new ObjectDefect(
                                "missing-title", lesson -> lesson.remove("title"), "missing required field 'title'"),
                        new ObjectDefect(
                                "null-title",
                                lesson -> lesson.add("title", JsonNull.INSTANCE),
                                "missing required field 'title'"),
                        new ObjectDefect(
                                "title-not-string",
                                lesson -> lesson.add("title", new JsonObject()),
                                "field 'title' must be a string"),
                        new ObjectDefect("blank-title", BLANK_TITLE, "Lesson title must not be null or blank"),
                        new ObjectDefect(
                                "exercises-not-array",
                                lesson -> lesson.add("exercises", new JsonObject()),
                                "field 'exercises' must be an array"),
                        new ObjectDefect(
                                "exercise-missing-id",
                                lesson -> firstExercise(lesson).remove("id"),
                                "exercises[0]: missing required field 'id'"),
                        new ObjectDefect(
                                "exercise-id-not-string",
                                lesson -> firstExercise(lesson).addProperty("id", 1.1),
                                "exercises[0]: field 'id' must be a string"),
                        new ObjectDefect(
                                "duplicate-exercise-id",
                                lesson -> lesson.getAsJsonArray("exercises")
                                        .get(1)
                                        .getAsJsonObject()
                                        .addProperty("id", "1.1"),
                                "duplicate exercise id '1.1'"),
                        new ObjectDefect(
                                "exercise-not-object",
                                lesson -> lesson.getAsJsonArray("exercises").add("1.3"),
                                "exercises[2]: expected a JSON object"),
                        new ObjectDefect(
                                "solution-array",
                                lesson -> firstExercise(lesson).add("solution", new JsonArray()),
                                "exercise 1.1: field 'solution' must be a string"),
                        new ObjectDefect(
                                "solution-number",
                                lesson -> firstExercise(lesson).addProperty("solution", 5),
                                "exercise 1.1: field 'solution' must be a string"),
                        new ObjectDefect(
                                "hint-not-string",
                                lesson -> firstExercise(lesson).addProperty("hint", 5),
                                "exercise 1.1: field 'hint' must be a string"),
                        new ObjectDefect(
                                "unknown-match-mode",
                                lesson -> firstExercise(lesson).addProperty("match-mode", "partial"),
                                "unrecognized match-mode 'partial'"),
                        new ObjectDefect(
                                "empty-should-match",
                                lesson -> firstExercise(lesson).add("should-match", new JsonArray()),
                                "exercise 1.1: Should-match list must not be"),
                        new ObjectDefect(
                                "missing-failure-message",
                                lesson -> firstExercise(lesson)
                                        .getAsJsonArray("should-match")
                                        .get(0)
                                        .getAsJsonObject()
                                        .remove("failure-message"),
                                "should-match[0]: missing required field 'failure-message'"))
                .map(defect -> lessonDefectTest(defect.name(), objectEdit(defect.edit()), defect.expectedMessage()));
    }

    @TestFactory
    Stream<DynamicTest> referenceFieldDefectThrowsContentLoadExceptionNamingFile() {
        return Stream.of(
                        new ObjectDefect(
                                "blank-meaning",
                                reference -> firstCategoryTokens(reference)
                                        .get(1)
                                        .getAsJsonObject()
                                        .addProperty("meaning", " "),
                                "tokens[1]: Meaning must not be null or blank"),
                        new ObjectDefect(
                                "empty-categories",
                                reference -> reference.add("categories", new JsonArray()),
                                "field 'categories' must not be empty"),
                        new ObjectDefect(
                                "missing-category-name",
                                reference -> firstCategory(reference).remove("category"),
                                "categories[0]: missing required field 'category'"),
                        new ObjectDefect(
                                "category-name-not-string",
                                reference -> firstCategory(reference).addProperty("category", 5),
                                "categories[0]: field 'category' must be a string"),
                        new ObjectDefect(
                                "token-not-object",
                                reference -> firstCategoryTokens(reference).set(0, new JsonPrimitive("*")),
                                "tokens[0]: expected a JSON object"))
                .map(defect -> DynamicTest.dynamicTest(
                        defect.name(),
                        () -> assertThrowsWithMessage(
                                () -> loadEditedReference(objectEdit(defect.edit())),
                                ContentFiles.REFERENCE_FILE,
                                defect.expectedMessage())));
    }

    /**
     * A defect made by editing a valid fixture's text, and the text its
     * error message must contain.
     *
     * @param name the case name, also used as the lesson file name
     * @param edit turns the valid fixture text into the defective text
     * @param expectedMessage text the ContentLoadException message must contain
     */
    private record TextDefect(String name, UnaryOperator<String> edit, String expectedMessage) {}

    /**
     * A defect made by editing a valid fixture's parsed root object, and
     * the text its error message must contain.
     *
     * @param name the case name, also used as the lesson file name
     * @param edit changes the valid fixture's root object in place
     * @param expectedMessage text the ContentLoadException message must contain
     */
    private record ObjectDefect(String name, Consumer<JsonObject> edit, String expectedMessage) {}

    /**
     * Builds a test that loads an edited valid lesson and checks the error.
     *
     * @param name the case name, also used as the lesson file name
     * @param edit turns the valid lesson text into the defective text
     * @param expectedMessage text the ContentLoadException message must contain
     * @return the test
     */
    private static DynamicTest lessonDefectTest(String name, UnaryOperator<String> edit, String expectedMessage) {
        String file = name + JSON_EXTENSION;
        return DynamicTest.dynamicTest(
                name, () -> assertThrowsWithMessage(() -> loadEditedLesson(file, edit), file, expectedMessage));
    }

    /**
     * Turns an edit of a parsed JSON object into an edit of JSON text.
     *
     * @param edit changes the root object in place
     * @return an edit that parses the text, applies the change, and writes the object back as JSON
     */
    private static UnaryOperator<String> objectEdit(Consumer<JsonObject> edit) {
        return text -> {
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            edit.accept(root);
            return root.toString();
        };
    }

    /**
     * Returns the first exercise of a parsed lesson.
     *
     * @param lesson the lesson's root object
     * @return the first exercise object, which edits change in place
     */
    private static JsonObject firstExercise(JsonObject lesson) {
        return lesson.getAsJsonArray("exercises").get(0).getAsJsonObject();
    }

    /**
     * Returns the token array of the first category in a parsed reference file.
     *
     * @param reference the reference file's root object
     * @return the token array, which edits change in place
     */
    private static JsonArray firstCategoryTokens(JsonObject reference) {
        return firstCategory(reference).getAsJsonArray("tokens");
    }

    /**
     * Returns the first category of a parsed reference file.
     *
     * @param reference the reference file's root object
     * @return the first category object, which edits change in place
     */
    private static JsonObject firstCategory(JsonObject reference) {
        return reference.getAsJsonArray("categories").get(0).getAsJsonObject();
    }

    /**
     * Inserts text just before the last occurrence of a marker.
     *
     * @param text the text to edit
     * @param marker text that must appear at least once
     * @param insertion text to insert
     * @return the edited text
     */
    private static String insertBeforeLast(String text, String marker, String insertion) {
        int index = text.lastIndexOf(marker);
        assertTrue(index >= 0, "Fixture does not contain: " + marker);
        return text.substring(0, index) + insertion + text.substring(index);
    }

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
     * Loads the valid fixture lesson after applying an edit, as if it were
     * a lesson file with the given name.
     *
     * @param file the lesson file name the loader reports in errors
     * @param edit turns the valid lesson text into the text to load
     * @return the parsed lesson
     */
    private static Lesson loadEditedLesson(String file, UnaryOperator<String> edit) {
        String text = edit.apply(readFixture(FIXTURE_ROOT + ContentFiles.LESSONS_DIR + VALID_LESSON));
        return new JsonContentLoader(FIXTURE_ROOT, List.of(file), path -> toStream(text))
                .loadLessons()
                .get(0);
    }

    /**
     * Loads the valid fixture reference file after applying an edit.
     *
     * @param edit turns the valid reference text into the text to load
     * @return the parsed reference categories
     */
    private static List<ReferenceCategory> loadEditedReference(UnaryOperator<String> edit) {
        String text = edit.apply(readFixture(FIXTURE_ROOT + VALID_REFERENCE_DIR + ContentFiles.REFERENCE_FILE));
        return new JsonContentLoader(FIXTURE_ROOT, List.of(), path -> toStream(text)).loadReferenceCategories();
    }

    /**
     * Reads a classpath fixture as text.
     *
     * @param path absolute classpath path of the fixture
     * @return the fixture text
     */
    private static String readFixture(String path) {
        try (InputStream stream = JsonContentLoaderTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing fixture " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Wraps text as a UTF-8 stream, standing in for an opened content file.
     *
     * @param text the file contents
     * @return a stream over the text
     */
    private static InputStream toStream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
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
