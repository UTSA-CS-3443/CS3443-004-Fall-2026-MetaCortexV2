package com.regez.core.model.storage;

import java.nio.file.Path;
import java.util.Locale;

/**
 * Purpose: Works out where RegEz keeps its local JSON files:
 *          ~/.regez/ on macOS and Linux, %APPDATA%/RegEz/ on Windows.
 */
public final class StorageLocation {

    public static final String PATTERNS_FILE = "patterns.json";
    public static final String SETTINGS_FILE = "settings.json";
    public static final String PROGRESS_FILE = "progress.json";

    private StorageLocation() {}

    /**
     * Returns the storage directory for the current machine. The directory
     * is not created here; the stores create it on first write.
     *
     * @return the platform's RegEz storage directory
     */
    public static Path defaultDirectory() {
        return resolve(System.getProperty("os.name", ""), System.getenv("APPDATA"), System.getProperty("user.home"));
    }

    static Path resolve(String osName, String appData, String userHome) {
        if (osName.toLowerCase(Locale.ROOT).contains("win")) {
            Path base = (appData != null && !appData.isBlank())
                    ? Path.of(appData)
                    : Path.of(userHome, "AppData", "Roaming");
            return base.resolve("RegEz");
        }
        return Path.of(userHome, ".regez");
    }
}
