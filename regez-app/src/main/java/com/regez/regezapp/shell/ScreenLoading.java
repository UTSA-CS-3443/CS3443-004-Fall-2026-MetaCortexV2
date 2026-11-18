/* *************************************************
 *  Purpose: Decides whether a screen that fails to
 *           load stops startup or is replaced, kept
 *           free of JavaFX so it can be unit tested.
 ************************************************* */

package com.regez.regezapp.shell;

import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.function.Supplier;

/**
 * Loads a non-essential screen, falling back to a replacement when it fails
 * so one broken screen does not stop the rest of the app from opening.
 */
final class ScreenLoading {

    private ScreenLoading() {}

    /**
     * Loads a screen, or logs the failure and returns a fallback.
     *
     * <p>Only UncheckedIOException is caught: the shell's FXML loading wraps
     * every load failure in it, including an exception thrown by the
     * screen's controller during initialize and an fx:id mismatch.
     *
     * @param path the screen's FXML location, used in the log message
     * @param load loads the screen
     * @param fallback creates the replacement shown when loading fails
     * @param log receives the failure at ERROR level
     * @param <T> the screen type
     * @return the loaded screen, or the fallback if loading failed
     */
    static <T> T loadOrFallback(String path, Supplier<T> load, Supplier<T> fallback, Logger log) {
        try {
            return load.get();
        } catch (UncheckedIOException e) {
            log.log(Level.ERROR, "Could not open screen " + path + "; showing a placeholder instead", e);
            return fallback.get();
        }
    }
}
