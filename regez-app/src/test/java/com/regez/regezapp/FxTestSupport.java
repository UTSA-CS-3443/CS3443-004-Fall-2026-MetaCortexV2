package com.regez.regezapp;

import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;

/** Shares one JavaFX toolkit between integration tests in the same JVM. */
public final class FxTestSupport {
    private static boolean started;

    private FxTestSupport() {}

    /** Runs an assertion or setup on the FX thread and propagates its failure. */
    public static synchronized void run(Callable<Void> action) throws Exception {
        if (!started) {
            FutureTask<Void> startup = new FutureTask<>(() -> {
                Platform.setImplicitExit(false);
                return null;
            });
            Platform.startup(startup);
            startup.get(60, TimeUnit.SECONDS);
            started = true;
        }
        FutureTask<Void> task = new FutureTask<>(action);
        Platform.runLater(task);
        task.get(60, TimeUnit.SECONDS);
    }
}
