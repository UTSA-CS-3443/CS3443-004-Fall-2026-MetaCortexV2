package com.regez.core.model.storage;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * Purpose: Application settings persisted to a JSON file. Every
 *          setter writes through immediately so settings survive
 *          a restart.
 */
public class JsonSettings implements Settings {

    private static final int SCHEMA_VERSION = 1;
    private static final String DEFAULT_THEME = "light";

    private final Path file;
    private final FileData data;

    /**
     * Opens (or creates) the settings file and writes it once, so storage
     * that cannot be written fails here at startup rather than on the
     * first setting change.
     *
     * @param file the JSON file to use
     * @throws java.io.UncheckedIOException if the file cannot be read or written
     */
    public JsonSettings(Path file) {
        this.file = file;
        this.data = JsonFileStore.load(file, FileData.class, SCHEMA_VERSION, FileData::new, JsonSettings::validate);
        JsonFileStore.save(file, data);
    }

    @Override
    public synchronized int getLastFlags() {
        return data.lastFlags;
    }

    @Override
    public synchronized void setLastFlags(int flags) {
        int previous = data.lastFlags;
        data.lastFlags = flags;
        persist(() -> data.lastFlags = previous);
    }

    @Override
    public synchronized Path getLastFolder() {
        if (data.lastFolder != null) {
            try {
                Path folder = Path.of(data.lastFolder);
                if (Files.isDirectory(folder)) {
                    return folder;
                }
            } catch (InvalidPathException e) {
                // A hand-edited or foreign-platform path: fall through to home.
            }
        }
        return Path.of(System.getProperty("user.home"));
    }

    @Override
    public synchronized void setLastFolder(Path folder) {
        String previous = data.lastFolder;
        data.lastFolder = folder == null ? null : folder.toString();
        persist(() -> data.lastFolder = previous);
    }

    @Override
    public synchronized boolean isExamplesSeeded() {
        return data.examplesSeeded;
    }

    @Override
    public synchronized void setExamplesSeeded(boolean seeded) {
        boolean previous = data.examplesSeeded;
        data.examplesSeeded = seeded;
        persist(() -> data.examplesSeeded = previous);
    }

    @Override
    public synchronized String getTheme() {
        return data.theme;
    }

    @Override
    public synchronized void setTheme(String theme) {
        if (theme == null) {
            throw new IllegalArgumentException("Theme must not be null");
        }
        String previous = data.theme;
        data.theme = theme;
        persist(() -> data.theme = previous);
    }

    /** Writes the file; if that fails, undoes the in-memory change and rethrows. */
    private void persist(Runnable undo) {
        try {
            JsonFileStore.save(file, data);
        } catch (RuntimeException e) {
            undo.run();
            throw e;
        }
    }

    private static void validate(FileData data) {
        if (data == null || data.theme == null) {
            throw new IllegalArgumentException("Missing theme");
        }
    }

    private static final class FileData {
        int schemaVersion = SCHEMA_VERSION;
        int lastFlags;
        String lastFolder;
        boolean examplesSeeded;
        String theme = DEFAULT_THEME;
    }
}
