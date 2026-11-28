/* *************************************************
 *  Purpose: Shares the JavaFX toolkit and propagates
 *           integration test failures to JUnit.
 ************************************************* */

package com.regez.regezapp;

import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;

/**
 * Shares one JavaFX toolkit between integration tests. Platform.startup can
 * run only once per JVM, and Surefire runs both FX test classes in one JVM.
 */
public final class FxTestSupport {
    private static final long FX_TIMEOUT_SECONDS = 60;
    private static boolean started;

    private FxTestSupport() {}

    /**
     * CI supplies DISPLAY on Linux. macOS runs are opt-in. Windows is excluded
     * because redirecting user.home does not isolate its APPDATA storage.
     *
     * @return true when these tests have a supported display environment
     */
    public static boolean hasDisplay() {
        String os = System.getProperty("os.name");
        String display = System.getenv("DISPLAY");
        boolean linux = os.startsWith("Linux");
        boolean mac = os.startsWith("Mac");
        return (linux && display != null && !display.isBlank())
                || ((linux || mac) && Boolean.getBoolean("regez.fx.tests"));
    }

    /**
     * Runs an assertion or setup on the FX thread and propagates its failure.
     *
     * @param action the setup or assertion to run
     * @throws Exception if startup or the action fails, is interrupted, or times out
     */
    public static synchronized void run(Callable<Void> action) throws Exception {
        if (!started) {
            FutureTask<Void> startup = new FutureTask<>(() -> {
                Platform.setImplicitExit(false);
                return null;
            });
            Platform.startup(startup);
            startup.get(FX_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            started = true;
        }
        FutureTask<Void> task = new FutureTask<>(action);
        Platform.runLater(task);
        task.get(FX_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }
}
