package com.regez.core.model.storage;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Purpose: Application settings held only in memory. Used when the
 *          settings file cannot be opened, so the app still works
 *          for the session but nothing is saved.
 */
public class InMemorySettings implements Settings {

    private static final String DEFAULT_THEME = "light";

    private int lastFlags;
    private Path lastFolder;
    private boolean examplesSeeded;
    private String theme = DEFAULT_THEME;

    @Override
    public synchronized int getLastFlags() {
        return lastFlags;
    }

    @Override
    public synchronized void setLastFlags(int flags) {
        lastFlags = flags;
    }

    @Override
    public synchronized Path getLastFolder() {
        if (lastFolder != null && Files.isDirectory(lastFolder)) {
            return lastFolder;
        }
        return Path.of(System.getProperty("user.home"));
    }

    @Override
    public synchronized void setLastFolder(Path folder) {
        lastFolder = folder;
    }

    @Override
    public synchronized boolean isExamplesSeeded() {
        return examplesSeeded;
    }

    @Override
    public synchronized void setExamplesSeeded(boolean seeded) {
        examplesSeeded = seeded;
    }

    @Override
    public synchronized String getTheme() {
        return theme;
    }

    @Override
    public synchronized void setTheme(String theme) {
        if (theme == null) {
            throw new IllegalArgumentException("Theme must not be null");
        }
        this.theme = theme;
    }
}
