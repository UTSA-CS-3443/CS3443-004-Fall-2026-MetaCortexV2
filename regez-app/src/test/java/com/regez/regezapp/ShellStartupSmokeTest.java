/* *************************************************
 *  Purpose: Starts the JavaFX toolkit and loads
 *           shell.fxml the way the app does at
 *           startup, so FXML load failures are
 *           caught by CI. Runs on Linux only.
 ************************************************* */

package com.regez.regezapp;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

@EnabledOnOs(OS.LINUX)
class ShellStartupSmokeTest {
    private static final String SHELL_FXML = "shell/shell.fxml";
    private static final String DISPLAY_VARIABLE = "DISPLAY";
    private static final String CI_VARIABLE = "CI";
    private static final String USER_HOME_PROPERTY = "user.home";
    private static final long LOAD_TIMEOUT_SECONDS = 60;

    /**
     * Loads the shell, which in turn loads every screen wired in at startup, and fails if any
     * of those loads throws.
     *
     * @param temporaryHome an empty directory that stands in for the user's home directory
     * @throws InterruptedException if the test thread is interrupted while waiting for the load
     * @throws ExecutionException if loading shell.fxml throws on the JavaFX thread
     * @throws TimeoutException if the load does not finish within the time limit
     */
    @Test
    void shellFxmlLoadsWithoutThrowing(@TempDir Path temporaryHome)
            throws InterruptedException, ExecutionException, TimeoutException {
        requireDisplay();
        // ShellController reads settings from the user's home directory; point it at an empty
        // directory so the result does not depend on files on the machine running the test.
        String originalHome = System.getProperty(USER_HOME_PROPERTY);
        System.setProperty(USER_HOME_PROPERTY, temporaryHome.toString());
        try {
            assertNotNull(loadShellOnFxThread());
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
     * Starts the JavaFX toolkit and loads shell.fxml on the JavaFX thread.
     *
     * @return the root node of the loaded shell
     * @throws InterruptedException if the test thread is interrupted while waiting for the load
     * @throws ExecutionException if loading shell.fxml throws on the JavaFX thread
     * @throws TimeoutException if the load does not finish within the time limit
     */
    private static Parent loadShellOnFxThread() throws InterruptedException, ExecutionException, TimeoutException {
        assertNotNull(
                RegEzApplication.class.getResource(SHELL_FXML), SHELL_FXML + " was not found next to RegEzApplication");
        // A FutureTask carries anything thrown on the JavaFX thread back to the test thread.
        FutureTask<Parent> loadTask =
                new FutureTask<>(() -> FXMLLoader.load(RegEzApplication.class.getResource(SHELL_FXML)));
        Platform.startup(loadTask);
        return loadTask.get(LOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }
}
