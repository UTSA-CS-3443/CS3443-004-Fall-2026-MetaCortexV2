/* *************************************************
 *  Purpose: Tests the two-stage folder scan
 *           orchestration: ordering, pattern-only
 *           reruns, scan survival across pattern
 *           changes, dropping superseded runs, and
 *           finding every match in the viewed file.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.io.FileReadResult;
import com.regez.core.io.FileReader;
import com.regez.core.matching.MatchPositions;
import com.regez.core.matching.MatchService;
import com.regez.core.matching.MatchServiceResult;
import com.regez.core.scanning.FolderMatchResult;
import com.regez.core.scanning.FolderScanner;
import com.regez.core.scanning.ScanProgressListener;
import com.regez.core.scanning.ScanResult;
import com.regez.core.scanning.ScannedFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FolderScanCoordinatorTest {

    private static final long WAIT_SECONDS = 10;

    @TempDir
    Path tempDir;

    private FolderScanCoordinator coordinator;

    @AfterEach
    void tearDown() {
        if (coordinator != null) {
            coordinator.shutdown();
        }
    }

    /** Records callbacks as short event names, in the order they arrive. */
    private static final class Recorder implements FolderScanCoordinator.Listener {
        final BlockingQueue<String> events = new LinkedBlockingQueue<>();
        volatile ScanResult lastScan;
        volatile FolderMatchResult lastMatch;
        volatile Path lastScanFolder;
        volatile String failure;

        @Override
        public void onScanStarted(Path folder) {
            events.add("scanStarted");
        }

        @Override
        public void onScanProgress(int filesRead) {}

        @Override
        public void onScanFinished(Path folder, ScanResult result) {
            lastScan = result;
            lastScanFolder = folder;
            events.add("scanFinished");
        }

        @Override
        public void onMatchStarted() {
            events.add("matchStarted");
        }

        @Override
        public void onMatchProgress(int processed, int total) {}

        @Override
        public void onMatchFinished(FolderMatchResult result) {
            lastMatch = result;
            events.add("matchFinished");
        }

        @Override
        public void onFailure(String message) {
            failure = message;
            events.add("failure");
        }

        void await(String event) throws InterruptedException {
            while (true) {
                String next = events.poll(WAIT_SECONDS, TimeUnit.SECONDS);
                assertNotNull(next, "timed out waiting for " + event);
                if (next.equals(event)) {
                    return;
                }
            }
        }
    }

    /** A FileReader that holds one named file until the test releases it. */
    private static final class GatedReader extends FileReader {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        private final String gatedName;

        GatedReader(String gatedName) {
            this.gatedName = gatedName;
        }

        @Override
        public FileReadResult readFile(Path path) {
            if (path.getFileName().toString().equals(gatedName)) {
                entered.countDown();
                try {
                    release.await(WAIT_SECONDS, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return super.readFile(path);
        }
    }

    /** A scanner whose first match throws, to exercise the failure path. */
    private static final class FailsFirstMatchScanner extends FolderScanner {
        private final AtomicBoolean failed = new AtomicBoolean();

        FailsFirstMatchScanner(FileReader reader) {
            super(reader, new MatchService());
        }

        @Override
        public FolderMatchResult match(String regex, int flags, ScanProgressListener listener) {
            if (failed.compareAndSet(false, true)) {
                throw new IllegalStateException("boom");
            }
            return super.match(regex, flags, listener);
        }
    }

    private Recorder start(FileReader reader) {
        Recorder recorder = new Recorder();
        coordinator = new FolderScanCoordinator(
                new FolderScanner(reader, new MatchService()), reader, Runnable::run, recorder);
        return recorder;
    }

    private void write(String name, String content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    @Test
    void scanThenMatchAreDeliveredInOrder() throws Exception {
        write("a.txt", "cat dog");
        Recorder recorder = start(new FileReader());
        coordinator.setPattern("cat", 0);

        coordinator.scan(tempDir);

        assertEquals("scanStarted", recorder.events.poll(WAIT_SECONDS, TimeUnit.SECONDS));
        assertEquals("scanFinished", recorder.events.poll(WAIT_SECONDS, TimeUnit.SECONDS));
        assertEquals("matchStarted", recorder.events.poll(WAIT_SECONDS, TimeUnit.SECONDS));
        assertEquals("matchFinished", recorder.events.poll(WAIT_SECONDS, TimeUnit.SECONDS));
        assertEquals(1, recorder.lastScan.getFilesScanned());
        assertEquals(1, recorder.lastMatch.getTotalMatches());
    }

    @Test
    void patternSetBeforeAnyScanIsAppliedWhenTheScanFinishes() throws Exception {
        write("a.txt", "x1 x2");
        Recorder recorder = start(new FileReader());

        coordinator.setPattern("x\\d", 0);
        coordinator.scan(tempDir);
        recorder.await("matchFinished");

        assertEquals(2, recorder.lastMatch.getTotalMatches());
    }

    @Test
    void patternChangeAfterScanRerunsOnlyTheMatchStage() throws Exception {
        write("a.txt", "cat dog dog");
        Recorder recorder = start(new FileReader());
        coordinator.setPattern("cat", 0);
        coordinator.scan(tempDir);
        recorder.await("matchFinished");
        assertEquals(1, recorder.lastMatch.getTotalMatches());

        coordinator.setPattern("dog", 0);
        recorder.await("matchFinished");

        assertEquals(2, recorder.lastMatch.getTotalMatches());
        assertNull(recorder.events.poll(200, TimeUnit.MILLISECONDS), "no further events, in particular no new scan");
    }

    @Test
    void settingTheSamePatternAgainDoesNotRestartTheMatch() throws Exception {
        write("a.txt", "cat");
        Recorder recorder = start(new FileReader());
        coordinator.setPattern("cat", 0);
        coordinator.scan(tempDir);
        recorder.await("matchFinished");

        coordinator.setPattern("cat", 0);

        assertNull(recorder.events.poll(300, TimeUnit.MILLISECONDS), "an unchanged pattern must not rerun the match");
    }

    @Test
    void flagChangeRerunsTheMatchOnCachedContent() throws Exception {
        write("a.txt", "Cat");
        Recorder recorder = start(new FileReader());
        coordinator.setPattern("cat", 0);
        coordinator.scan(tempDir);
        recorder.await("matchFinished");
        assertEquals(0, recorder.lastMatch.getTotalMatches());

        // The file is gone from disk; only the cache can answer this match.
        Files.delete(tempDir.resolve("a.txt"));
        coordinator.setPattern("cat", Pattern.CASE_INSENSITIVE);
        recorder.await("matchFinished");

        assertEquals(1, recorder.lastMatch.getTotalMatches());
    }

    @Test
    void patternChangeDuringScanDoesNotCancelTheScan() throws Exception {
        write("a.txt", "cat");
        write("b.txt", "dog");
        GatedReader reader = new GatedReader("b.txt");
        Recorder recorder = start(reader);
        coordinator.setPattern("cat", 0);
        coordinator.scan(tempDir);
        assertTrue(reader.entered.await(WAIT_SECONDS, TimeUnit.SECONDS));

        coordinator.setPattern("dog", 0);
        reader.release.countDown();
        recorder.await("scanFinished");
        recorder.await("matchFinished");

        assertEquals(2, recorder.lastScan.getFilesScanned(), "the scan must finish in full");
        assertEquals(1, recorder.lastMatch.getTotalMatches());
        assertEquals(
                Path.of("b.txt"),
                recorder.lastMatch.getFileResults().stream()
                        .filter(r -> r.getMatchResult().getTotalCount() > 0)
                        .findFirst()
                        .orElseThrow()
                        .getRelativePath(),
                "the latest pattern must be the one that ran");
    }

    @Test
    void choosingAnotherFolderDropsTheSupersededScan() throws Exception {
        Path first = tempDir.resolve("first");
        Path second = tempDir.resolve("second");
        Files.createDirectories(first);
        Files.createDirectories(second);
        Files.writeString(first.resolve("slow.txt"), "old");
        Files.writeString(second.resolve("fast.txt"), "new");
        GatedReader reader = new GatedReader("slow.txt");
        Recorder recorder = start(reader);

        coordinator.scan(first);
        assertTrue(reader.entered.await(WAIT_SECONDS, TimeUnit.SECONDS));
        coordinator.scan(second);
        reader.release.countDown();
        recorder.await("scanFinished");

        assertEquals(second, recorder.lastScanFolder);
        recorder.await("matchFinished");
        assertNull(recorder.events.poll(300, TimeUnit.MILLISECONDS), "the first scan must never be reported");
        assertEquals(second, recorder.lastScanFolder);
    }

    @Test
    void rescanPicksUpNewFiles() throws Exception {
        write("a.txt", "one");
        Recorder recorder = start(new FileReader());
        coordinator.scan(tempDir);
        recorder.await("matchFinished");
        assertEquals(1, recorder.lastScan.getFilesScanned());

        write("b.txt", "two");
        coordinator.rescan();
        recorder.await("scanFinished");

        assertEquals(2, recorder.lastScan.getFilesScanned());
    }

    @Test
    void rescanBeforeAnyFolderDoesNothing() throws Exception {
        Recorder recorder = start(new FileReader());

        coordinator.rescan();

        assertNull(recorder.events.poll(200, TimeUnit.MILLISECONDS));
    }

    @Test
    void emptyPatternYieldsAnEmptyMatchResult() throws Exception {
        write("a.txt", "cat");
        Recorder recorder = start(new FileReader());

        coordinator.scan(tempDir);
        recorder.await("matchFinished");

        assertEquals(0, recorder.lastMatch.getTotalMatches());
    }

    @Test
    void readContentReturnsCachedText() throws Exception {
        write("sub/a.txt", "hello");
        Recorder recorder = start(new FileReader());
        coordinator.scan(tempDir);
        recorder.await("matchFinished");

        FolderScanCoordinator.FileContent content = coordinator.readContent(Path.of("sub/a.txt"));

        assertEquals("hello", content.text());
        assertNull(content.error());
    }

    @Test
    void readContentExplainsSkippedFilesAndFolders() throws Exception {
        Files.write(tempDir.resolve("blob.bin"), new byte[] {0, 1, 2, 0});
        write("sub/a.txt", "hello");
        Recorder recorder = start(new FileReader());
        coordinator.scan(tempDir);
        recorder.await("matchFinished");

        assertEquals(
                "Skipped: binary", coordinator.readContent(Path.of("blob.bin")).error());
        assertEquals(
                "Not a scanned file", coordinator.readContent(Path.of("sub")).error());
        assertEquals(
                "Not a scanned file",
                coordinator.readContent(Path.of("nope.txt")).error());
    }

    @Test
    void settingTheSamePatternAgainRetriesAFailedMatch() throws Exception {
        write("a.txt", "cat");
        Recorder recorder = new Recorder();
        FileReader reader = new FileReader();
        coordinator = new FolderScanCoordinator(new FailsFirstMatchScanner(reader), reader, Runnable::run, recorder);
        coordinator.setPattern("cat", 0);
        coordinator.scan(tempDir);
        recorder.await("failure");
        assertTrue(recorder.failure.contains("boom"));

        coordinator.setPattern("cat", 0);
        recorder.await("matchFinished");

        assertEquals(1, recorder.lastMatch.getTotalMatches());
    }

    @Test
    void readContentAsyncDeliversCachedAndSkippedAnswers() throws Exception {
        Files.write(tempDir.resolve("blob.bin"), new byte[] {0, 1, 2, 0});
        write("a.txt", "hello");
        Recorder recorder = start(new FileReader());
        coordinator.scan(tempDir);
        recorder.await("matchFinished");
        AtomicReference<FolderScanCoordinator.FileContent> cached = new AtomicReference<>();
        AtomicReference<FolderScanCoordinator.FileContent> skipped = new AtomicReference<>();

        coordinator.readContentAsync(Path.of("a.txt"), cached::set);
        coordinator.readContentAsync(Path.of("blob.bin"), skipped::set);

        assertEquals("hello", cached.get().text());
        assertEquals("Skipped: binary", skipped.get().error());
    }

    @Test
    void readContentAsyncAfterShutdownStillAnswers() throws Exception {
        FileReader reader = new FileReader();
        FolderScanner uncachedScanner = new FolderScanner(reader, new MatchService()) {
            @Override
            public ScanResult scan(Path folder, ScanProgressListener listener) {
                return new ScanResult(List.of(ScannedFile.file(Path.of("big.txt"), null)), false);
            }
        };
        Recorder recorder = new Recorder();
        coordinator = new FolderScanCoordinator(uncachedScanner, reader, Runnable::run, recorder);
        coordinator.scan(tempDir);
        recorder.await("scanFinished");
        coordinator.shutdown();
        AtomicReference<FolderScanCoordinator.FileContent> result = new AtomicReference<>();

        coordinator.readContentAsync(Path.of("big.txt"), result::set);

        assertEquals("File read unavailable", result.get().error());
    }

    @Test
    void fileContentRequiresExactlyOneField() {
        assertThrows(IllegalArgumentException.class, () -> new FolderScanCoordinator.FileContent(null, null));
        assertThrows(IllegalArgumentException.class, () -> new FolderScanCoordinator.FileContent("a", "b"));
    }

    @Test
    void constructorAndScanRejectNulls() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new FolderScanCoordinator(null, new FileReader(), Runnable::run, new Recorder()));
        coordinator = new FolderScanCoordinator(
                new FolderScanner(new FileReader(), new MatchService()),
                new FileReader(),
                Runnable::run,
                new Recorder());
        assertThrows(IllegalArgumentException.class, () -> coordinator.scan(null));
    }

    @Test
    void readContentBeforeAnyScanIsAnError() {
        start(new FileReader());

        assertEquals(
                "Not a scanned file", coordinator.readContent(Path.of("a.txt")).error());
    }

    /** A MatchService whose first findMatches call waits until the test releases it. */
    private static final class GatedMatchService extends MatchService {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicInteger calls = new AtomicInteger();
        private final AtomicBoolean gated = new AtomicBoolean();

        @Override
        public MatchServiceResult findMatches(
                String regex, String text, int flags, AtomicBoolean cancelFlag, boolean recordAllPositions) {
            calls.incrementAndGet();
            if (gated.compareAndSet(false, true)) {
                entered.countDown();
                try {
                    release.await(WAIT_SECONDS, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return super.findMatches(regex, text, flags, cancelFlag, recordAllPositions);
        }
    }

    /** Scan a one-file folder with a pattern and wait for its match, using matchService for the file view. */
    private Recorder startMatched(MatchService matchService, String pattern) throws Exception {
        write("a.txt", "a");
        Recorder recorder = new Recorder();
        FileReader reader = new FileReader();
        coordinator = new FolderScanCoordinator(
                new FolderScanner(reader, new MatchService()), reader, matchService, Runnable::run, recorder);
        coordinator.setPattern(pattern, 0);
        coordinator.scan(tempDir);
        recorder.await("matchFinished");
        return recorder;
    }

    /** Assert that positions were delivered and hold no matches. */
    private static void assertNoPositions(MatchPositions positions) {
        assertNotNull(positions, "a result must be delivered");
        assertEquals(0, positions.size());
    }

    @Test
    void fileMatchRecordsEveryPositionPastTheListCap() throws Exception {
        startMatched(new MatchService(), "a");
        int count = MatchServiceResult.getMaxStoredMatches() + 50;
        BlockingQueue<MatchPositions> results = new LinkedBlockingQueue<>();

        coordinator.matchFileAsync("a".repeat(count), results::add);

        MatchPositions positions = results.poll(WAIT_SECONDS, TimeUnit.SECONDS);
        assertNotNull(positions);
        assertEquals(count, positions.size());
        assertEquals(count - 1, positions.getStart(count - 1));
    }

    @Test
    void fileMatchWithEmptyPatternHasNoPositions() throws Exception {
        startMatched(new MatchService(), "");
        BlockingQueue<MatchPositions> results = new LinkedBlockingQueue<>();

        coordinator.matchFileAsync("aaa", results::add);

        assertNoPositions(results.poll(WAIT_SECONDS, TimeUnit.SECONDS));
    }

    @Test
    void fileMatchWithInvalidPatternHasNoPositions() throws Exception {
        startMatched(new MatchService(), "(");
        BlockingQueue<MatchPositions> results = new LinkedBlockingQueue<>();

        coordinator.matchFileAsync("(((", results::add);

        assertNoPositions(results.poll(WAIT_SECONDS, TimeUnit.SECONDS));
    }

    @Test
    void fileMatchAfterFailedFolderMatchHasNoPositions() throws Exception {
        write("a.txt", "aaa");
        Recorder recorder = new Recorder();
        coordinator = new FolderScanCoordinator(
                new FailsFirstMatchScanner(new FileReader()), new FileReader(), Runnable::run, recorder);
        coordinator.setPattern("a", 0);
        coordinator.scan(tempDir);
        recorder.await("failure");
        BlockingQueue<MatchPositions> results = new LinkedBlockingQueue<>();

        coordinator.matchFileAsync("aaa", results::add);

        assertNoPositions(results.poll(WAIT_SECONDS, TimeUnit.SECONDS));
    }

    @Test
    void fileMatchForAnOldPatternIsDropped() throws Exception {
        GatedMatchService matchService = new GatedMatchService();
        Recorder recorder = startMatched(matchService, "a");
        BlockingQueue<MatchPositions> results = new LinkedBlockingQueue<>();
        coordinator.matchFileAsync("aaa", results::add);
        assertTrue(matchService.entered.await(WAIT_SECONDS, TimeUnit.SECONDS));

        coordinator.setPattern("b", 0);
        recorder.await("matchFinished");
        matchService.release.countDown();

        assertNull(results.poll(300, TimeUnit.MILLISECONDS), "a result for the old pattern must not be delivered");
    }

    @Test
    void newerFileMatchReplacesAnOlderOne() throws Exception {
        GatedMatchService matchService = new GatedMatchService();
        startMatched(matchService, "a");
        BlockingQueue<MatchPositions> results = new LinkedBlockingQueue<>();
        coordinator.matchFileAsync("aaaa", results::add);
        assertTrue(matchService.entered.await(WAIT_SECONDS, TimeUnit.SECONDS));

        coordinator.matchFileAsync("aa", results::add);
        matchService.release.countDown();

        MatchPositions newer = results.poll(WAIT_SECONDS, TimeUnit.SECONDS);
        assertNotNull(newer);
        assertEquals(2, newer.size());
        assertNull(results.poll(300, TimeUnit.MILLISECONDS), "the older request must not be delivered");
    }

    @Test
    void fileMatchRejectsNulls() {
        start(new FileReader());

        assertThrows(IllegalArgumentException.class, () -> coordinator.matchFileAsync(null, positions -> {}));
        assertThrows(IllegalArgumentException.class, () -> coordinator.matchFileAsync("a", null));
    }

    @Test
    void fileMatchThatRunsOutOfPositionRoomHasNoPositions() throws Exception {
        MatchService outOfRoom = new MatchService() {
            @Override
            public MatchServiceResult findMatches(
                    String regex, String text, int flags, AtomicBoolean cancelFlag, boolean recordAllPositions) {
                throw new OutOfMemoryError("Too many matches to record their positions");
            }
        };
        startMatched(outOfRoom, "a");
        BlockingQueue<MatchPositions> results = new LinkedBlockingQueue<>();

        coordinator.matchFileAsync("aaa", results::add);

        assertNoPositions(results.poll(WAIT_SECONDS, TimeUnit.SECONDS));
    }

    @Test
    void choosingAnotherFileDropsTheRunningFileMatch() throws Exception {
        GatedMatchService matchService = new GatedMatchService();
        startMatched(matchService, "a");
        BlockingQueue<MatchPositions> results = new LinkedBlockingQueue<>();
        coordinator.matchFileAsync("aaa", results::add);
        assertTrue(matchService.entered.await(WAIT_SECONDS, TimeUnit.SECONDS));

        coordinator.cancelFileMatch();
        matchService.release.countDown();

        assertNull(
                results.poll(300, TimeUnit.MILLISECONDS), "a match for a file no longer chosen must not be delivered");
    }

    @Test
    void fileMatchAfterShutdownStillAnswers() throws Exception {
        startMatched(new MatchService(), "a");
        coordinator.shutdown();
        BlockingQueue<MatchPositions> results = new LinkedBlockingQueue<>();

        coordinator.matchFileAsync("aaa", results::add);

        assertNoPositions(results.poll(WAIT_SECONDS, TimeUnit.SECONDS));
    }

    @Test
    void uncachedReadDoesNotWaitForTheFileMatch() throws Exception {
        write("big.txt", "a");
        FileReader reader = new FileReader();
        FolderScanner uncachedScanner = new FolderScanner(reader, new MatchService()) {
            @Override
            public ScanResult scan(Path folder, ScanProgressListener listener) {
                // Report the file as uncached, so showing it needs a disk read.
                super.scan(folder, listener);
                return new ScanResult(List.of(ScannedFile.file(Path.of("big.txt"), null)), false);
            }
        };
        GatedMatchService matchService = new GatedMatchService();
        Recorder recorder = new Recorder();
        coordinator = new FolderScanCoordinator(uncachedScanner, reader, matchService, Runnable::run, recorder);
        coordinator.setPattern("a", 0);
        coordinator.scan(tempDir);
        recorder.await("matchFinished");
        coordinator.matchFileAsync("aaa", positions -> {});
        assertTrue(matchService.entered.await(WAIT_SECONDS, TimeUnit.SECONDS));
        BlockingQueue<FolderScanCoordinator.FileContent> reads = new LinkedBlockingQueue<>();

        coordinator.readContentAsync(Path.of("big.txt"), reads::add);

        // Shorter than the gate's own timeout, so a read queued behind the match fails here.
        FolderScanCoordinator.FileContent content = reads.poll(WAIT_SECONDS / 2, TimeUnit.SECONDS);
        matchService.release.countDown();
        assertNotNull(content, "the read must not wait for the file match");
        assertEquals("a", content.text());
    }

    @Test
    void fileMatchCancelledWhileQueuedNeverRuns() throws Exception {
        GatedMatchService matchService = new GatedMatchService();
        startMatched(matchService, "a");
        BlockingQueue<MatchPositions> results = new LinkedBlockingQueue<>();
        coordinator.matchFileAsync("a", results::add);
        assertTrue(matchService.entered.await(WAIT_SECONDS, TimeUnit.SECONDS));

        coordinator.matchFileAsync("aa", results::add);
        coordinator.matchFileAsync("aaa", results::add);
        matchService.release.countDown();

        MatchPositions newest = results.poll(WAIT_SECONDS, TimeUnit.SECONDS);
        assertNotNull(newest);
        assertEquals(3, newest.size());
        assertEquals(2, matchService.calls.get(), "the superseded queued match must be skipped");
    }
}
