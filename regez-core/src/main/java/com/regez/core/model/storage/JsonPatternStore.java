package com.regez.core.model.storage;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Purpose: Saved patterns persisted to a JSON file. Every change is
 *          written through immediately. On first launch the two example
 *          patterns are added once; the Settings seeded flag stops
 *          deleted examples from coming back.
 */
public class JsonPatternStore implements PatternStore {

    private static final int SCHEMA_VERSION = 1;
    private static final String[][] EXAMPLES = {
        {"Email address", "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"},
        {"US ZIP code", "\\b\\d{5}(?:-\\d{4})?\\b"},
    };

    private final Path file;
    private final Clock clock;
    private List<SavedPattern> patterns;

    /**
     * Opens (or creates) the pattern file and seeds the examples if needed.
     *
     * @param file the JSON file to use
     * @param settings supplies and records the one-time seeded flag
     * @throws java.io.UncheckedIOException if the file cannot be read or written
     */
    public JsonPatternStore(Path file, Settings settings) {
        this(file, settings, Clock.systemUTC());
    }

    JsonPatternStore(Path file, Settings settings, Clock clock) {
        this.file = file;
        this.clock = clock;
        FileData data =
                JsonFileStore.load(file, FileData.class, SCHEMA_VERSION, FileData::new, JsonPatternStore::validate);
        List<SavedPattern> loaded = new ArrayList<>();
        for (Entry entry : data.patterns) {
            loaded.add(new SavedPattern(
                    entry.name,
                    entry.pattern,
                    entry.flags,
                    Instant.parse(entry.created),
                    Instant.parse(entry.updated)));
        }
        this.patterns = loaded;
        seedExamples(settings);
    }

    @Override
    public synchronized List<SavedPattern> getAll() {
        return Collections.unmodifiableList(new ArrayList<>(patterns));
    }

    @Override
    public synchronized Optional<SavedPattern> find(String name) {
        int index = indexOf(patterns, name);
        return index < 0 ? Optional.empty() : Optional.of(patterns.get(index));
    }

    @Override
    public synchronized boolean exists(String name) {
        return indexOf(patterns, name) >= 0;
    }

    @Override
    public synchronized SavedPattern create(String name, String pattern, int flags) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name must not be blank");
        }
        requirePattern(pattern);
        String trimmed = name.trim();
        if (indexOf(patterns, trimmed) >= 0) {
            throw new DuplicatePatternNameException(trimmed);
        }
        Instant now = Instant.now(clock);
        SavedPattern created = new SavedPattern(trimmed, pattern, flags, now, now);
        List<SavedPattern> next = new ArrayList<>(patterns);
        next.add(created);
        write(next);
        return created;
    }

    @Override
    public synchronized SavedPattern update(String name, String pattern, int flags) {
        requirePattern(pattern);
        int index = indexOf(patterns, name);
        if (index < 0) {
            throw new IllegalArgumentException("No pattern named \"" + name + "\"");
        }
        SavedPattern old = patterns.get(index);
        SavedPattern updated = new SavedPattern(old.getName(), pattern, flags, old.getCreated(), Instant.now(clock));
        List<SavedPattern> next = new ArrayList<>(patterns);
        next.set(index, updated);
        write(next);
        return updated;
    }

    @Override
    public synchronized boolean delete(String name) {
        int index = indexOf(patterns, name);
        if (index < 0) {
            return false;
        }
        List<SavedPattern> next = new ArrayList<>(patterns);
        next.remove(index);
        write(next);
        return true;
    }

    private void seedExamples(Settings settings) {
        if (settings.isExamplesSeeded()) {
            return;
        }
        Instant now = Instant.now(clock);
        List<SavedPattern> next = new ArrayList<>(patterns);
        for (String[] example : EXAMPLES) {
            if (indexOf(next, example[0]) < 0) {
                next.add(new SavedPattern(example[0], example[1], 0, now, now));
            }
        }
        // Patterns first, flag second: a crash in between re-runs the
        // seeding, which skips names already present.
        write(next);
        settings.setExamplesSeeded(true);
    }

    /** Writes first and swaps the in-memory list only if the write succeeded. */
    private void write(List<SavedPattern> next) {
        FileData data = new FileData();
        for (SavedPattern saved : next) {
            Entry entry = new Entry();
            entry.name = saved.getName();
            entry.pattern = saved.getPattern();
            entry.flags = saved.getFlags();
            entry.created = saved.getCreated().toString();
            entry.updated = saved.getUpdated().toString();
            data.patterns.add(entry);
        }
        JsonFileStore.save(file, data);
        patterns = next;
    }

    private static void requirePattern(String pattern) {
        if (pattern == null) {
            throw new IllegalArgumentException("Pattern must not be null");
        }
    }

    private static int indexOf(List<SavedPattern> list, String name) {
        if (name == null) {
            return -1;
        }
        String key = key(name);
        for (int i = 0; i < list.size(); i++) {
            if (key(list.get(i).getName()).equals(key)) {
                return i;
            }
        }
        return -1;
    }

    private static String key(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    private static void validate(FileData data) {
        if (data == null || data.patterns == null) {
            throw new IllegalArgumentException("Missing patterns list");
        }
        Set<String> names = new HashSet<>();
        for (Entry entry : data.patterns) {
            if (entry == null
                    || entry.name == null
                    || entry.name.isBlank()
                    || entry.pattern == null
                    || entry.created == null
                    || entry.updated == null) {
                throw new IllegalArgumentException("Incomplete pattern entry");
            }
            if (!names.add(key(entry.name))) {
                throw new IllegalArgumentException("Duplicate pattern name: " + entry.name);
            }
            Instant.parse(entry.created);
            Instant.parse(entry.updated);
        }
    }

    private static final class FileData {
        int schemaVersion = SCHEMA_VERSION;
        List<Entry> patterns = new ArrayList<>();
    }

    private static final class Entry {
        String name;
        String pattern;
        int flags;
        String created;
        String updated;
    }
}
