/* *************************************************
 *  Purpose: Build-time checks on the bundled content
 *           that the loader does not enforce: lesson and
 *           exercise id conventions, solutions passing
 *           grading, tokens marked in explanations,
 *           hints and solution notes present, and
 *           the lesson file registry.
 ************************************************* */
package com.regez.core.model.content;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.stream.JsonReader;
import com.regez.core.model.grading.GradeResult;
import com.regez.core.model.grading.GradeStatus;
import com.regez.core.model.grading.Grader;
import com.regez.core.model.grading.TestCaseOutcome;
import com.regez.core.model.matching.MatchMode;
import com.regez.core.model.matching.MatchService;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class ContentValidationTest {

    private static final String CONTENT_ROOT = ContentFiles.CONTENT_ROOT;
    private static final String LESSONS_DIR = ContentFiles.LESSONS_DIR;
    private static final String SOURCE_RESOURCES = "src/main/resources";
    private static final String JSON_EXTENSION = ".json";
    private static final List<String> LESSON_FILES = ContentFiles.LESSON_FILES;
    private static final Pattern LESSON_FILE_PATTERN = Pattern.compile("lesson-(\\d{2})-[a-z-]+\\.json");
    private static final Pattern EXERCISE_ID_PATTERN = Pattern.compile("\\d+\\.\\d+");
    private static final Grader GRADER = new Grader(new MatchService());
    private static final int NO_FLAGS = 0;
    private static final String LESSON_ID_PREFIX = "lesson-";
    private static final String LESSON_NUMBER_PREFIX = "lesson-0*";
    private static final JsonContentLoader LOADER = new JsonContentLoader();
    private static final char TOKEN_DELIMITER = '`';
    private static final String LINE_BREAK = "\n";

    @TestFactory
    List<DynamicTest> lessonIdsMatchFileNames() {
        /* **************************
         * Verify each lesson's id matches the file name prefix
         * (e.g. "lesson-01" in "lesson-01-literals.json").
         * Lessons load in LESSON_FILES order, so the two lists
         * pair up by index.
         *
         * @return one DynamicTest per lesson file
         ************************** */
        List<Lesson> lessons = LOADER.loadLessons();
        return IntStream.range(0, LESSON_FILES.size())
                .mapToObj(i -> DynamicTest.dynamicTest(LESSON_FILES.get(i), () -> {
                    String file = LESSON_FILES.get(i);
                    Matcher fileMatcher = LESSON_FILE_PATTERN.matcher(file);
                    assertTrue(fileMatcher.matches(), "File name does not match expected pattern: " + file);
                    String expectedId = LESSON_ID_PREFIX + fileMatcher.group(1);
                    assertEquals(expectedId, lessons.get(i).id(), file + ": id does not match file name prefix");
                }))
                .collect(Collectors.toList());
    }

    @TestFactory
    List<DynamicTest> exerciseIdsFollowFormat() {
        /* **************************
         * Verify exercise ids use the dotted N.M format and
         * start with their lesson's number. Uniqueness is
         * enforced by the loader.
         *
         * @return one DynamicTest per lesson
         ************************** */
        return LOADER.loadLessons().stream()
                .map(lesson -> DynamicTest.dynamicTest(lesson.id(), () -> {
                    String lessonNumber = lesson.id().replaceFirst(LESSON_NUMBER_PREFIX, "");
                    for (Exercise exercise : lesson.exercises()) {
                        String exerciseId = exercise.id();
                        assertTrue(
                                EXERCISE_ID_PATTERN.matcher(exerciseId).matches(),
                                lesson.id() + ": exercise id must match 'N.M' format, got: " + exerciseId);
                        assertTrue(
                                exerciseId.startsWith(lessonNumber + "."),
                                lesson.id() + ": exercise id must start with '" + lessonNumber + ".', got: "
                                        + exerciseId);
                    }
                }))
                .collect(Collectors.toList());
    }

    @TestFactory
    List<DynamicTest> explanationsMarkTokensWithBackticks() {
        /* **************************
         * Verify each lesson explanation marks at least one regex
         * token with backticks and closes every backtick it opens,
         * so the Tutorial can show tokens in monospace (TUT-3).
         *
         * @return one DynamicTest per lesson
         ************************** */
        return LOADER.loadLessons().stream()
                .map(lesson -> DynamicTest.dynamicTest(lesson.id(), () -> {
                    long backticks = lesson.explanation()
                            .chars()
                            .filter(c -> c == TOKEN_DELIMITER)
                            .count();
                    assertTrue(backticks > 0, lesson.id() + ": explanation marks no tokens with backticks");
                    assertEquals(0, backticks % 2, lesson.id() + ": explanation has an unclosed backtick");
                }))
                .collect(Collectors.toList());
    }

    @TestFactory
    List<DynamicTest> everyExerciseHasAHintAndAOneLineSolutionNote() {
        /* **************************
         * Verify each exercise has a hint and a solution note, and
         * that the note fits on one line, so the Tutorial's hint
         * and solution panels are never missing (TUT-9, TUT-10).
         * Blank values are already rejected by Exercise.
         *
         * @return one DynamicTest per lesson
         ************************** */
        return LOADER.loadLessons().stream()
                .map(lesson -> DynamicTest.dynamicTest(
                        lesson.id(),
                        () -> assertAll(lesson.exercises().stream().map(exercise -> () -> {
                            assertNotNull(exercise.hint(), exercise.id() + ": missing hint");
                            assertNotNull(exercise.solutionNote(), exercise.id() + ": missing solution note");
                            assertFalse(
                                    exercise.solutionNote().contains(LINE_BREAK),
                                    exercise.id() + ": solution note spans more than one line");
                        }))))
                .collect(Collectors.toList());
    }

    @TestFactory
    List<DynamicTest> solutionsPassGrading() {
        /* **************************
         * Verify each exercise's solution passes when graded by
         * the same Grader the tutorial uses, so a solution that
         * the app would mark wrong, time out on, or fail to
         * compile breaks the build with the exercise id named.
         *
         * @return one DynamicTest per lesson
         ************************** */
        return LOADER.loadLessons().stream()
                .map(lesson -> DynamicTest.dynamicTest(
                        lesson.id(),
                        () -> assertAll(
                                lesson.exercises().stream().map(exercise -> () -> assertSolutionPasses(exercise)))))
                .collect(Collectors.toList());
    }

    @Test
    void wrongSolutionFailsGrading() {
        /* **************************
         * Confirm that grading reports a wrong solution as
         * failed rather than passing it through.
         ************************** */
        Exercise exercise = exercise("dog", MatchMode.FIND, "cat", "dog");

        GradeResult result = gradeSolution(exercise);

        assertEquals(GradeStatus.COMPLETED, result.status());
        assertFalse(result.passed(), "Solution 'dog' should fail an exercise that expects 'cat'");
    }

    @Test
    void fullMatchModeRejectsPartialMatch() {
        /* **************************
         * Confirm that grading honors the exercise's match mode:
         * \d{4} passes in full-match mode because "1234x" is not
         * a full match, but fails in find mode where it is found.
         ************************** */
        Exercise fullMatch = exercise("\\d{4}", MatchMode.FULL_MATCH, "1234", "1234x");
        Exercise find = exercise("\\d{4}", MatchMode.FIND, "1234", "1234x");

        assertTrue(gradeSolution(fullMatch).passed(), "\\d{4} should pass when graded in full-match mode");
        assertFalse(gradeSolution(find).passed(), "\\d{4} should fail when graded in find mode");
    }

    @Test
    void uncompilableSolutionIsReportedAsInvalid() {
        /* **************************
         * Confirm that a solution that does not compile ends
         * grading as INVALID_PATTERN, which the build test
         * reports instead of counting it as a pass.
         ************************** */
        Exercise exercise = exercise("(unclosed", MatchMode.FIND, "a", "b");

        GradeResult result = gradeSolution(exercise);

        assertEquals(GradeStatus.INVALID_PATTERN, result.status());
        assertFalse(result.passed());
    }

    /* **************************
     * Grade an exercise's solution against its own test strings
     * with the tutorial's Grader.
     *
     * @param exercise : the exercise to grade
     * @return the grading result
     ************************** */
    private static GradeResult gradeSolution(Exercise exercise) {
        return GRADER.grade(
                exercise.solution(), NO_FLAGS, exercise.toGradeTestCases(), exercise.matchMode(), new AtomicBoolean());
    }

    /* **************************
     * Assert that an exercise's solution finishes grading and
     * passes every test string.
     *
     * @param exercise : the exercise to check
     ************************** */
    private static void assertSolutionPasses(Exercise exercise) {
        GradeResult result = gradeSolution(exercise);
        String label = exercise.id() + ": solution '" + exercise.solution() + "'";

        assertEquals(
                GradeStatus.COMPLETED,
                result.status(),
                label + " did not finish grading: " + result.firstFeedbackMessage());
        assertTrue(result.passed(), label + " failed " + describeFailures(result));
    }

    /* **************************
     * Describe each failed test case by its input and what
     * was expected, for the build failure message.
     *
     * @param result : the grading result
     * @return a comma-separated list of failed cases
     ************************** */
    private static String describeFailures(GradeResult result) {
        return result.results().stream()
                .filter(r -> r.outcome() == TestCaseOutcome.FAIL)
                .map(r -> (r.testCase().expectedMatch() ? "should match '" : "should not match '")
                        + r.testCase().input() + "'")
                .collect(Collectors.joining(", "));
    }

    /* **************************
     * Build a one-case-each exercise for grading tests.
     *
     * @param solution : the solution regex
     * @param mode : the match mode
     * @param shouldMatch : the string the solution must match
     * @param shouldNotMatch : the string the solution must not match
     * @return the exercise
     ************************** */
    private static Exercise exercise(String solution, MatchMode mode, String shouldMatch, String shouldNotMatch) {
        return new Exercise(
                "0.1",
                "Test",
                "x",
                mode,
                List.of(new TestString(shouldMatch, "must match")),
                List.of(new TestString(shouldNotMatch, "must not match")),
                null,
                solution,
                null);
    }

    @Test
    void lessonFilesListMatchesDisk() {
        /* **************************
         * Verify ContentFiles.LESSON_FILES lists exactly the
         * .json files in the source lessons directory, so a
         * lesson file cannot be added, removed, or misnamed
         * without updating the registry. Reads the source tree
         * because Maven runs tests from the module directory.
         ************************** */
        File lessonsDir = new File(SOURCE_RESOURCES + CONTENT_ROOT + LESSONS_DIR);
        String[] files = lessonsDir.list((dir, name) -> name.endsWith(JSON_EXTENSION));
        assertNotNull(files, "Could not list lessons directory: " + lessonsDir.getAbsolutePath());
        List<String> onDisk = Arrays.stream(files).sorted().collect(Collectors.toList());
        List<String> registered = LESSON_FILES.stream().sorted().collect(Collectors.toList());
        assertEquals(
                onDisk,
                registered,
                "Lesson files on disk do not match ContentFiles.LESSON_FILES. "
                        + "Did you add or remove a lesson JSON file without updating ContentFiles?");
    }

    @TestFactory
    List<DynamicTest> contentFilesHaveNoDuplicateKeys() {
        /* **************************
         * Verify no object in a bundled content file repeats a
         * key. Gson keeps the last value without an error, even
         * in strict mode, so a duplicated "solution" would
         * silently replace the first.
         *
         * @return one DynamicTest per content file
         ************************** */
        return Stream.concat(
                        LESSON_FILES.stream().map(file -> LESSONS_DIR + file), Stream.of(ContentFiles.REFERENCE_FILE))
                .map(path -> DynamicTest.dynamicTest(path, () -> {
                    String fullPath = CONTENT_ROOT + path;
                    try (InputStream stream = getClass().getResourceAsStream(fullPath)) {
                        assertNotNull(stream, "Resource not found: " + fullPath);
                        List<String> duplicates =
                                findDuplicateKeys(new InputStreamReader(stream, StandardCharsets.UTF_8));
                        assertTrue(duplicates.isEmpty(), path + ": duplicate keys at " + duplicates);
                    }
                }))
                .collect(Collectors.toList());
    }

    @Test
    void duplicateKeyCheckReportsEachRepeatedKeyPath() throws IOException {
        /* **************************
         * Confirm the duplicate-key check finds repeats at the top
         * level and inside nested objects and arrays, and ignores
         * the same key used in sibling objects.
         ************************** */
        String json = "{\"id\": 1, \"id\": 2, \"exercises\": [{\"solution\": \"a\", \"solution\": \"b\"},"
                + " {\"solution\": \"c\"}]}";

        List<String> duplicates = findDuplicateKeys(new StringReader(json));

        assertEquals(List.of("$.id", "$.exercises[0].solution"), duplicates);
    }

    /* **************************
     * Find every key that appears more than once in the same
     * JSON object.
     *
     * @param json : the JSON text to check
     * @return the JSON path of each repeated key, in file order
     * @throws IOException if the JSON cannot be read
     ************************** */
    private static List<String> findDuplicateKeys(Reader json) throws IOException {
        List<String> duplicates = new ArrayList<>();
        try (JsonReader reader = new JsonReader(json)) {
            collectDuplicateKeys(reader, duplicates);
        }
        return duplicates;
    }

    /* **************************
     * Read one JSON value, recording the path of any key that
     * repeats within an object it contains.
     *
     * @param reader : positioned at the value to read
     * @param duplicates : receives the path of each repeated key
     * @throws IOException if the JSON cannot be read
     ************************** */
    private static void collectDuplicateKeys(JsonReader reader, List<String> duplicates) throws IOException {
        switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                reader.beginObject();
                Set<String> names = new HashSet<>();
                while (reader.hasNext()) {
                    String name = reader.nextName();
                    if (!names.add(name)) {
                        duplicates.add(reader.getPath());
                    }
                    collectDuplicateKeys(reader, duplicates);
                }
                reader.endObject();
            }
            case BEGIN_ARRAY -> {
                reader.beginArray();
                while (reader.hasNext()) {
                    collectDuplicateKeys(reader, duplicates);
                }
                reader.endArray();
            }
            default -> reader.skipValue();
        }
    }
}
