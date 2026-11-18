/* *************************************************
 *  Purpose: Validates that lesson and reference JSON
 *           files conform to the content schema.
 ************************************************* */
package com.regez.core.content;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.regez.core.grading.GradeResult;
import com.regez.core.grading.GradeStatus;
import com.regez.core.grading.Grader;
import com.regez.core.grading.TestCaseOutcome;
import com.regez.core.matching.MatchMode;
import com.regez.core.matching.MatchService;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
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

    /* **************************
     * Load and parse a JSON resource from the content directory.
     * Fails the calling test if the resource is not found.
     *
     * @param path : resource path relative to content/
     * @return the parsed JsonObject
     ************************** */
    private JsonObject loadResource(String path) {
        String fullPath = CONTENT_ROOT + path;
        try (InputStream stream = getClass().getResourceAsStream(fullPath)) {
            assertNotNull(stream, "Resource not found: " + fullPath);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (java.io.IOException e) {
            return fail("Failed to read resource: " + fullPath + ": " + e.getMessage());
        }
    }

    @TestFactory
    List<DynamicTest> lessonsHaveRequiredFields() {
        /* **************************
         * Verify every lesson file has all required top-level
         * fields and at least one exercise.
         *
         * @return one DynamicTest per lesson file
         ************************** */
        return LESSON_FILES.stream()
                .map(file -> DynamicTest.dynamicTest(file, () -> {
                    JsonObject lesson = loadResource(LESSONS_DIR + file);

                    assertEquals(1, lesson.get("schema-version").getAsInt(), file + ": wrong schema-version");
                    assertTrue(lesson.has("id"), file + ": missing id");
                    assertTrue(lesson.has("title"), file + ": missing title");
                    assertTrue(lesson.has("explanation"), file + ": missing explanation");

                    JsonArray exercises = lesson.getAsJsonArray("exercises");
                    assertNotNull(exercises, file + ": missing exercises array");
                    assertFalse(exercises.isEmpty(), file + ": exercises array must not be empty");
                }))
                .collect(Collectors.toList());
    }

    @TestFactory
    List<DynamicTest> lessonIdsMatchFileNames() {
        /* **************************
         * Verify each lesson's id matches the file name prefix
         * (e.g. "lesson-01" in "lesson-01-literals.json").
         *
         * @return one DynamicTest per lesson file
         ************************** */
        return LESSON_FILES.stream()
                .map(file -> DynamicTest.dynamicTest(file, () -> {
                    JsonObject lesson = loadResource(LESSONS_DIR + file);
                    String id = lesson.get("id").getAsString();

                    java.util.regex.Matcher fileMatcher = LESSON_FILE_PATTERN.matcher(file);
                    assertTrue(fileMatcher.matches(), "File name does not match expected pattern: " + file);
                    String expectedId = "lesson-" + fileMatcher.group(1);
                    assertEquals(expectedId, id, file + ": id does not match file name prefix");
                }))
                .collect(Collectors.toList());
    }

    @TestFactory
    List<DynamicTest> exerciseIdsFollowFormat() {
        /* **************************
         * Verify exercise ids use the dotted N.M format,
         * start with the correct lesson number, and are
         * unique within the lesson.
         *
         * @return one DynamicTest per lesson file
         ************************** */
        return LESSON_FILES.stream()
                .map(file -> DynamicTest.dynamicTest(file, () -> {
                    JsonObject lesson = loadResource(LESSONS_DIR + file);
                    String lessonId = lesson.get("id").getAsString();
                    String lessonNum = lessonId.replaceFirst("lesson-0*", "");

                    JsonArray exercises = lesson.getAsJsonArray("exercises");
                    Set<String> seen = new HashSet<>();

                    for (JsonElement element : exercises) {
                        JsonObject exercise = element.getAsJsonObject();
                        String exerciseId = exercise.get("id").getAsString();

                        assertTrue(
                                EXERCISE_ID_PATTERN.matcher(exerciseId).matches(),
                                file + ": exercise id must match 'N.M' format, got: " + exerciseId);
                        assertTrue(
                                exerciseId.startsWith(lessonNum + "."),
                                file + ": exercise id must start with '" + lessonNum + ".', got: " + exerciseId);
                        assertTrue(seen.add(exerciseId), file + ": duplicate exercise id: " + exerciseId);
                    }
                }))
                .collect(Collectors.toList());
    }

    @TestFactory
    List<DynamicTest> exercisesHaveRequiredFields() {
        /* **************************
         * Verify each exercise has all required fields
         * with valid values, including solution.
         *
         * @return one DynamicTest per lesson file
         ************************** */
        return LESSON_FILES.stream()
                .map(file -> DynamicTest.dynamicTest(file, () -> {
                    JsonObject lesson = loadResource(LESSONS_DIR + file);
                    JsonArray exercises = lesson.getAsJsonArray("exercises");

                    for (JsonElement element : exercises) {
                        JsonObject exercise = element.getAsJsonObject();
                        String exerciseId = exercise.get("id").getAsString();

                        assertTrue(exercise.has("title"), exerciseId + ": missing title");
                        assertTrue(exercise.has("prompt"), exerciseId + ": missing prompt");
                        assertTrue(exercise.has("solution"), exerciseId + ": missing solution");

                        String matchMode = exercise.get("match-mode").getAsString();
                        assertTrue(
                                matchMode.equals("find") || matchMode.equals("full"),
                                exerciseId + ": match-mode must be 'find' or 'full', got: " + matchMode);

                        JsonArray shouldMatch = exercise.getAsJsonArray("should-match");
                        assertFalse(shouldMatch.isEmpty(), exerciseId + ": should-match must not be empty");

                        JsonArray shouldNotMatch = exercise.getAsJsonArray("should-not-match");
                        assertFalse(shouldNotMatch.isEmpty(), exerciseId + ": should-not-match must not be empty");

                        for (JsonElement ts : shouldMatch) {
                            JsonObject testString = ts.getAsJsonObject();
                            assertTrue(testString.has("string"), exerciseId + ": test-string missing string");
                            assertTrue(
                                    testString.has("failure-message"),
                                    exerciseId + ": test-string missing failure-message");
                        }

                        for (JsonElement ts : shouldNotMatch) {
                            JsonObject testString = ts.getAsJsonObject();
                            assertTrue(testString.has("string"), exerciseId + ": test-string missing string");
                            assertTrue(
                                    testString.has("failure-message"),
                                    exerciseId + ": test-string missing failure-message");
                        }
                    }
                }))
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
        return new JsonContentLoader()
                .loadLessons().stream()
                        .map(lesson -> DynamicTest.dynamicTest(
                                lesson.id(),
                                () -> assertAll(lesson.exercises().stream()
                                        .map(exercise -> () -> assertSolutionPasses(exercise)))))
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

    @Test
    void referenceHasRequiredFields() {
        /* **************************
         * Verify reference.json has schema-version and
         * at least one category with tokens.
         ************************** */
        JsonObject reference = loadResource(ContentFiles.REFERENCE_FILE);

        assertEquals(1, reference.get("schema-version").getAsInt());

        JsonArray categories = reference.getAsJsonArray("categories");
        assertNotNull(categories, "Missing categories array");
        assertFalse(categories.isEmpty(), "Categories must not be empty");

        for (JsonElement element : categories) {
            JsonObject category = element.getAsJsonObject();
            assertTrue(category.has("category"), "Category missing name");

            JsonArray tokens = category.getAsJsonArray("tokens");
            assertNotNull(tokens, "Category missing tokens array");
            assertFalse(tokens.isEmpty(), "Tokens array must not be empty");

            for (JsonElement tokenElement : tokens) {
                JsonObject token = tokenElement.getAsJsonObject();
                assertTrue(token.has("token"), "Token missing token field");
                assertTrue(token.has("meaning"), "Token missing meaning field");
            }
        }
    }
}
