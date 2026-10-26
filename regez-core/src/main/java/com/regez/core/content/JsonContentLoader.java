/* *************************************************
 *  Purpose: Loads tutorial lessons and reference
 *           tokens from bundled JSON resource files.
 ************************************************* */
package com.regez.core.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.regez.core.grading.MatchMode;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads content from JSON files bundled as classpath resources.
 */
public class JsonContentLoader implements ContentLoader {

    private static final String CONTENT_ROOT = "/com/regez/core/content/";

    private static final List<String> LESSON_FILES = List.of(
            "lesson-01-literals.json",
            "lesson-02-character-classes.json",
            "lesson-03-escaping.json",
            "lesson-04-quantifiers.json",
            "lesson-05-anchors.json",
            "lesson-06-flags.json",
            "lesson-07-groups-and-backreferences.json",
            "lesson-08-alternation.json",
            "lesson-09-lookarounds.json");

    @Override
    public List<Lesson> loadLessons() {
        List<Lesson> lessons = new ArrayList<>();
        for (String file : LESSON_FILES) {
            JsonObject json = loadResource("lessons/" + file);
            lessons.add(parseLesson(json));
        }
        return List.copyOf(lessons);
    }

    @Override
    public List<ReferenceCategory> loadReferenceCategories() {
        JsonObject json = loadResource("reference.json");
        JsonArray categories = json.getAsJsonArray("categories");
        List<ReferenceCategory> result = new ArrayList<>();
        for (JsonElement element : categories) {
            result.add(parseCategory(element.getAsJsonObject()));
        }
        return List.copyOf(result);
    }

    private JsonObject loadResource(String path) {
        String fullPath = CONTENT_ROOT + path;
        try (InputStream stream = getClass().getResourceAsStream(fullPath)) {
            if (stream == null) {
                throw new ContentLoadException("Resource not found: " + fullPath);
            }
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new ContentLoadException("Failed to read resource: " + fullPath, e);
        }
    }

    private static Lesson parseLesson(JsonObject json) {
        String id = json.get("id").getAsString();
        String title = json.get("title").getAsString();
        String explanation = json.get("explanation").getAsString();

        JsonArray exerciseArray = json.getAsJsonArray("exercises");
        List<Exercise> exercises = new ArrayList<>();
        for (JsonElement element : exerciseArray) {
            exercises.add(parseExercise(element.getAsJsonObject()));
        }

        return new Lesson(id, title, explanation, exercises);
    }

    private static Exercise parseExercise(JsonObject json) {
        String id = json.get("id").getAsString();
        String title = json.get("title").getAsString();
        String prompt = json.get("prompt").getAsString();
        MatchMode matchMode =
                json.get("match-mode").getAsString().equals("full") ? MatchMode.FULL_MATCH : MatchMode.FIND;
        String solution = json.get("solution").getAsString();

        List<TestString> shouldMatch = parseTestStrings(json.getAsJsonArray("should-match"));
        List<TestString> shouldNotMatch = parseTestStrings(json.getAsJsonArray("should-not-match"));

        String hint = json.has("hint") ? json.get("hint").getAsString() : null;
        String solutionNote =
                json.has("solution-note") ? json.get("solution-note").getAsString() : null;

        return new Exercise(id, title, prompt, matchMode, shouldMatch, shouldNotMatch, hint, solution, solutionNote);
    }

    private static List<TestString> parseTestStrings(JsonArray array) {
        List<TestString> result = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject obj = element.getAsJsonObject();
            result.add(new TestString(
                    obj.get("string").getAsString(), obj.get("failure-message").getAsString()));
        }
        return result;
    }

    private static ReferenceCategory parseCategory(JsonObject json) {
        String name = json.get("category").getAsString();
        JsonArray tokenArray = json.getAsJsonArray("tokens");
        List<ReferenceToken> tokens = new ArrayList<>();
        for (JsonElement element : tokenArray) {
            JsonObject obj = element.getAsJsonObject();
            String token = obj.get("token").getAsString();
            String meaning = obj.get("meaning").getAsString();
            String insert = obj.has("insert") ? obj.get("insert").getAsString() : null;
            tokens.add(new ReferenceToken(token, meaning, insert));
        }
        return new ReferenceCategory(name, tokens);
    }
}
