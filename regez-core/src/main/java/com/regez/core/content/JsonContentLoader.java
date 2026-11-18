/* *************************************************
 *  Purpose: Loads tutorial lessons and reference
 *           tokens from bundled JSON resource files.
 ************************************************* */
package com.regez.core.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonIOException;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.MalformedJsonException;
import com.regez.core.matching.MatchMode;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Loads content from JSON files bundled as classpath resources.
 *
 * <p>A missing or unreadable file, malformed JSON, an unsupported schema
 * version, a missing or wrongly typed field, or a value a record rejects
 * is reported as a {@link ContentLoadException} naming the file and, where
 * known, the exercise or category.
 *
 * <p>Two defects are not detected here: a duplicated key keeps its last
 * value, and an unknown key is ignored. ContentValidationTest rejects
 * duplicate keys in the bundled files at build time.
 */
public final class JsonContentLoader {

    private static final int SUPPORTED_SCHEMA_VERSION = 1;
    private static final String SCHEMA_VERSION_FIELD = "schema-version";

    private static final String ID_FIELD = "id";
    private static final String TITLE_FIELD = "title";
    private static final String EXPLANATION_FIELD = "explanation";
    private static final String EXERCISES_FIELD = "exercises";
    private static final String PROMPT_FIELD = "prompt";
    private static final String MATCH_MODE_FIELD = "match-mode";
    private static final String SOLUTION_FIELD = "solution";
    private static final String SHOULD_MATCH_FIELD = "should-match";
    private static final String SHOULD_NOT_MATCH_FIELD = "should-not-match";
    private static final String HINT_FIELD = "hint";
    private static final String SOLUTION_NOTE_FIELD = "solution-note";
    private static final String STRING_FIELD = "string";
    private static final String FAILURE_MESSAGE_FIELD = "failure-message";

    private static final String CATEGORIES_FIELD = "categories";
    private static final String CATEGORY_FIELD = "category";
    private static final String TOKENS_FIELD = "tokens";
    private static final String TOKEN_FIELD = "token";
    private static final String MEANING_FIELD = "meaning";
    private static final String INSERT_FIELD = "insert";

    private static final String MATCH_MODE_FIND = "find";
    private static final String MATCH_MODE_FULL = "full";

    private final String contentRoot;
    private final List<String> lessonFiles;
    private final Function<String, InputStream> resourceOpener;

    /**
     * Creates a loader for the content bundled with the application.
     */
    public JsonContentLoader() {
        this(ContentFiles.CONTENT_ROOT, ContentFiles.LESSON_FILES);
    }

    /**
     * Creates a loader for content under another classpath root, so tests
     * can load fixture files.
     *
     * @param contentRoot absolute classpath directory with a trailing slash
     * @param lessonFiles lesson file names under the root's lessons directory, in display order
     */
    JsonContentLoader(String contentRoot, List<String> lessonFiles) {
        this(contentRoot, lessonFiles, JsonContentLoader.class::getResourceAsStream);
    }

    /**
     * Creates a loader that reads file contents through the given opener
     * instead of the classpath, so tests can supply edited JSON text
     * without a fixture file per case.
     *
     * @param contentRoot path prefix with a trailing slash, used to build file paths and messages
     * @param lessonFiles lesson file names under the root's lessons directory, in display order
     * @param resourceOpener opens the file at a full path, returning null if it does not exist
     */
    JsonContentLoader(String contentRoot, List<String> lessonFiles, Function<String, InputStream> resourceOpener) {
        this.contentRoot = Objects.requireNonNull(contentRoot, "contentRoot");
        this.lessonFiles = List.copyOf(lessonFiles);
        this.resourceOpener = Objects.requireNonNull(resourceOpener, "resourceOpener");
    }

    /**
     * Loads every lesson in display order.
     *
     * @return an unmodifiable list of lessons
     * @throws ContentLoadException if a lesson file is missing, malformed,
     *     or does not conform to the content schema, or if an exercise id
     *     is used twice in any lesson
     */
    public List<Lesson> loadLessons() {
        List<Lesson> lessons = new ArrayList<>();
        Map<String, String> fileByExerciseId = new HashMap<>();
        for (String file : lessonFiles) {
            JsonObject json = loadDocument(ContentFiles.LESSONS_DIR + file);
            Lesson lesson = parseLesson(json, file);
            requireUniqueExerciseIds(lesson, file, fileByExerciseId);
            lessons.add(lesson);
        }
        return List.copyOf(lessons);
    }

    /**
     * Checks that no exercise in a lesson reuses an id from the same or an
     * earlier lesson. Saved progress is keyed by exercise id alone, so two
     * exercises with one id would share progress.
     *
     * @param lesson the lesson just parsed
     * @param file the lesson file name, used in error messages
     * @param fileByExerciseId the file each id seen so far came from; this
     *     lesson's ids are added to it
     * @throws ContentLoadException if an exercise id was already used
     */
    private static void requireUniqueExerciseIds(Lesson lesson, String file, Map<String, String> fileByExerciseId) {
        for (Exercise exercise : lesson.exercises()) {
            String firstFile = fileByExerciseId.putIfAbsent(exercise.id(), file);
            if (firstFile != null) {
                throw new ContentLoadException(
                        file + ": duplicate exercise id '" + exercise.id() + "', first used in " + firstFile);
            }
        }
    }

    /**
     * Loads the reference categories in file order.
     *
     * @return an unmodifiable list of reference categories
     * @throws ContentLoadException if the reference file is missing,
     *     malformed, has no categories, or does not conform to the content schema
     */
    public List<ReferenceCategory> loadReferenceCategories() {
        String file = ContentFiles.REFERENCE_FILE;
        JsonObject json = loadDocument(file);
        JsonArray categories = requireArray(json, CATEGORIES_FIELD, file);
        if (categories.isEmpty()) {
            throw new ContentLoadException(file + ": field '" + CATEGORIES_FIELD + "' must not be empty");
        }
        List<ReferenceCategory> result = new ArrayList<>();
        for (int i = 0; i < categories.size(); i++) {
            String entryContext = file + " categories[" + i + "]";
            result.add(parseCategory(requireObject(categories.get(i), entryContext), entryContext));
        }
        return List.copyOf(result);
    }

    /**
     * Reads a content file, checks that its root is an object, and checks
     * that it declares the supported schema version.
     *
     * @param path file path relative to the content root
     * @return the file's root object
     * @throws ContentLoadException if the file is missing, unreadable,
     *     malformed, or declares an unsupported schema version
     */
    private JsonObject loadDocument(String path) {
        String fullPath = contentRoot + path;
        JsonObject json = requireObject(parseResource(fullPath), fullPath + " root");
        requireSchemaVersion(json, fullPath);
        return json;
    }

    /**
     * Parses a content file as strict JSON. Comments, single quotes,
     * unquoted names, NaN, trailing commas, and anything after the
     * top-level value are rejected, so a typo fails the build instead of
     * loading.
     *
     * @param fullPath full path of the file, passed to the resource opener
     * @return the parsed JSON, which is JsonNull for an empty file
     * @throws ContentLoadException if the resource is missing, unreadable, or malformed
     */
    private JsonElement parseResource(String fullPath) {
        try (InputStream stream = resourceOpener.apply(fullPath)) {
            if (stream == null) {
                throw new ContentLoadException("Resource not found: " + fullPath);
            }
            JsonReader reader = new JsonReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            reader.setStrictness(Strictness.STRICT);
            JsonElement root = JsonParser.parseReader(reader);
            // parseReader(JsonReader) stops after the first value, unlike
            // parseReader(Reader), so check that nothing follows it.
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new ContentLoadException("Malformed JSON in " + fullPath + ": content after the top-level value");
            }
            return root;
        } catch (JsonIOException e) {
            // Gson wraps an IOException thrown while reading as JsonIOException,
            // a JsonParseException subtype, so it must be caught first.
            throw new ContentLoadException("Failed to read resource: " + fullPath, e);
        } catch (JsonParseException | MalformedJsonException e) {
            // MalformedJsonException is an IOException, so it must be caught
            // before the IOException handler below.
            throw new ContentLoadException("Malformed JSON in " + fullPath, e);
        } catch (IOException e) {
            throw new ContentLoadException("Failed to read resource: " + fullPath, e);
        }
    }

    /**
     * Checks that a content file declares the schema version this loader reads.
     *
     * @param json the file's root object
     * @param context location prefix for error messages
     * @throws ContentLoadException if the version is missing, not a number, or unsupported
     */
    private static void requireSchemaVersion(JsonObject json, String context) {
        JsonElement element = requireField(json, SCHEMA_VERSION_FIELD, context);
        String unsupportedMessage = context + ": unsupported " + SCHEMA_VERSION_FIELD + " " + element + ", expected "
                + SUPPORTED_SCHEMA_VERSION;
        boolean isNumber =
                element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber();
        if (!isNumber) {
            throw new ContentLoadException(unsupportedMessage);
        }
        if (!isSupportedSchemaVersion(element, unsupportedMessage)) {
            throw new ContentLoadException(unsupportedMessage);
        }
    }

    /**
     * Compares a numeric schema-version value with the supported version.
     *
     * @param number the schema-version value, already known to be a JSON number
     * @param unsupportedMessage error message used if the number cannot be read
     * @return true if the value equals the supported version exactly
     * @throws ContentLoadException if the number is too large to compare
     */
    private static boolean isSupportedSchemaVersion(JsonElement number, String unsupportedMessage) {
        try {
            // Compare the exact value: getAsInt() would truncate 1.5 and wrap
            // 4294967297 to 1, letting an unsupported file load as version 1.
            return number.getAsBigDecimal().compareTo(BigDecimal.valueOf(SUPPORTED_SCHEMA_VERSION)) == 0;
        } catch (NumberFormatException e) {
            // Gson refuses numbers with a huge exponent such as 1e100000.
            throw new ContentLoadException(unsupportedMessage, e);
        }
    }

    /**
     * Builds a lesson and its exercises from a lesson file's root object.
     *
     * @param json the lesson file's root object
     * @param file the lesson file name, used in error messages
     * @return the lesson
     * @throws ContentLoadException if the lesson does not conform to the content schema
     */
    private static Lesson parseLesson(JsonObject json, String file) {
        String id = requireString(json, ID_FIELD, file);
        String title = requireString(json, TITLE_FIELD, file);
        String explanation = requireString(json, EXPLANATION_FIELD, file);

        JsonArray exerciseArray = requireArray(json, EXERCISES_FIELD, file);
        List<Exercise> exercises = new ArrayList<>();
        for (int i = 0; i < exerciseArray.size(); i++) {
            String entryContext = file + " exercises[" + i + "]";
            JsonObject exercise = requireObject(exerciseArray.get(i), entryContext);
            exercises.add(parseExercise(exercise, file, entryContext));
        }

        return construct(() -> new Lesson(id, title, explanation, exercises), file);
    }

    /**
     * Builds an exercise from its JSON object.
     *
     * @param json the exercise object
     * @param file the lesson file name, used in error messages
     * @param entryContext the exercise's position, such as "lesson.json exercises[0]",
     *     used in errors about its id before the id is known
     * @return the exercise
     * @throws ContentLoadException if the exercise does not conform to the content schema
     */
    private static Exercise parseExercise(JsonObject json, String file, String entryContext) {
        String id = requireString(json, ID_FIELD, entryContext);
        String context = file + " exercise " + id;
        String title = requireString(json, TITLE_FIELD, context);
        String prompt = requireString(json, PROMPT_FIELD, context);
        MatchMode matchMode = parseMatchMode(requireString(json, MATCH_MODE_FIELD, context), context);
        String solution = requireString(json, SOLUTION_FIELD, context);
        List<TestString> shouldMatch = parseTestStrings(json, SHOULD_MATCH_FIELD, context);
        List<TestString> shouldNotMatch = parseTestStrings(json, SHOULD_NOT_MATCH_FIELD, context);
        String hint = optionalString(json, HINT_FIELD, context);
        String solutionNote = optionalString(json, SOLUTION_NOTE_FIELD, context);

        return construct(
                () -> new Exercise(
                        id, title, prompt, matchMode, shouldMatch, shouldNotMatch, hint, solution, solutionNote),
                context);
    }

    /**
     * Maps a content-file match mode to the matcher's mode.
     *
     * @param value the match-mode value from the file: "find" or "full"
     * @param context location prefix for error messages
     * @return the matching mode, where "full" maps to FULL_MATCH
     * @throws ContentLoadException if the value is not recognized
     */
    private static MatchMode parseMatchMode(String value, String context) {
        return switch (value) {
            case MATCH_MODE_FIND -> MatchMode.FIND;
            case MATCH_MODE_FULL -> MatchMode.FULL_MATCH;
            default -> throw new ContentLoadException(context + ": unrecognized match-mode '" + value + "', expected '"
                    + MATCH_MODE_FIND + "' or '" + MATCH_MODE_FULL + "'");
        };
    }

    /**
     * Builds the test strings stored in one of an exercise's arrays.
     *
     * @param exercise the exercise object
     * @param field the array field name, such as "should-match"
     * @param context location prefix for error messages
     * @return the test strings in file order
     * @throws ContentLoadException if the array or any entry does not conform to the content schema
     */
    private static List<TestString> parseTestStrings(JsonObject exercise, String field, String context) {
        JsonArray array = requireArray(exercise, field, context);
        List<TestString> result = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            String entryContext = context + " " + field + "[" + i + "]";
            JsonObject entry = requireObject(array.get(i), entryContext);
            String string = requireString(entry, STRING_FIELD, entryContext);
            String failureMessage = requireString(entry, FAILURE_MESSAGE_FIELD, entryContext);
            result.add(construct(() -> new TestString(string, failureMessage), entryContext));
        }
        return result;
    }

    /**
     * Builds a reference category and its tokens from its JSON object.
     *
     * @param json the category object
     * @param entryContext the category's position, such as "reference.json categories[0]",
     *     used in errors about its name before the name is known
     * @return the reference category
     * @throws ContentLoadException if the category does not conform to the content schema
     */
    private static ReferenceCategory parseCategory(JsonObject json, String entryContext) {
        String name = requireString(json, CATEGORY_FIELD, entryContext);
        String context = ContentFiles.REFERENCE_FILE + " category '" + name + "'";
        JsonArray tokenArray = requireArray(json, TOKENS_FIELD, context);
        List<ReferenceToken> tokens = new ArrayList<>();
        for (int i = 0; i < tokenArray.size(); i++) {
            String tokenContext = context + " tokens[" + i + "]";
            JsonObject obj = requireObject(tokenArray.get(i), tokenContext);
            String token = requireString(obj, TOKEN_FIELD, tokenContext);
            String meaning = requireString(obj, MEANING_FIELD, tokenContext);
            String insert = optionalString(obj, INSERT_FIELD, tokenContext);
            tokens.add(construct(() -> new ReferenceToken(token, meaning, insert), tokenContext));
        }
        return construct(() -> new ReferenceCategory(name, tokens), context);
    }

    /**
     * Runs a record constructor, reporting a rejected value as a content error.
     *
     * @param constructor builds the record
     * @param context location prefix for error messages
     * @param <T> the record type
     * @return the record
     * @throws ContentLoadException if the constructor rejects a value
     */
    private static <T> T construct(Supplier<T> constructor, String context) {
        try {
            return constructor.get();
        } catch (IllegalArgumentException e) {
            throw new ContentLoadException(context + ": " + e.getMessage(), e);
        }
    }

    /**
     * Returns a required field, treating an explicit JSON null as missing.
     *
     * @param json the object holding the field
     * @param field the field name
     * @param context location prefix for error messages
     * @return the field's value, never JSON null
     * @throws ContentLoadException if the field is absent or null
     */
    private static JsonElement requireField(JsonObject json, String field, String context) {
        JsonElement element = json.get(field);
        if (element == null || element.isJsonNull()) {
            throw new ContentLoadException(context + ": missing required field '" + field + "'");
        }
        return element;
    }

    /**
     * Returns a required string field.
     *
     * @param json the object holding the field
     * @param field the field name
     * @param context location prefix for error messages
     * @return the string value
     * @throws ContentLoadException if the field is absent, null, or not a JSON string
     */
    private static String requireString(JsonObject json, String field, String context) {
        return asString(requireField(json, field, context), field, context);
    }

    /**
     * Returns an optional string field.
     *
     * @param json the object holding the field
     * @param field the field name
     * @param context location prefix for error messages
     * @return the string value, or null if the field is absent or JSON null
     * @throws ContentLoadException if the field is present but not a JSON string
     */
    private static String optionalString(JsonObject json, String field, String context) {
        JsonElement element = json.get(field);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        return asString(element, field, context);
    }

    /**
     * Converts a field value to a string without coercing numbers, booleans, or arrays.
     *
     * @param element the field value
     * @param field the field name, used in error messages
     * @param context location prefix for error messages
     * @return the string value
     * @throws ContentLoadException if the value is not a JSON string
     */
    private static String asString(JsonElement element, String field, String context) {
        boolean isString =
                element.isJsonPrimitive() && element.getAsJsonPrimitive().isString();
        if (!isString) {
            throw new ContentLoadException(context + ": field '" + field + "' must be a string, got " + element);
        }
        return element.getAsString();
    }

    /**
     * Returns a required array field.
     *
     * @param json the object holding the field
     * @param field the field name
     * @param context location prefix for error messages
     * @return the array
     * @throws ContentLoadException if the field is absent, null, or not a JSON array
     */
    private static JsonArray requireArray(JsonObject json, String field, String context) {
        JsonElement element = requireField(json, field, context);
        if (!element.isJsonArray()) {
            throw new ContentLoadException(context + ": field '" + field + "' must be an array, got " + element);
        }
        return element.getAsJsonArray();
    }

    /**
     * Checks that a JSON value is an object.
     *
     * @param element the value, such as an array entry or a file's root
     * @param context location of the value, used in error messages
     * @return the object
     * @throws ContentLoadException if the value is not a JSON object
     */
    private static JsonObject requireObject(JsonElement element, String context) {
        if (!element.isJsonObject()) {
            throw new ContentLoadException(context + ": expected a JSON object, got " + element);
        }
        return element.getAsJsonObject();
    }
}
