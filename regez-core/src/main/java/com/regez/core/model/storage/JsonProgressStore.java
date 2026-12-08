package com.regez.core.model.storage;

import com.regez.core.model.grading.ExerciseStatus;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Purpose: Exercise progress persisted to a JSON file. Every save
 *          is written through immediately.
 */
public class JsonProgressStore implements ProgressStore {

    private static final int SCHEMA_VERSION = 1;

    private final Path file;
    private final FileData data;

    /**
     * Opens (or creates) the progress file.
     *
     * @param file the JSON file to use
     * @throws java.io.UncheckedIOException if the file cannot be read or replaced
     */
    public JsonProgressStore(Path file) {
        this.file = file;
        this.data =
                JsonFileStore.load(file, FileData.class, SCHEMA_VERSION, FileData::new, JsonProgressStore::validate);
    }

    @Override
    public synchronized ExerciseProgress get(String exerciseId) {
        requireId(exerciseId);
        Entry entry = data.exercises.get(exerciseId);
        if (entry == null) {
            return new ExerciseProgress(ExerciseStatus.NOT_STARTED, "");
        }
        return new ExerciseProgress(entry.status, entry.lastPattern);
    }

    @Override
    public synchronized void save(String exerciseId, ExerciseStatus status, String lastPattern) {
        requireId(exerciseId);
        if (status == null || lastPattern == null) {
            throw new IllegalArgumentException("Status and last pattern must not be null");
        }
        Entry entry = new Entry();
        entry.status = status;
        entry.lastPattern = lastPattern;
        Entry previous = data.exercises.put(exerciseId, entry);
        try {
            JsonFileStore.save(file, data);
        } catch (RuntimeException e) {
            if (previous == null) {
                data.exercises.remove(exerciseId);
            } else {
                data.exercises.put(exerciseId, previous);
            }
            throw e;
        }
    }

    private static void requireId(String exerciseId) {
        if (exerciseId == null || exerciseId.isBlank()) {
            throw new IllegalArgumentException("Exercise id must not be blank");
        }
    }

    private static void validate(FileData data) {
        if (data == null || data.exercises == null) {
            throw new IllegalArgumentException("Missing exercises map");
        }
        for (Map.Entry<String, Entry> item : data.exercises.entrySet()) {
            Entry entry = item.getValue();
            if (entry == null || entry.status == null || entry.lastPattern == null) {
                throw new IllegalArgumentException("Incomplete progress entry: " + item.getKey());
            }
        }
    }

    private static final class FileData {
        int schemaVersion = SCHEMA_VERSION;
        Map<String, Entry> exercises = new LinkedHashMap<>();
    }

    private static final class Entry {
        ExerciseStatus status;
        String lastPattern;
    }
}
