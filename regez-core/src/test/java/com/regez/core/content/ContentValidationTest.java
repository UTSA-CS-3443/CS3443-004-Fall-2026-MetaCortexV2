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
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.junit.jupiter.api.Test;

class ContentValidationTest {

    private static final String LESSON_ID_PATTERN = "lesson-\\d{2}";
    private static final String EXERCISE_ID_PATTERN = "\\d+\\.\\d+";

    /* **************************
     * Load a JSON resource from the content directory.
     *
     * @param path : resource path relative to content/
     * @return the parsed JsonObject
     ************************** */
    private JsonObject loadResource(String path) {
        String fullPath = "/com/regez/core/content/" + path;
        InputStream stream = getClass().getResourceAsStream(fullPath);
        assertNotNull(stream, "Resource not found: " + fullPath);
        return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                .getAsJsonObject();
    }

    @Test
    void lesson01HasRequiredFields() {
        /* **************************
         * Verify lesson-01-literals.json has all required
         * top-level fields and at least one exercise.
         ************************** */
        JsonObject lesson = loadResource("lessons/lesson-01-literals.json");

        assertEquals(1, lesson.get("schema-version").getAsInt());
        assertTrue(lesson.has("id"), "Missing id");
        assertTrue(lesson.has("title"), "Missing title");
        assertTrue(lesson.has("explanation"), "Missing explanation");

        JsonArray exercises = lesson.getAsJsonArray("exercises");
        assertNotNull(exercises, "Missing exercises array");
        assertFalse(exercises.isEmpty(), "Exercises array must not be empty");
    }

    @Test
    void lesson01IdMatchesFileName() {
        /* **************************
         * Verify the lesson id follows the expected format
         * and matches the file name prefix.
         ************************** */
        JsonObject lesson = loadResource("lessons/lesson-01-literals.json");
        String id = lesson.get("id").getAsString();

        assertTrue(id.matches(LESSON_ID_PATTERN), "Lesson id must match 'lesson-NN' format, got: " + id);
        assertEquals("lesson-01", id, "Lesson id must match file name prefix");
    }

    @Test
    void lesson01ExerciseIdsFollowFormat() {
        /* **************************
         * Verify exercise ids use the dotted N.M format
         * and are unique within the lesson.
         ************************** */
        JsonObject lesson = loadResource("lessons/lesson-01-literals.json");
        JsonArray exercises = lesson.getAsJsonArray("exercises");
        Set<String> seen = new HashSet<>();

        for (JsonElement element : exercises) {
            JsonObject exercise = element.getAsJsonObject();
            String exerciseId = exercise.get("id").getAsString();

            assertTrue(
                    exerciseId.matches(EXERCISE_ID_PATTERN), "Exercise id must match 'N.M' format, got: " + exerciseId);
            assertTrue(exerciseId.startsWith("1."), "Lesson 01 exercise ids must start with '1.', got: " + exerciseId);
            assertTrue(seen.add(exerciseId), "Duplicate exercise id: " + exerciseId);
        }
    }

    @Test
    void lesson01ExercisesHaveRequiredFields() {
        /* **************************
         * Verify each exercise in lesson 01 has all required
         * fields with valid values.
         ************************** */
        JsonObject lesson = loadResource("lessons/lesson-01-literals.json");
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
                assertTrue(testString.has("failure-message"), exerciseId + ": test-string missing failure-message");
            }

            for (JsonElement ts : shouldNotMatch) {
                JsonObject testString = ts.getAsJsonObject();
                assertTrue(testString.has("string"), exerciseId + ": test-string missing string");
                assertTrue(testString.has("failure-message"), exerciseId + ": test-string missing failure-message");
            }
        }
    }

    @Test
    void lesson01SolutionsMatchTestStrings() {
        /* **************************
         * Verify each exercise's draft solution matches all
         * should-match strings and rejects all should-not-match
         * strings, using the exercise's match-mode.
         ************************** */
        JsonObject lesson = loadResource("lessons/lesson-01-literals.json");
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
                        exerciseId + ": solution '" + solution + "' should match '" + testStr + "' (" + matchMode
                                + ")");
            }

            for (JsonElement ts : exercise.getAsJsonArray("should-not-match")) {
                String testStr = ts.getAsJsonObject().get("string").getAsString();
                Matcher matcher = pattern.matcher(testStr);
                boolean matches = matchMode.equals("full") ? matcher.matches() : matcher.find();
                assertFalse(
                        matches,
                        exerciseId + ": solution '" + solution + "' should not match '" + testStr + "' (" + matchMode
                                + ")");
            }
        }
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
