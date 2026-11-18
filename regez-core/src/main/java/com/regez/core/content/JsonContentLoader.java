/* *************************************************
 *  Purpose: Loads tutorial lessons and reference
 *           tokens from bundled JSON resource files.
 ************************************************* */
package com.regez.core.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.regez.core.matching.MatchMode;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads content from JSON files bundled as classpath resources.
 */
public class JsonContentLoader {

    private static final String CONTENT_ROOT = ContentFiles.CONTENT_ROOT;
    private static final List<String> LESSON_FILES = ContentFiles.LESSON_FILES;

    public List<Lesson> loadLessons() {
        List<Lesson> lessons = new ArrayList<>();
        for (String file : LESSON_FILES) {
            JsonObject json = loadResource("lessons/" + file);
            lessons.add(parseLesson(json, file));
        }
        return List.copyOf(lessons);
    }

    public List<ReferenceCategory> loadReferenceCategories() {
        JsonObject json = loadResource("reference.json");
        JsonArray categories = requireArray(json, "categories", "reference.json");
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
        } catch (JsonParseException e) {
            throw new ContentLoadException("Malformed JSON in " + fullPath, e);
        } catch (java.io.IOException e) {
            throw new ContentLoadException("Failed to read resource: " + fullPath, e);
        }
    }

    private static Lesson parseLesson(JsonObject json, String file) {
        String id = requireString(json, "id", file);
        String title = requireString(json, "title", file);
        String explanation = requireString(json, "explanation", file);

        JsonArray exerciseArray = requireArray(json, "exercises", file);
        List<Exercise> exercises = new ArrayList<>();
        for (JsonElement element : exerciseArray) {
            exercises.add(parseExercise(element.getAsJsonObject(), file));
        }

        return new Lesson(id, title, explanation, exercises);
    }

    private static Exercise parseExercise(JsonObject json, String file) {
        String id = requireString(json, "id", file);
        String context = file + " exercise " + id;
        String title = requireString(json, "title", context);
        String prompt = requireString(json, "prompt", context);
        String matchModeStr = requireString(json, "match-mode", context);
        MatchMode matchMode = parseMatchMode(matchModeStr, context);
        String solution = requireString(json, "solution", context);

        List<TestString> shouldMatch = parseTestStrings(requireArray(json, "should-match", context), context);
        List<TestString> shouldNotMatch = parseTestStrings(requireArray(json, "should-not-match", context), context);

        String hint = json.has("hint") ? json.get("hint").getAsString() : null;
        String solutionNote =
                json.has("solution-note") ? json.get("solution-note").getAsString() : null;

        return new Exercise(id, title, prompt, matchMode, shouldMatch, shouldNotMatch, hint, solution, solutionNote);
    }

    private static MatchMode parseMatchMode(String value, String context) {
        return switch (value) {
            case "find" -> MatchMode.FIND;
            case "full" -> MatchMode.FULL_MATCH;
            default -> throw new ContentLoadException(
                    context + ": unrecognized match-mode '" + value + "', expected 'find' or 'full'");
        };
    }

    private static List<TestString> parseTestStrings(JsonArray array, String context) {
        List<TestString> result = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject obj = element.getAsJsonObject();
            result.add(new TestString(
                    requireString(obj, "string", context), requireString(obj, "failure-message", context)));
        }
        return result;
    }

    private static ReferenceCategory parseCategory(JsonObject json) {
        String name = requireString(json, "category", "reference.json");
        String context = "reference.json category '" + name + "'";
        JsonArray tokenArray = requireArray(json, "tokens", context);
        List<ReferenceToken> tokens = new ArrayList<>();
        for (JsonElement element : tokenArray) {
            JsonObject obj = element.getAsJsonObject();
            String token = requireString(obj, "token", context);
            String meaning = requireString(obj, "meaning", context);
            String insert = obj.has("insert") ? obj.get("insert").getAsString() : null;
            tokens.add(new ReferenceToken(token, meaning, insert));
        }
        return new ReferenceCategory(name, tokens);
    }

    private static String requireString(JsonObject json, String field, String context) {
        JsonElement element = json.get(field);
        if (element == null) {
            throw new ContentLoadException(context + ": missing required field '" + field + "'");
        }
        return element.getAsString();
    }

    private static JsonArray requireArray(JsonObject json, String field, String context) {
        JsonElement element = json.get(field);
        if (element == null) {
            throw new ContentLoadException(context + ": missing required field '" + field + "'");
        }
        return element.getAsJsonArray();
    }
}
