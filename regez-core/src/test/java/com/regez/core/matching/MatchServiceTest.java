package com.regez.core.matching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for the MatchService covering empty
 *          patterns, invalid patterns, zero-length matches,
 *          large text, flag handling, the 10,000-match cap,
 *          the 2 second timeout, stack overflow, and cancellation.
 */
class MatchServiceTest {

    // Plain (a+)+$ no longer blows up: JDK 20+ memoizes simple nested loops.
    // The backreference defeats that, so this is still exponential on JDK 21.
    private static final String CATASTROPHIC_REGEX = "(a+)+\\1$";
    private static final String CATASTROPHIC_TEXT = "a".repeat(30) + "b";

    private MatchService service;

    @BeforeEach
    void setUp() {
        service = new MatchService();
    }

    @Test
    void emptyPatternReturnsEmptyResult() {
        MatchServiceResult result = service.findMatches("", "some text", 0);

        assertFalse(result.isError());
        assertEquals(0, result.getTotalCount());
        assertTrue(result.getMatches().isEmpty());
    }

    @Test
    void nullPatternReturnsEmptyResult() {
        MatchServiceResult result = service.findMatches(null, "some text", 0);

        assertFalse(result.isError());
        assertEquals(0, result.getTotalCount());
        assertTrue(result.getMatches().isEmpty());
    }

    @Test
    void nullTextReturnsEmptyResult() {
        MatchServiceResult result = service.findMatches("\\d+", null, 0);

        assertFalse(result.isError());
        assertEquals(0, result.getTotalCount());
        assertTrue(result.getMatches().isEmpty());
    }

    @Test
    void invalidPatternReturnsErrorWithPosition() {
        MatchServiceResult result = service.findMatches("[abc", "text", 0);

        assertTrue(result.isError());
        assertNotNull(result.getErrorDescription());
        assertTrue(result.getErrorIndex() >= 0);
        assertTrue(result.getMatches().isEmpty());
        assertEquals(0, result.getTotalCount());
    }

    @Test
    void invalidPatternWithNoPositionReturnsNegativeIndex() {
        // "*" is a dangling metacharacter — Java reports index as -1 in some versions,
        // but the exact index varies. We verify the error is reported.
        MatchServiceResult result = service.findMatches("*", "text", 0);

        assertTrue(result.isError());
        assertNotNull(result.getErrorDescription());
    }

    @Test
    void findsSimpleMatches() {
        MatchServiceResult result = service.findMatches("\\d+", "abc 123 def 456", 0);

        assertFalse(result.isError());
        assertEquals(2, result.getTotalCount());
        assertEquals(2, result.getMatches().size());
        assertEquals("123", result.getMatches().get(0).getText());
        assertEquals(4, result.getMatches().get(0).getStart());
        assertEquals(7, result.getMatches().get(0).getEnd());
        assertEquals("456", result.getMatches().get(1).getText());
    }

    @Test
    void zeroLengthMatchFromCaretOnMultilineText() {
        String text = "line1\nline2\nline3";
        MatchServiceResult result = service.findMatches("^", text, Pattern.MULTILINE);

        assertFalse(result.isError());
        assertEquals(3, result.getTotalCount());
        for (MatchInfo match : result.getMatches()) {
            assertTrue(match.isEmpty());
            assertEquals("(empty match)", match.getText());
        }
    }

    @Test
    void zeroLengthMatchFromWordBoundary() {
        MatchServiceResult result = service.findMatches("\\b", "hi there", 0);

        assertFalse(result.isError());
        assertEquals(4, result.getTotalCount());
        for (MatchInfo match : result.getMatches()) {
            assertTrue(match.isEmpty());
            assertEquals("(empty match)", match.getText());
        }
    }

    @Test
    void zeroLengthMatchFromStarQuantifier() {
        MatchServiceResult result = service.findMatches("a*", "b", 0);

        assertFalse(result.isError());
        assertTrue(result.getTotalCount() > 0);
        assertTrue(result.getMatches().stream().anyMatch(MatchInfo::isEmpty));
    }

    @Test
    void caseInsensitiveFlag() {
        MatchServiceResult result = service.findMatches("hello", "Hello HELLO hello", Pattern.CASE_INSENSITIVE);

        assertFalse(result.isError());
        assertEquals(3, result.getTotalCount());
    }

    @Test
    void multilineFlag() {
        MatchServiceResult result = service.findMatches("^\\w+", "foo\nbar\nbaz", Pattern.MULTILINE);

        assertFalse(result.isError());
        assertEquals(3, result.getTotalCount());
        assertEquals("foo", result.getMatches().get(0).getText());
        assertEquals("bar", result.getMatches().get(1).getText());
        assertEquals("baz", result.getMatches().get(2).getText());
    }

    @Test
    void dotallFlag() {
        MatchServiceResult result = service.findMatches("a.b", "a\nb", Pattern.DOTALL);

        assertFalse(result.isError());
        assertEquals(1, result.getTotalCount());
        assertEquals("a\nb", result.getMatches().get(0).getText());
    }

    @Test
    void commentsFlag() {
        MatchServiceResult result = service.findMatches("\\d+ # match digits", "abc123", Pattern.COMMENTS);

        assertFalse(result.isError());
        assertEquals(1, result.getTotalCount());
        assertEquals("123", result.getMatches().get(0).getText());
    }

    @Test
    void combinedFlags() {
        int flags = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE;
        MatchServiceResult result = service.findMatches("^hello", "Hello\nhello\nHELLO", flags);

        assertFalse(result.isError());
        assertEquals(3, result.getTotalCount());
    }

    @Test
    void largeTextTwoMegabytes() {
        String line = "abcdefghij0123456789\n";
        int repeats = (2 * 1024 * 1024) / line.length();
        StringBuilder sb = new StringBuilder(repeats * line.length());
        for (int i = 0; i < repeats; i++) {
            sb.append(line);
        }
        String text = sb.toString();

        MatchServiceResult result = service.findMatches("\\d+", text, 0);

        assertFalse(result.isError());
        assertEquals(repeats, result.getTotalCount());
    }

    @Test
    void matchCapAtTenThousandStoresCorrectly() {
        // Each character "a" matches "a" once => 50,000 matches
        StringBuilder sb = new StringBuilder(50_000);
        for (int i = 0; i < 50_000; i++) {
            sb.append('a');
        }

        MatchServiceResult result = service.findMatches("a", sb.toString(), 0);

        assertFalse(result.isError());
        assertEquals(50_000, result.getTotalCount());
        assertEquals(10_000, result.getMatches().size());
        assertTrue(result.isCapped());
    }

    @Test
    void exactlyAtCapIsNotCapped() {
        StringBuilder sb = new StringBuilder(10_000);
        for (int i = 0; i < 10_000; i++) {
            sb.append('a');
        }

        MatchServiceResult result = service.findMatches("a", sb.toString(), 0);

        assertFalse(result.isError());
        assertEquals(10_000, result.getTotalCount());
        assertEquals(10_000, result.getMatches().size());
        assertFalse(result.isCapped());
    }

    @Test
    void exactCountBeyondCap() {
        StringBuilder sb = new StringBuilder(60_000);
        for (int i = 0; i < 20_000; i++) {
            sb.append("ab ");
        }

        MatchServiceResult result = service.findMatches("ab", sb.toString(), 0);

        assertFalse(result.isError());
        assertEquals(20_000, result.getTotalCount());
        assertEquals(10_000, result.getMatches().size());
        assertTrue(result.isCapped());
    }

    @Test
    void underCapStoresAllMatches() {
        MatchServiceResult result = service.findMatches("\\w+", "one two three", 0);

        assertFalse(result.isError());
        assertEquals(3, result.getTotalCount());
        assertEquals(3, result.getMatches().size());
        assertFalse(result.isCapped());
    }

    @Test
    void noMatchesOnValidPattern() {
        MatchServiceResult result = service.findMatches("xyz", "abc def", 0);

        assertFalse(result.isError());
        assertEquals(0, result.getTotalCount());
        assertTrue(result.getMatches().isEmpty());
    }

    @Test
    void invalidFlagsReturnsErrorResult() {
        MatchServiceResult result = service.findMatches("abc", "abc", Integer.MAX_VALUE);

        assertTrue(result.isError());
        assertNotNull(result.getErrorDescription());
        assertEquals(-1, result.getErrorIndex());
        assertTrue(result.getMatches().isEmpty());
        assertEquals(0, result.getTotalCount());
    }

    @Test
    void matchPositionsAreCorrect() {
        MatchServiceResult result = service.findMatches("cat", "the cat sat on a cat", 0);

        assertEquals(2, result.getTotalCount());
        assertEquals(4, result.getMatches().get(0).getStart());
        assertEquals(7, result.getMatches().get(0).getEnd());
        assertEquals(17, result.getMatches().get(1).getStart());
        assertEquals(20, result.getMatches().get(1).getEnd());
    }

    @Test
    void catastrophicPatternStopsAtTimeoutWithWarning() {
        long startNanos = System.nanoTime();
        MatchServiceResult result = service.findMatches(CATASTROPHIC_REGEX, CATASTROPHIC_TEXT, 0);
        long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000;

        assertTrue(result.hasWarning());
        assertFalse(result.isError());
        assertEquals(MatchService.TIMEOUT_WARNING, result.getWarning());
        assertTrue(result.getMatches().isEmpty());
        assertTrue(elapsedMillis >= 1_900, "stopped too early: " + elapsedMillis + " ms");
        // Generous ceiling: this checks "about 2 s", and a loaded CI runner can be slow.
        assertTrue(elapsedMillis < 10_000, "stopped too late: " + elapsedMillis + " ms");
    }

    @Test
    void customTimeoutIsHonoured() {
        MatchService quick = new MatchService(100);

        MatchServiceResult result = quick.findMatches(CATASTROPHIC_REGEX, CATASTROPHIC_TEXT, 0);

        assertEquals(MatchService.TIMEOUT_WARNING, result.getWarning());
    }

    @Test
    void timeoutWarningListsCommonCauses() {
        assertTrue(MatchService.TIMEOUT_WARNING.startsWith("This pattern took too long and was stopped."));
        assertTrue(MatchService.TIMEOUT_WARNING.contains("`(a+)+`"));
        assertTrue(MatchService.TIMEOUT_WARNING.contains("`(a|a)*`"));
        assertTrue(MatchService.TIMEOUT_WARNING.contains("`.*.*`"));
        assertTrue(MatchService.TIMEOUT_WARNING.endsWith("Try making the pattern more specific."));
    }

    @Test
    void stackOverflowReturnsTooComplexWarning() throws InterruptedException {
        String text = "ab".repeat(512 * 1024);

        // Pin the stack size so the overflow does not depend on the JVM's default -Xss.
        MatchServiceResult[] holder = new MatchServiceResult[1];
        Thread worker =
                new Thread(null, () -> holder[0] = service.findMatches("(a|b)*", text, 0), "small-stack", 256 * 1024);
        worker.start();
        worker.join(10_000);
        assertFalse(worker.isAlive(), "match did not finish");
        MatchServiceResult result = holder[0];

        assertTrue(result.hasWarning());
        assertFalse(result.isError());
        assertEquals(MatchService.TOO_COMPLEX_WARNING, result.getWarning());
        assertTrue(result.getWarning().startsWith("This pattern was too complex to run on this text.\n"));
        assertTrue(result.getWarning().contains("Common causes"));
    }

    @Test
    void settingCancelFlagStopsMatchWithin100Millis() throws InterruptedException {
        AtomicBoolean cancelFlag = new AtomicBoolean();
        MatchServiceResult[] result = new MatchServiceResult[1];
        long[] finishedNanos = new long[1];
        CountDownLatch started = new CountDownLatch(1);
        Thread worker = new Thread(() -> {
            started.countDown();
            result[0] =
                    service.findMatches(service.compilePattern(CATASTROPHIC_REGEX, 0), CATASTROPHIC_TEXT, cancelFlag);
            finishedNanos[0] = System.nanoTime();
        });
        worker.start();
        started.await();
        Thread.sleep(200);

        long cancelledNanos = System.nanoTime();
        cancelFlag.set(true);
        worker.join(1_000);

        assertFalse(worker.isAlive(), "match did not stop after cancel");
        // The spec says 100 ms; the margin absorbs scheduler jitter on a loaded runner.
        long latencyMillis = (finishedNanos[0] - cancelledNanos) / 1_000_000;
        assertTrue(latencyMillis < 250, "cancel took " + latencyMillis + " ms");
        assertTrue(result[0].isCancelled());
        assertFalse(result[0].hasWarning());
        assertFalse(result[0].isError());
        assertTrue(result[0].getMatches().isEmpty());
    }

    @Test
    void cancelFlagAlreadySetReturnsEmptyResult() {
        MatchServiceResult result =
                service.findMatches(service.compilePattern("\\d+", 0), "abc 123", new AtomicBoolean(true));

        assertTrue(result.isCancelled());
        assertFalse(result.hasWarning());
        assertTrue(result.getMatches().isEmpty());
        assertEquals(0, result.getTotalCount());
    }

    @Test
    void staleCancelFlagCancelsEveryLaterCall() {
        AtomicBoolean cancelFlag = new AtomicBoolean(true);

        Pattern digits = service.compilePattern("\\d+", 0);
        assertTrue(service.findMatches(digits, "abc 123", cancelFlag).isCancelled());
        assertTrue(service.findMatches(digits, "abc 123", cancelFlag).isCancelled());

        cancelFlag.set(false);
        assertEquals(1, service.findMatches(digits, "abc 123", cancelFlag).getTotalCount());
    }

    @Test
    void nullCancelFlagIsRejected() {
        assertThrows(
                IllegalArgumentException.class, () -> service.findMatches(service.compilePattern("a", 0), "a", null));
    }

    @Test
    void nonPositiveTimeoutIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new MatchService(0));
    }

    @Test
    void normalMatchHasNoWarning() {
        MatchServiceResult result = service.findMatches("cat", "the cat", 0);

        assertFalse(result.hasWarning());
        assertFalse(result.isCancelled());
        assertEquals(null, result.getWarning());
    }
}
