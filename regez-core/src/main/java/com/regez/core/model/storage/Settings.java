package com.regez.core.model.storage;

import java.nio.file.Path;

/**
 * Defines operations for accessing and updating application settings.
 *
 * <p>Implementations may store settings temporarily in memory or
 * persist them between application sessions.
 */
public interface Settings {

    /**
     * Retrieves the most recently used regular expression flags.
     *
     * @return the previously selected Java Pattern flags
     */
    int getLastFlags();

    /**
     * Updates the most recently used regular expression flags.
     *
     * @param flags the Java Pattern flags to store
     */
    void setLastFlags(int flags);

    /**
     * Retrieves the folder the folder chooser should start in. This is only
     * a starting directory; nothing is scanned automatically on launch.
     *
     * @return the previously selected folder, or the user's home directory
     *         if none was stored or the stored one no longer exists
     */
    Path getLastFolder();

    /**
     * Updates the most recently selected folder.
     *
     * @param folder the path of the folder to store, or null to clear it
     */
    void setLastFolder(Path folder);

    /**
     * Reports whether the example patterns have already been seeded.
     *
     * @return true once first-launch seeding has happened
     */
    boolean isExamplesSeeded();

    /**
     * Records whether the example patterns have been seeded.
     *
     * @param seeded true once seeding has happened
     */
    void setExamplesSeeded(boolean seeded);

    /**
     * Retrieves the selected theme name (unused until theming lands).
     *
     * @return the theme name, "light" by default
     */
    String getTheme();

    /**
     * Updates the selected theme name.
     *
     * @param theme the theme name to store
     * @throws IllegalArgumentException if theme is null
     */
    void setTheme(String theme);
}
