package com.regez.core.storage;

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
     * Retrieves the most recently selected folder.
     *
     * @return the path of the previously selected folder
     */
    Path getLastFolder();

    /**
     * Updates the most recently selected folder.
     *
     * @param folder the path of the folder to store
     */
    void setLastFolder(Path folder);
}
