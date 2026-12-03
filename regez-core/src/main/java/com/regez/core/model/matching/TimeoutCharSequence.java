package com.regez.core.model.matching;

import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Purpose: Wraps a CharSequence so that every charAt() call checks
 *          a deadline and a cancel flag. The regex engine reads its
 *          input through charAt(), so throwing from here stops a
 *          runaway pattern that would otherwise freeze the app.
 *          The deadline starts when the wrapper is constructed.
 */
public class TimeoutCharSequence implements CharSequence {

    /** Default time limit for a match, in milliseconds. */
    public static final long DEFAULT_TIMEOUT_MILLIS = 2_000;

    /** How many charAt() calls pass between clock reads. Must be a power of two. */
    private static final int CLOCK_CHECK_INTERVAL = 1024;

    private final CharSequence delegate;
    private final long timeoutMillis;
    private final long timeoutNanos;
    private final long startNanos;
    private final AtomicBoolean cancelFlag;

    // Only the thread running the match touches this, so it needs no synchronisation.
    private int callCount;

    /**
     * Wraps a CharSequence with the default 2 second deadline and
     * its own cancel flag (which no one else can set).
     *
     * @param delegate the text to wrap
     * @throws IllegalArgumentException if delegate is null
     */
    public TimeoutCharSequence(CharSequence delegate) {
        this(delegate, DEFAULT_TIMEOUT_MILLIS, new AtomicBoolean());
    }

    /**
     * Wraps a CharSequence with the given deadline and cancel flag.
     * Setting the flag from any thread makes the next charAt() call throw.
     *
     * @param delegate the text to wrap
     * @param timeoutMillis the time limit in milliseconds, starting now
     * @param cancelFlag the flag callers set to cancel the match in progress
     * @throws IllegalArgumentException if delegate or cancelFlag is null,
     *         or timeoutMillis is not positive
     */
    public TimeoutCharSequence(CharSequence delegate, long timeoutMillis, AtomicBoolean cancelFlag) {
        if (delegate == null) {
            throw new IllegalArgumentException("Delegate must not be null");
        }
        if (cancelFlag == null) {
            throw new IllegalArgumentException("Cancel flag must not be null");
        }
        if (timeoutMillis <= 0) {
            throw new IllegalArgumentException("Timeout must be positive: " + timeoutMillis);
        }
        this.delegate = delegate;
        this.timeoutMillis = timeoutMillis;
        this.timeoutNanos = TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        this.startNanos = System.nanoTime();
        this.cancelFlag = cancelFlag;
    }

    /**
     * Returns the character at the given index after checking the
     * cancel flag and the deadline.
     *
     * @param index the index of the character
     * @return the character at the index
     * @throws CancellationException if the cancel flag has been set
     * @throws MatchTimeoutException if the deadline has passed
     */
    @Override
    public char charAt(int index) {
        if (cancelFlag.get()) {
            throw new CancellationException("Match cancelled");
        }
        // Reading the clock on every call is costly on the engine's hottest path,
        // so sample it once per CLOCK_CHECK_INTERVAL calls. The cancel flag stays
        // per-call because it is a cheap read and cancel latency matters.
        // Subtract before comparing so the check survives nanoTime() wrapping.
        if ((callCount++ & (CLOCK_CHECK_INTERVAL - 1)) == 0 && System.nanoTime() - startNanos > timeoutNanos) {
            throw new MatchTimeoutException(timeoutMillis);
        }
        return delegate.charAt(index);
    }

    /**
     * Returns the length of the wrapped text.
     *
     * @return the length
     */
    @Override
    public int length() {
        return delegate.length();
    }

    /**
     * Returns a subsequence of the wrapped text. The result is not
     * wrapped: the engine only calls this to read out a finished match.
     *
     * @param start the start index (inclusive)
     * @param end the end index (exclusive)
     * @return the subsequence
     */
    @Override
    public CharSequence subSequence(int start, int end) {
        return delegate.subSequence(start, end);
    }

    /**
     * Returns the wrapped text as a String.
     *
     * @return the wrapped text
     */
    @Override
    public String toString() {
        return delegate.toString();
    }
}
