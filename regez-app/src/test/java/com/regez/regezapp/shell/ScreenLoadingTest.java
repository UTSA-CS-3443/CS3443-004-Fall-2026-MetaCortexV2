/* *************************************************
 *  Purpose: Tests ScreenLoading, which keeps a broken
 *           non-essential screen from stopping startup.
 ************************************************* */

package com.regez.regezapp.shell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import org.junit.jupiter.api.Test;

class ScreenLoadingTest {

    private static final String PATH = "/screens/reference.fxml";

    private final RecordingLogger log = new RecordingLogger();

    /** A screen that loads is returned and the fallback is never built. */
    @Test
    void successfulLoadReturnsScreenWithoutFallback() {
        String screen =
                ScreenLoading.loadOrFallback(PATH, () -> "loaded", () -> fail("Fallback should not be built"), log);

        assertEquals("loaded", screen);
        assertTrue(log.entries.isEmpty(), "Nothing should be logged");
    }

    /** A load failure returns the fallback and logs the path and cause at ERROR. */
    @Test
    void failedLoadReturnsFallbackAndLogsCause() {
        UncheckedIOException failure = new UncheckedIOException("Could not load", new IOException("boom"));

        String screen = ScreenLoading.loadOrFallback(
                PATH,
                () -> {
                    throw failure;
                },
                () -> "placeholder",
                log);

        assertEquals("placeholder", screen);
        assertEquals(1, log.entries.size());
        LogEntry entry = log.entries.get(0);
        assertEquals(Level.ERROR, entry.level());
        assertTrue(entry.message().contains(PATH), entry.message());
        assertSame(failure, entry.thrown());
    }

    /** Errors other than a load failure are bugs in the shell and still propagate. */
    @Test
    void otherExceptionsPropagate() {
        assertThrows(
                IllegalStateException.class,
                () -> ScreenLoading.loadOrFallback(
                        PATH,
                        () -> {
                            throw new IllegalStateException("not a load failure");
                        },
                        () -> "placeholder",
                        log));
        assertTrue(log.entries.isEmpty(), "Nothing should be logged");
    }

    /** A fallback that fails propagates instead of being hidden. */
    @Test
    void failingFallbackPropagates() {
        assertThrows(
                IllegalStateException.class,
                () -> ScreenLoading.loadOrFallback(
                        PATH,
                        () -> {
                            throw new UncheckedIOException(new IOException("boom"));
                        },
                        () -> {
                            throw new IllegalStateException("fallback failed");
                        },
                        log));
    }

    /**
     * One recorded log call.
     *
     * @param level the log level
     * @param message the message
     * @param thrown the attached exception, or null
     */
    private record LogEntry(Level level, String message, Throwable thrown) {}

    /** A System.Logger that records every call, so tests can check what was logged. */
    private static final class RecordingLogger implements Logger {
        private final List<LogEntry> entries = new ArrayList<>();

        /** @return a fixed name for the test logger */
        @Override
        public String getName() {
            return "recording";
        }

        /**
         * @param level the level to check
         * @return true, so every call is recorded
         */
        @Override
        public boolean isLoggable(Level level) {
            return true;
        }

        /**
         * Records a message with an exception.
         *
         * @param level the log level
         * @param bundle unused
         * @param message the message
         * @param thrown the exception
         */
        @Override
        public void log(Level level, ResourceBundle bundle, String message, Throwable thrown) {
            entries.add(new LogEntry(level, message, thrown));
        }

        /**
         * Records a formatted message without an exception.
         *
         * @param level the log level
         * @param bundle unused
         * @param format the message
         * @param params unused
         */
        @Override
        public void log(Level level, ResourceBundle bundle, String format, Object... params) {
            entries.add(new LogEntry(level, format, null));
        }
    }
}
