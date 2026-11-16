/* *************************************************
 *  Purpose: Starts the JavaFX toolkit and runs
 *           RegEzApplication.start, so anything
 *           that would crash the app at launch
 *           (fonts, FXML, stylesheet, scene) is
 *           caught by CI. Runs on Linux only.
 ************************************************* */

package com.regez.regezapp;

import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

@EnabledOnOs(OS.LINUX)
class ShellStartupSmokeTest {
    private static final String DISPLAY_VARIABLE = "DISPLAY";
    private static final String CI_VARIABLE = "CI";
    private static final String USER_HOME_PROPERTY = "user.home";
    private static final long START_TIMEOUT_SECONDS = 60;

    /**
     * Runs the application's own start method, which loads the fonts, every screen wired in
     * at startup, and the stylesheet, and fails if any of that throws.
     *
     * @param temporaryHome an empty directory that stands in for the user's home directory
     * @throws InterruptedException if the test thread is interrupted while waiting for startup
     * @throws ExecutionException if startup throws on the JavaFX thread
     * @throws TimeoutException if startup does not finish within the time limit
     */
    @Test
    void applicationStartsWithoutThrowing(@TempDir Path temporaryHome)
            throws InterruptedException, ExecutionException, TimeoutException {
        requireDisplay();
        // ShellController reads settings from the user's home directory; point it at an empty
        // directory so the result does not depend on files on the machine running the test.
        String originalHome = System.getProperty(USER_HOME_PROPERTY);
        System.setProperty(USER_HOME_PROPERTY, temporaryHome.toString());
        try {
            startApplicationOnFxThread();
        } finally {
            System.setProperty(USER_HOME_PROPERTY, originalHome);
        }
    }

    /**
     * Skips the test on a developer machine with no display, but fails it on CI, where a
     * missing display means the workflow no longer provides one and the test would otherwise
     * stop running without anyone noticing.
     */
    private static void requireDisplay() {
        String display = System.getenv(DISPLAY_VARIABLE);
        boolean hasDisplay = display != null && !display.isBlank();
        boolean isRunningOnCi = System.getenv(CI_VARIABLE) != null;
        if (isRunningOnCi && !hasDisplay) {
            fail(DISPLAY_VARIABLE + " is not set on CI; run the Linux build under xvfb-run");
        }
        assumeTrue(hasDisplay, DISPLAY_VARIABLE + " is not set, so the JavaFX toolkit cannot start");
    }

    /**
     * Starts the JavaFX toolkit, runs RegEzApplication.start on the JavaFX thread, and closes
     * the window it opens.
     *
     * @throws InterruptedException if the test thread is interrupted while waiting for startup
     * @throws ExecutionException if startup throws on the JavaFX thread
     * @throws TimeoutException if startup does not finish within the time limit
     */
    private static void startApplicationOnFxThread() throws InterruptedException, ExecutionException, TimeoutException {
        // A FutureTask carries anything thrown on the JavaFX thread back to the test thread.
        FutureTask<Void> startTask = new FutureTask<>(() -> {
            Stage stage = new Stage();
            new RegEzApplication().start(stage);
            stage.hide();
            return null;
        });
        // Platform.startup may be called only once per JVM, and Surefire runs every test class
        // in this module in one JVM. A second test that needs the toolkit must share this
        // startup rather than call it again.
        Platform.startup(startTask);
        startTask.get(START_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }
}
