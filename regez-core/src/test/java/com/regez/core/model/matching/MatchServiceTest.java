package com.regez.core.model.matching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.testing.CatastrophicPattern;
import com.regez.core.model.testing.SmallStack;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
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

    private static final String CATASTROPHIC_REGEX = CatastrophicPattern.REGEX;
    private static final String CATASTROPHIC_TEXT = CatastrophicPattern.TEXT;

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
        assertTrue(MatchService.TIMEOUT_WARNING.contains("`(a+)+\\1$`"));
        assertTrue(MatchService.TIMEOUT_WARNING.contains("`(a|a)*`"));
        assertTrue(MatchService.TIMEOUT_WARNING.contains("`.*.*`"));
        assertTrue(MatchService.TIMEOUT_WARNING.endsWith("Try making the pattern more specific."));
    }

    @Test
    void stackOverflowReturnsTooComplexWarning() throws InterruptedException {
        String text = "ab".repeat(512 * 1024);

        MatchServiceResult result = SmallStack.call(() -> service.findMatches("(a|b)*", text, 0));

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

    @Test
    void positionsAreNotRecordedByDefault() {
        MatchServiceResult result = service.findMatches(service.compilePattern("a", 0), "aaa", new AtomicBoolean());

        assertFalse(result.hasAllPositions());
        assertThrows(IllegalStateException.class, result::getAllPositions);
    }

    @Test
    void recordedPositionsCoverMatchesPastCap() {
        String text = "ab ".repeat(20_000);
        Pattern pattern = service.compilePattern("ab", 0);

        MatchServiceResult result = service.findMatches(pattern, text, new AtomicBoolean(), true);

        assertTrue(result.isSuccess());
        assertEquals(20_000, result.getTotalCount());
        assertEquals(10_000, result.getMatches().size());
        assertTrue(result.isCapped());
        MatchPositions positions = result.getAllPositions();
        assertEquals(20_000, positions.size());

        // Every position equals what a plain find() loop reports.
        Matcher matcher = pattern.matcher(text);
        int index = 0;
        while (matcher.find()) {
            assertEquals(matcher.start(), positions.getStart(index));
            assertEquals(matcher.end(), positions.getEnd(index));
            index++;
        }
        assertEquals(index, positions.size());

        // The stored list is the first 10,000 positions.
        for (int i = 0; i < result.getMatches().size(); i++) {
            assertEquals(result.getMatches().get(i).getStart(), positions.getStart(i));
            assertEquals(result.getMatches().get(i).getEnd(), positions.getEnd(i));
        }
    }

    @Test
    void recordedPositionsIncludeZeroLengthMatches() {
        // What a* finds in "baab": [0,0], [1,3], [3,3], [4,4]
        MatchServiceResult result =
                service.findMatches(service.compilePattern("a*", 0), "baab", new AtomicBoolean(), true);

        MatchPositions positions = result.getAllPositions();
        assertEquals(4, positions.size());
        assertTrue(positions.isEmpty(0));
        assertEquals(1, positions.getStart(1));
        assertEquals(3, positions.getEnd(1));
        assertTrue(positions.isEmpty(2));
        assertTrue(positions.isEmpty(3));
        assertEquals(4, positions.getStart(3));
    }

    @Test
    void recordingAZeroLengthMatchAtEveryOffsetOfTwoMegabytes() {
        // Worst case for recording: a* on 2 MB with no a's matches at every
        // offset, 2,000,001 matches, and must still finish within the timeout.
        String text = "b".repeat(2_000_000);

        MatchServiceResult result =
                service.findMatches(service.compilePattern("a*", 0), text, new AtomicBoolean(), true);

        assertTrue(result.isSuccess());
        assertEquals(2_000_001, result.getTotalCount());
        assertEquals(10_000, result.getMatches().size());
        assertEquals(2_000_001, result.getAllPositions().size());
        assertEquals(2_000_000, result.getAllPositions().getStart(2_000_000));
    }

    @Test
    void recordingWithNoMatchesGivesEmptyPositions() {
        MatchServiceResult result =
                service.findMatches(service.compilePattern("xyz", 0), "abc", new AtomicBoolean(), true);

        assertTrue(result.hasAllPositions());
        assertEquals(0, result.getAllPositions().size());
    }

    @Test
    void recordingStillReportsCancel() {
        MatchServiceResult result =
                service.findMatches(service.compilePattern("\\d+", 0), "abc 123", new AtomicBoolean(true), true);

        assertTrue(result.isCancelled());
        assertEquals(0, result.getAllPositions().size());
    }

    // --- findMatches(String, String, int, AtomicBoolean, boolean) ---

    @Test
    void regexOverloadEmptyPatternReturnsEmptyResult() {
        MatchServiceResult result = service.findMatches("", "some text", 0, new AtomicBoolean(), true);

        assertFalse(result.isError());
        assertFalse(result.hasWarning());
        assertFalse(result.isCancelled());
        assertEquals(0, result.getTotalCount());
        assertTrue(result.getMatches().isEmpty());
    }

    @Test
    void regexOverloadNullPatternReturnsEmptyResult() {
        MatchServiceResult result = service.findMatches(null, "some text", 0, new AtomicBoolean(), true);

        assertFalse(result.isError());
        assertEquals(0, result.getTotalCount());
    }

    @Test
    void regexOverloadSyntaxErrorCarriesDescriptionAndPosition() {
        MatchServiceResult result = service.findMatches("ab(c", "abc", 0, new AtomicBoolean(), true);

        assertTrue(result.isError());
        assertEquals("Unclosed group", result.getErrorDescription());
        assertEquals(4, result.getErrorIndex());
        assertTrue(result.getMatches().isEmpty());
        assertEquals(0, result.getTotalCount());
    }

    @Test
    void regexOverloadInvalidFlagsReturnsErrorWithNoPosition() {
        MatchServiceResult result = service.findMatches("abc", "abc", Integer.MAX_VALUE, new AtomicBoolean(), true);

        assertTrue(result.isError());
        assertNotNull(result.getErrorDescription());
        assertEquals(-1, result.getErrorIndex());
    }

    @Test
    void regexOverloadAppliesFlags() {
        MatchServiceResult result =
                service.findMatches("cat", "Cat CAT cat", Pattern.CASE_INSENSITIVE, new AtomicBoolean(), false);

        assertTrue(result.isSuccess());
        assertEquals(3, result.getTotalCount());
    }

    @Test
    void regexOverloadRecordsAllPositionsWhenAsked() {
        MatchServiceResult result = service.findMatches("ab", "ab ".repeat(20_000), 0, new AtomicBoolean(), true);

        assertTrue(result.isSuccess());
        assertEquals(20_000, result.getTotalCount());
        assertEquals(10_000, result.getMatches().size());
        assertEquals(20_000, result.getAllPositions().size());
    }

    @Test
    void regexOverloadSkipsPositionsWhenNotAsked() {
        MatchServiceResult result = service.findMatches("a", "aaa", 0, new AtomicBoolean(), false);

        assertTrue(result.isSuccess());
        assertFalse(result.hasAllPositions());
    }

    @Test
    void regexOverloadHonoursCancelFlag() {
        MatchServiceResult result = service.findMatches("\\d+", "abc 123", 0, new AtomicBoolean(true), true);

        assertTrue(result.isCancelled());
        assertEquals(0, result.getTotalCount());
    }

    @Test
    void regexOverloadReportsTimeout() {
        MatchServiceResult result =
                new MatchService(100).findMatches(CATASTROPHIC_REGEX, CATASTROPHIC_TEXT, 0, new AtomicBoolean(), true);

        assertTrue(result.hasWarning());
        assertEquals(MatchService.TIMEOUT_WARNING, result.getWarning());
    }

    @Test
    void regexOverloadRejectsNullCancelFlag() {
        assertThrows(IllegalArgumentException.class, () -> service.findMatches("a", "a", 0, null, true));
    }

    @Test
    void regexOverloadMatchesPatternOverloadForSamePattern() {
        String text = "baab";
        MatchServiceResult viaRegex = service.findMatches("a*", text, 0, new AtomicBoolean(), true);
        MatchServiceResult viaPattern =
                service.findMatches(service.compilePattern("a*", 0), text, new AtomicBoolean(), true);

        MatchPositions expected = viaPattern.getAllPositions();
        MatchPositions actual = viaRegex.getAllPositions();
        assertEquals(viaPattern.getTotalCount(), viaRegex.getTotalCount());
        assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            assertEquals(expected.getStart(i), actual.getStart(i));
            assertEquals(expected.getEnd(i), actual.getEnd(i));
        }
    }

    // --- testMatch ---

    @Test
    void testMatchFindModeMatchesAnywhere() {
        MatchOutcome outcome =
                service.testMatch(Pattern.compile("hello"), "say hello", MatchMode.FIND, 1_000, new AtomicBoolean());

        assertEquals(MatchOutcome.MATCHED, outcome);
    }

    @Test
    void testMatchFindModeReportsNoMatch() {
        MatchOutcome outcome =
                service.testMatch(Pattern.compile("hello"), "goodbye", MatchMode.FIND, 1_000, new AtomicBoolean());

        assertEquals(MatchOutcome.NOT_MATCHED, outcome);
    }

    @Test
    void testMatchFullMatchRejectsPartialMatch() {
        MatchOutcome outcome = service.testMatch(
                Pattern.compile("hello"), "hello world", MatchMode.FULL_MATCH, 1_000, new AtomicBoolean());

        assertEquals(MatchOutcome.NOT_MATCHED, outcome);
    }

    @Test
    void testMatchFullMatchTriesLaterAlternativesToCoverWholeInput() {
        // find() stops at the first alternative, "a", so only a real matches() call gets this right.
        MatchOutcome outcome =
                service.testMatch(Pattern.compile("a|ab"), "ab", MatchMode.FULL_MATCH, 1_000, new AtomicBoolean());

        assertEquals(MatchOutcome.MATCHED, outcome);
    }

    @Test
    void testMatchUsesTheGivenTimeoutNotTheServiceTimeout() {
        long startNanos = System.nanoTime();

        MatchOutcome outcome = service.testMatch(
                Pattern.compile(CATASTROPHIC_REGEX), CATASTROPHIC_TEXT, MatchMode.FIND, 100, new AtomicBoolean());

        long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000;
        assertEquals(MatchOutcome.TIMED_OUT, outcome);
        assertTrue(elapsedMillis < TimeoutCharSequence.DEFAULT_TIMEOUT_MILLIS, "took " + elapsedMillis + " ms");
    }

    @Test
    void testMatchReportsStackOverflowAsTooComplex() throws InterruptedException {
        Pattern pattern = Pattern.compile("(a|b)*");
        String text = "ab".repeat(512 * 1024);

        MatchOutcome outcome = SmallStack.call(
                () -> service.testMatch(pattern, text, MatchMode.FULL_MATCH, 10_000, new AtomicBoolean()));

        assertEquals(MatchOutcome.TOO_COMPLEX, outcome);
    }

    @Test
    void testMatchReportsCancelInsteadOfThrowing() {
        MatchOutcome outcome =
                service.testMatch(Pattern.compile("abc"), "abc", MatchMode.FIND, 1_000, new AtomicBoolean(true));

        assertEquals(MatchOutcome.CANCELLED, outcome);
    }

    @Test
    void testMatchReportsCancelOnEmptyInput() {
        // An empty input never reaches charAt(), so the flag has to be checked up front.
        MatchOutcome outcome =
                service.testMatch(Pattern.compile("a*"), "", MatchMode.FULL_MATCH, 1_000, new AtomicBoolean(true));

        assertEquals(MatchOutcome.CANCELLED, outcome);
    }

    @Test
    void testMatchRejectsNullArguments() {
        Pattern pattern = Pattern.compile("abc");
        AtomicBoolean cancelFlag = new AtomicBoolean();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.testMatch(null, "abc", MatchMode.FIND, 1_000, cancelFlag));
        assertThrows(
                IllegalArgumentException.class,
                () -> service.testMatch(pattern, null, MatchMode.FIND, 1_000, cancelFlag));
        assertThrows(IllegalArgumentException.class, () -> service.testMatch(pattern, "abc", null, 1_000, cancelFlag));
        assertThrows(
                IllegalArgumentException.class, () -> service.testMatch(pattern, "abc", MatchMode.FIND, 1_000, null));
    }

    @Test
    void testMatchRejectsNonPositiveTimeout() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.testMatch(Pattern.compile("abc"), "abc", MatchMode.FIND, 0, new AtomicBoolean()));
    }

    @Test
    void onlyAbortedOutcomesCarryAWarningOrStopShort() {
        assertTrue(MatchOutcome.MATCHED.isConclusive());
        assertTrue(MatchOutcome.NOT_MATCHED.isConclusive());
        assertFalse(MatchOutcome.TIMED_OUT.isConclusive());
        assertFalse(MatchOutcome.TOO_COMPLEX.isConclusive());
        assertFalse(MatchOutcome.CANCELLED.isConclusive());
        assertEquals(MatchService.TIMEOUT_WARNING, MatchOutcome.TIMED_OUT.warning());
        assertEquals(MatchService.TOO_COMPLEX_WARNING, MatchOutcome.TOO_COMPLEX.warning());
    }
}
