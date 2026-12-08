package com.regez.core.model.testing;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Purpose: Runs a task on a thread with a small, fixed stack so
 *          that tests which rely on a StackOverflowError do not
 *          depend on the JVM's default -Xss.
 */
public final class SmallStack {

    private static final long STACK_BYTES = 256 * 1024;
    private static final long JOIN_TIMEOUT_MILLIS = 10_000;

    private SmallStack() {}

    /**
     * Runs the task on a small-stack thread and returns its result.
     *
     * @param <T> the task's result type
     * @param task the work to run
     * @return whatever the task returned
     * @throws InterruptedException if interrupted while waiting for the task
     * @throws AssertionError if the task does not finish in time or throws
     */
    public static <T> T call(Supplier<T> task) throws InterruptedException {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread worker = new Thread(null, () -> result.set(task.get()), "small-stack", STACK_BYTES);
        worker.setUncaughtExceptionHandler((thread, thrown) -> failure.set(thrown));
        worker.start();
        worker.join(JOIN_TIMEOUT_MILLIS);
        if (worker.isAlive()) {
            throw new AssertionError("Task did not finish within " + JOIN_TIMEOUT_MILLIS + " ms");
        }
        if (failure.get() != null) {
            throw new AssertionError("Task threw instead of returning", failure.get());
        }
        return result.get();
    }
}
