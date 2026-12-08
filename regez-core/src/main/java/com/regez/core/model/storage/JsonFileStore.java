package com.regez.core.model.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.format.DateTimeParseException;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Purpose: Shared JSON file handling for the storage classes.
 *          Every file carries a schemaVersion field, is written
 *          to a temp file and renamed into place, and is backed
 *          up (renamed with a .bak suffix) and replaced with a
 *          fresh default when it cannot be read.
 */
final class JsonFileStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String VERSION_FIELD = "schemaVersion";
    private static final String BACKUP_SUFFIX = ".bak";

    private JsonFileStore() {}

    /**
     * Loads the file, or returns a fresh default if it is missing or corrupt.
     * A corrupt file is renamed to {@code <name>.bak} (replacing any earlier
     * backup) and the default is written in its place.
     *
     * @param file the JSON file to load
     * @param type the class the JSON maps onto
     * @param schemaVersion the only schema version this code understands
     * @param defaults creates the default contents
     * @param validator throws if the parsed contents are unusable
     * @return the loaded contents, or the default
     * @throws UncheckedIOException if the file cannot be read, backed up, or replaced
     */
    static <T> T load(Path file, Class<T> type, int schemaVersion, Supplier<T> defaults, Consumer<T> validator) {
        if (!Files.exists(file)) {
            return defaults.get();
        }
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            if (!root.has(VERSION_FIELD) || root.get(VERSION_FIELD).getAsInt() != schemaVersion) {
                throw new IllegalArgumentException("Unsupported schema version");
            }
            T value = GSON.fromJson(root, type);
            validator.accept(value);
            return value;
        } catch (CharacterCodingException e) {
            return replaceCorrupt(file, defaults);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + file, e);
        } catch (JsonParseException
                | IllegalStateException
                | UnsupportedOperationException
                | IllegalArgumentException
                | DateTimeParseException e) {
            // Exactly the ways bad content surfaces: malformed JSON, a wrong
            // JSON shape (getAsJsonObject / getAsInt), a bad number, or a
            // failed validator. Anything else (an NPE, say) is our bug and
            // must propagate rather than destroy the user's data.
            return replaceCorrupt(file, defaults);
        }
    }

    /**
     * Writes the data to a temp file in the same directory, then renames
     * it over the target so a crash never leaves a half-written file.
     *
     * @param file the destination file
     * @param data the object to serialize
     * @throws UncheckedIOException if the write fails
     */
    static void save(Path file, Object data) {
        Path directory = file.toAbsolutePath().getParent();
        try {
            Files.createDirectories(directory);
            Path temp = Files.createTempFile(directory, file.getFileName().toString(), ".tmp");
            try {
                Files.writeString(temp, GSON.toJson(data), StandardCharsets.UTF_8);
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write " + file, e);
        }
    }

    private static <T> T replaceCorrupt(Path file, Supplier<T> defaults) {
        Path backup = file.resolveSibling(file.getFileName() + BACKUP_SUFFIX);
        try {
            Files.move(file, backup, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not back up corrupt file " + file, e);
        }
        T fresh = defaults.get();
        save(file, fresh);
        return fresh;
    }
}
