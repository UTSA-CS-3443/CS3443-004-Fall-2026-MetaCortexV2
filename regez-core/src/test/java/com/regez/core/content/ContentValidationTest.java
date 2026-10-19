/* *************************************************
 *  Name: Caleb Cohen
 *  Purpose: Validates that lesson and reference JSON
 *           files conform to the content schema.
 ************************************************* */
package com.regez.core.content;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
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

    private static final String CONTENT_ROOT = "/com/regez/core/content/";
    private static final String LESSONS_DIR = CONTENT_ROOT + "lessons/";
    private static final Pattern LESSON_FILE_PATTERN = Pattern.compile("lesson-(\\d{2})-[a-z-]+\\.json");
    private static final Pattern EXERCISE_ID_PATTERN = Pattern.compile("\\d+\\.\\d+");

    /* **************************
     * Load a JSON resource from the content directory.
     *
     * @param path : resource path relative to content/
     * @return the parsed JsonObject
     ************************** */
    private JsonObject loadResource(String path) {
        String fullPath = CONTENT_ROOT + path;
        InputStream stream = getClass().getResourceAsStream(fullPath);
        assertNotNull(stream, "Resource not found: " + fullPath);
        return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                .getAsJsonObject();
    }

    /* **************************
     * Discover all lesson JSON files in the lessons directory.
     * Works whether resources are on the filesystem or inside a JAR.
     *
     * @return list of file names (e.g. "lesson-01-literals.json")
     ************************** */
    private List<String> discoverLessonFiles() {
        try {
            URI uri = getClass().getResource(LESSONS_DIR).toURI();
            Path lessonsPath;
            if (uri.getScheme().equals("jar")) {
                FileSystem fs = FileSystems.newFileSystem(uri, Collections.emptyMap());
                lessonsPath = fs.getPath(LESSONS_DIR);
            } else {
                lessonsPath = Paths.get(uri);
            }
            List<String> files;
            try (Stream<Path> stream = Files.list(lessonsPath)) {
                files = stream.map(p -> p.getFileName().toString())
                        .filter(name -> name.endsWith(".json"))
                        .sorted()
                        .collect(Collectors.toList());
            }
            assertFalse(files.isEmpty(), "No lesson files found in " + LESSONS_DIR);
            return files;
        } catch (URISyntaxException | IOException e) {
            return fail("Could not discover lesson files: " + e.getMessage());
        }
    }

    @TestFactory
    List<DynamicTest> lessonsHaveRequiredFields() {
        /* **************************
         * Verify every lesson file has all required top-level
         * fields and at least one exercise.
         ************************** */
        return discoverLessonFiles().stream()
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
         ************************** */
        return discoverLessonFiles().stream()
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
         ************************** */
        return discoverLessonFiles().stream()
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
         * with valid values.
         ************************** */
        return discoverLessonFiles().stream()
                .map(file -> DynamicTest.dynamicTest(file, () -> {
                    JsonObject lesson = loadResource("lessons/" + file);
                    JsonArray exercises = lesson.getAsJsonArray("exercises");

                    for (JsonElement element : exercises) {
                        JsonObject exercise = element.getAsJsonObject();
                        String exerciseId = exercise.get("id").getAsString();

                        assertTrue(exercise.has("title"), exerciseId + ": missing title");
                        assertTrue(exercise.has("prompt"), exerciseId + ": missing prompt");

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
         ************************** */
        return discoverLessonFiles().stream()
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
    void jsonSpecialCharactersRoundTrip() {
        /* **************************
         * Verify that JSON escape sequences for special
         * characters (line breaks, backslashes, tabs) parse
         * correctly through Gson/JsonParser.
         ************************** */
        String json = "{\"with-newline\":\"line1\\nline2\","
                + "\"with-backslash\":\"back\\\\slash\","
                + "\"with-tab\":\"col1\\tcol2\"}";
        JsonObject obj = JsonParser.parseString(json).getAsJsonObject();

        assertEquals("line1\nline2", obj.get("with-newline").getAsString());
        assertEquals("back\\slash", obj.get("with-backslash").getAsString());
        assertEquals("col1\tcol2", obj.get("with-tab").getAsString());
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
