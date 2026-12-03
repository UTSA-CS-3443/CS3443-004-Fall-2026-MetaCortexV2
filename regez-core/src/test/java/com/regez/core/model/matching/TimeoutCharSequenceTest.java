package com.regez.core.model.matching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for TimeoutCharSequence covering delegation,
 *          the deadline, the cancel flag, and argument validation.
 */
class TimeoutCharSequenceTest {

    @Test
    void delegatesToWrappedText() {
        TimeoutCharSequence text = new TimeoutCharSequence("hello world");

        assertEquals(11, text.length());
        assertEquals('w', text.charAt(6));
        assertEquals("lo w", text.subSequence(3, 7).toString());
        assertEquals("hello world", text.toString());
    }

    @Test
    void wrapsAnyCharSequence() {
        TimeoutCharSequence text = new TimeoutCharSequence(new StringBuilder("hello world"));

        assertEquals(11, text.length());
        assertEquals('w', text.charAt(6));
        assertEquals("lo w", text.subSequence(3, 7).toString());
        assertEquals("hello world", text.toString());
    }

    @Test
    void charAtThrowsAfterDeadline() throws InterruptedException {
        TimeoutCharSequence text = new TimeoutCharSequence("abc", 20, new AtomicBoolean());

        assertEquals('a', text.charAt(0));
        Thread.sleep(50);

        // The clock is only sampled every few calls, so keep reading until it is.
        assertThrows(MatchTimeoutException.class, () -> {
            for (int i = 0; i < 2_048; i++) {
                text.charAt(0);
            }
        });
    }

    @Test
    void charAtThrowsOnceCancelFlagIsSet() {
        AtomicBoolean cancelFlag = new AtomicBoolean();
        TimeoutCharSequence text = new TimeoutCharSequence("abc", 60_000, cancelFlag);

        assertEquals('b', text.charAt(1));
        cancelFlag.set(true);

        assertThrows(CancellationException.class, () -> text.charAt(1));
    }

    @Test
    void cancelWinsOverIndexOutOfBounds() {
        TimeoutCharSequence text = new TimeoutCharSequence("abc", 60_000, new AtomicBoolean(true));

        assertThrows(CancellationException.class, () -> text.charAt(99));
    }

    @Test
    void rejectsNullDelegate() {
        assertThrows(IllegalArgumentException.class, () -> new TimeoutCharSequence(null));
    }

    @Test
    void rejectsNullCancelFlag() {
        assertThrows(IllegalArgumentException.class, () -> new TimeoutCharSequence("abc", 100, null));
    }

    @Test
    void rejectsNonPositiveTimeout() {
        assertThrows(IllegalArgumentException.class, () -> new TimeoutCharSequence("abc", 0, new AtomicBoolean()));
        assertThrows(IllegalArgumentException.class, () -> new TimeoutCharSequence("abc", -5, new AtomicBoolean()));
    }
}
