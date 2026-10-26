/* *************************************************
 *  Purpose: Validates that lesson and reference JSON
 *           files conform to the content schema.
 ************************************************* */
package com.regez.core.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class ContentValidationTest {

    private static final String CONTENT_ROOT = ContentFiles.CONTENT_ROOT;
    private static final List<String> LESSON_FILES = ContentFiles.LESSON_FILES;
    private static final Pattern LESSON_FILE_PATTERN = Pattern.compile("lesson-(\\d{2})-[a-z-]+\\.json");
    private static final Pattern EXERCISE_ID_PATTERN = Pattern.compile("\\d+\\.\\d+");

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
                    JsonObject lesson = loadResource("lessons/" + file);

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
                    JsonObject lesson = loadResource("lessons/" + file);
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
                    JsonObject lesson = loadResource("lessons/" + file);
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
                    JsonObject lesson = loadResource("lessons/" + file);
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
    List<DynamicTest> solutionsMatchTestStrings() {
        /* **************************
         * Verify each exercise's draft solution matches all
         * should-match strings and rejects all should-not-match
         * strings, using the exercise's match-mode.
         *
         * @return one DynamicTest per lesson file
         ************************** */
        return LESSON_FILES.stream()
                .map(file -> DynamicTest.dynamicTest(file, () -> {
                    JsonObject lesson = loadResource("lessons/" + file);
                    JsonArray exercises = lesson.getAsJsonArray("exercises");

                    for (JsonElement element : exercises) {
                        JsonObject exercise = element.getAsJsonObject();
                        String exerciseId = exercise.get("id").getAsString();
                        String solution = exercise.get("solution").getAsString();
                        String matchMode = exercise.get("match-mode").getAsString();

                        Pattern pattern;
                        try {
                            pattern = Pattern.compile(solution);
                        } catch (PatternSyntaxException e) {
                            fail(exerciseId + ": solution does not compile: " + e.getMessage());
                            return;
                        }

                        for (JsonElement ts : exercise.getAsJsonArray("should-match")) {
                            String testStr = ts.getAsJsonObject().get("string").getAsString();
                            Matcher matcher = pattern.matcher(testStr);
                            boolean matches = matchMode.equals("full") ? matcher.matches() : matcher.find();
                            assertTrue(
                                    matches,
                                    exerciseId + ": solution '" + solution + "' should match '" + testStr + "' ("
                                            + matchMode + ")");
                        }

                        for (JsonElement ts : exercise.getAsJsonArray("should-not-match")) {
                            String testStr = ts.getAsJsonObject().get("string").getAsString();
                            Matcher matcher = pattern.matcher(testStr);
                            boolean matches = matchMode.equals("full") ? matcher.matches() : matcher.find();
                            assertFalse(
                                    matches,
                                    exerciseId + ": solution '" + solution + "' should not match '" + testStr + "' ("
                                            + matchMode + ")");
                        }
                    }
                }))
                .collect(Collectors.toList());
    }

    @Test
    void badSolutionDoesNotMatchWrongStrings() {
        /* **************************
         * Confirm that a wrong solution pattern is rejected
         * by the regex engine against unrelated test strings.
         ************************** */
        String json = "{\"id\":\"0.1\",\"title\":\"Bad\",\"prompt\":\"x\","
                + "\"match-mode\":\"find\","
                + "\"should-match\":[{\"string\":\"cat\",\"failure-message\":\"m\"}],"
                + "\"should-not-match\":[{\"string\":\"dog\",\"failure-message\":\"m\"}],"
                + "\"solution\":\"dog\"}";
        JsonObject exercise = JsonParser.parseString(json).getAsJsonObject();

        String solution = exercise.get("solution").getAsString();
        Pattern pattern = Pattern.compile(solution);

        String testStr = exercise.getAsJsonArray("should-match")
                .get(0)
                .getAsJsonObject()
                .get("string")
                .getAsString();
        Matcher matcher = pattern.matcher(testStr);
        assertFalse(matcher.find(), "Bad solution 'dog' should not match 'cat'");
    }

    @Test
    void fullMatchModeRejectsPartialMatch() {
        /* **************************
         * Confirm that match-mode "full" uses Matcher.matches()
         * and rejects a string that only partially matches.
         ************************** */
        String json = "{\"id\":\"0.2\",\"title\":\"Full\",\"prompt\":\"x\","
                + "\"match-mode\":\"full\","
                + "\"should-match\":[{\"string\":\"1234\",\"failure-message\":\"m\"}],"
                + "\"should-not-match\":[{\"string\":\"1234x\",\"failure-message\":\"m\"}],"
                + "\"solution\":\"\\\\d{4}\"}";
        JsonObject exercise = JsonParser.parseString(json).getAsJsonObject();

        String solution = exercise.get("solution").getAsString();
        String matchMode = exercise.get("match-mode").getAsString();
        Pattern pattern = Pattern.compile(solution);

        String shouldMatch = exercise.getAsJsonArray("should-match")
                .get(0)
                .getAsJsonObject()
                .get("string")
                .getAsString();
        assertTrue(pattern.matcher(shouldMatch).matches(), "\\d{4} should full-match '1234'");

        String shouldNotMatch = exercise.getAsJsonArray("should-not-match")
                .get(0)
                .getAsJsonObject()
                .get("string")
                .getAsString();
        assertFalse(pattern.matcher(shouldNotMatch).matches(), "\\d{4} should not full-match '1234x'");
    }

    @Test
    void lessonFilesListMatchesDisk() throws URISyntaxException, IOException {
        /* **************************
         * Verify ContentFiles.LESSON_FILES lists exactly the
         * lesson JSON files on disk, so a new file cannot be
         * added without updating the registry.
         ************************** */
        Path lessonsDir = Paths.get(getClass()
                        .getResource(CONTENT_ROOT + "lessons/lesson-01-literals.json")
                        .toURI())
                .getParent();
        List<String> onDisk;
        try (Stream<Path> files = Files.list(lessonsDir)) {
            onDisk = files.map(p -> p.getFileName().toString())
                    .filter(n -> LESSON_FILE_PATTERN.matcher(n).matches())
                    .sorted()
                    .collect(Collectors.toList());
        }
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
        JsonObject reference = loadResource("reference.json");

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
