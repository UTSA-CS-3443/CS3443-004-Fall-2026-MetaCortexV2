/* *************************************************
 *  Purpose: Runs the two-stage folder scan off the
 *           UI thread. A new folder restarts both
 *           stages; a pattern or flag change cancels
 *           only the match stage and reruns it on
 *           the cached content. Also finds every
 *           match in the file being viewed.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import com.regez.core.io.FileReadResult;
import com.regez.core.io.FileReader;
import com.regez.core.matching.MatchPositions;
import com.regez.core.matching.MatchService;
import com.regez.core.matching.MatchServiceResult;
import com.regez.core.scanning.FolderMatchResult;
import com.regez.core.scanning.FolderScanner;
import com.regez.core.scanning.ScanResult;
import com.regez.core.scanning.ScannedFile;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Owns a FolderScanner and serialises its work on one background thread.
 * FolderScanner shares a single cancel flag and mutable scan state, so
 * two stages must never overlap; the single worker guarantees that, and
 * generation counters make sure results from a superseded run are
 * dropped instead of delivered.
 *
 * <p>All listener callbacks are delivered through the {@code uiExecutor}
 * (the FX thread in the app, a direct executor in tests).
 */
public class FolderScanCoordinator {

    private static final long PROGRESS_INTERVAL_NANOS = 50_000_000L;

    private static final Logger LOGGER = System.getLogger(FolderScanCoordinator.class.getName());

    /** Receives results on the UI executor. */
    public interface Listener {

        /** A scan began; progress is indeterminate until it ends. */
        void onScanStarted(Path folder);

        /** @param filesRead files read so far */
        void onScanProgress(int filesRead);

        void onScanFinished(Path folder, ScanResult result);

        void onMatchStarted();

        void onMatchProgress(int processed, int total);

        void onMatchFinished(FolderMatchResult result);

        /** A stage threw unexpectedly; the message is safe to show. */
        void onFailure(String message);
    }

    /** Content of one file for the read-only view; exactly one field is non-null. */
    public record FileContent(String text, String error) {

        public FileContent {
            if ((text == null) == (error == null)) {
                throw new IllegalArgumentException("Exactly one of text and error must be non-null");
            }
        }
    }

    private enum Stage {
        IDLE,
        SCANNING,
        MATCHING
    }

    private final FolderScanner scanner;
    private final FileReader fileReader;
    private final MatchService matchService;
    private final ExecutorService worker;
    private final ExecutorService fileReadWorker;
    private final ExecutorService fileMatchWorker;
    private final Executor uiExecutor;
    private final Listener listener;
    private final Object lock = new Object();

    // Everything below is guarded by lock.
    private Stage stage = Stage.IDLE;
    private long scanGeneration;
    private long matchGeneration;
    private Path folder;
    private boolean scanReady;
    private boolean matchFailed;
    private String regex = "";
    private int flags;
    private Map<Path, ScannedFile> filesByPath = Map.of();

    /** Cancels the file-view match in flight, if any; replaced by each new one. */
    private AtomicBoolean fileMatchCancel = new AtomicBoolean();

    /**
     * Create a coordinator that matches the viewed file with a default
     * MatchService.
     *
     * @param scanner    scanner that owns the content cache
     * @param fileReader reader used when a file's content was not cached
     * @param uiExecutor runs listener callbacks (e.g. Platform::runLater)
     * @param listener   result callbacks
     * @throws IllegalArgumentException if any argument is null
     */
    public FolderScanCoordinator(FolderScanner scanner, FileReader fileReader, Executor uiExecutor, Listener listener) {
        this(scanner, fileReader, new MatchService(), uiExecutor, listener);
    }

    /**
     * Create a coordinator that matches the viewed file with the given
     * MatchService.
     *
     * @param scanner      scanner that owns the content cache
     * @param fileReader   reader used when a file's content was not cached
     * @param matchService finds every match in the viewed file
     * @param uiExecutor   runs listener callbacks (e.g. Platform::runLater)
     * @param listener     result callbacks
     * @throws IllegalArgumentException if any argument is null
     */
    public FolderScanCoordinator(
            FolderScanner scanner,
            FileReader fileReader,
            MatchService matchService,
            Executor uiExecutor,
            Listener listener) {
        if (Stream.of(scanner, fileReader, matchService, uiExecutor, listener).anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Arguments must not be null");
        }
        this.scanner = scanner;
        this.fileReader = fileReader;
        this.matchService = matchService;
        this.uiExecutor = uiExecutor;
        this.listener = listener;
        this.worker = newDaemonWorker("regez-folder-scan");
        // Separate from the scan worker so clicking a file never queues behind a scan
        // or folder match.
        this.fileReadWorker = newDaemonWorker("regez-folder-file-read");
        // Separate from the read worker because a cancel lands only when the match
        // next reads a character, which some zero-length patterns never do.
        this.fileMatchWorker = newDaemonWorker("regez-folder-file-match");
    }

    /**
     * Create a single-thread executor that does not keep the app running.
     *
     * @param threadName name of its thread
     * @return the executor
     */
    private static ExecutorService newDaemonWorker(String threadName) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, threadName);
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Scan a folder, replacing any scan or match in flight, then match
     * the current pattern against it.
     *
     * @param newFolder the folder to read
     * @throws IllegalArgumentException if newFolder is null
     */
    public void scan(Path newFolder) {
        if (newFolder == null) {
            throw new IllegalArgumentException("Folder must not be null");
        }
        long generation;
        synchronized (lock) {
            if (stage != Stage.IDLE) {
                scanner.cancel();
            }
            scanGeneration++;
            matchGeneration++;
            fileMatchCancel.set(true);
            generation = scanGeneration;
            folder = newFolder;
            scanReady = false;
            matchFailed = false;
            filesByPath = Map.of();
            stage = Stage.SCANNING;
        }
        ui(() -> listener.onScanStarted(newFolder));
        submit(() -> runScan(newFolder, generation));
    }

    /** Reread the current folder from disk. Does nothing if no folder is chosen. */
    public void rescan() {
        Path current;
        synchronized (lock) {
            current = folder;
        }
        if (current != null) {
            scan(current);
        }
    }

    /**
     * Set the pattern. If a scan is running the match waits for it; if a
     * match is running it is cancelled and restarted. A scan is never
     * cancelled by a pattern change.
     *
     * @param newRegex the pattern (null is treated as empty); setting the
     *                 pattern already in effect does nothing
     * @param newFlags Pattern flag bitmask
     */
    public void setPattern(String newRegex, int newFlags) {
        synchronized (lock) {
            String normalized = newRegex == null ? "" : newRegex;
            if (normalized.equals(regex) && newFlags == flags && !matchFailed) {
                // The match for this pattern is already queued, running, or done.
                // A failed match is the exception: asking again retries it.
                return;
            }
            regex = normalized;
            flags = newFlags;
            if (!scanReady) {
                return;
            }
            if (stage == Stage.MATCHING) {
                scanner.cancel();
            }
            startMatchLocked();
        }
    }

    /**
     * Fetch a file's text for the read-only view, blocking on disk if the
     * file was not cached. Prefer {@link #readContentAsync} on the UI thread.
     *
     * @param relativePath path relative to the chosen folder
     * @return the text, or an error message
     */
    public FileContent readContent(Path relativePath) {
        ScannedFile entry;
        Path root;
        synchronized (lock) {
            entry = filesByPath.get(relativePath);
            root = folder;
        }
        FileContent known = contentWithoutDisk(entry);
        return known != null ? known : readFromDisk(root, relativePath);
    }

    /**
     * Like {@link #readContent}, but a disk read (files past the cache cap)
     * happens off the calling thread. The result is delivered through the
     * UI executor; cached, skipped, and unknown files are answered at once.
     *
     * @param relativePath path relative to the chosen folder
     * @param onResult     receives the text or an error message
     */
    public void readContentAsync(Path relativePath, Consumer<FileContent> onResult) {
        ScannedFile entry;
        Path root;
        synchronized (lock) {
            entry = filesByPath.get(relativePath);
            root = folder;
        }
        FileContent known = contentWithoutDisk(entry);
        if (known != null) {
            ui(() -> onResult.accept(known));
            return;
        }
        try {
            fileReadWorker.submit(() -> {
                FileContent content = readFromDisk(root, relativePath);
                ui(() -> onResult.accept(content));
            });
        } catch (RejectedExecutionException e) {
            // shutdown() can race a click that already fired; answer so the caller is never left waiting.
            ui(() -> onResult.accept(new FileContent(null, "File read unavailable")));
        }
    }

    /** The answer for entries that need no disk read, or null if the file must be read. */
    private static FileContent contentWithoutDisk(ScannedFile entry) {
        if (entry == null || entry.isDirectory()) {
            return new FileContent(null, "Not a scanned file");
        }
        if (entry.isSkipped()) {
            return new FileContent(null, "Skipped: " + entry.getSkipReason().getDisplayText());
        }
        if (entry.getContent() != null) {
            return new FileContent(entry.getContent(), null);
        }
        return null;
    }

    private FileContent readFromDisk(Path root, Path relativePath) {
        try {
            FileReadResult result = fileReader.readFile(root.resolve(relativePath));
            if (result.isError()) {
                return new FileContent(null, result.getErrorMessage());
            }
            return new FileContent(result.getContent(), null);
        } catch (RuntimeException e) {
            // Surface it in the view rather than lose it on the read worker.
            return new FileContent(null, "Could not read file: " + e);
        }
    }

    /**
     * Find every match of the current pattern in one file's text, for
     * highlighting the file view (WS-21). The folder match stores only the
     * first 10,000 positions per file; this records all of them, but for
     * the viewed file only. Runs on the file-match worker and cancels the
     * previous request. The result is delivered through the UI executor,
     * and dropped if a newer request, pattern, scan, or failed folder match
     * replaced it. An empty pattern, a failed folder match, a pattern that
     * errors, times out, or is too complex for this text, or a closed
     * worker all give no positions.
     *
     * @param text     the file's text as read
     * @param onResult receives every match position in the text
     * @throws IllegalArgumentException if either argument is null
     */
    public void matchFileAsync(String text, Consumer<MatchPositions> onResult) {
        if (text == null || onResult == null) {
            throw new IllegalArgumentException("Text and callback must not be null");
        }
        AtomicBoolean cancel = new AtomicBoolean();
        String matchRegex;
        int matchFlags;
        long generation;
        synchronized (lock) {
            fileMatchCancel.set(true);
            fileMatchCancel = cancel;
            matchRegex = matchFailed ? "" : regex;
            matchFlags = flags;
            generation = matchGeneration;
        }
        if (matchRegex.isEmpty()) {
            ui(() -> onResult.accept(MatchPositions.empty()));
            return;
        }
        try {
            fileMatchWorker.execute(() -> {
                // A request replaced while queued is skipped: its result would be
                // dropped, and its cancel flag might never be checked once running.
                if (!cancel.get()) {
                    MatchPositions positions = findAllPositions(matchRegex, matchFlags, text, cancel);
                    deliverFileMatch(positions, cancel, generation, onResult);
                }
            });
        } catch (RejectedExecutionException e) {
            // shutdown() can race a pattern change; answer so the view never keeps the old pattern's highlights.
            ui(() -> onResult.accept(MatchPositions.empty()));
        }
    }

    /**
     * Stop the viewed file's match, for when another file is chosen: its
     * result would be dropped anyway, and the next file's match waits for
     * the same worker.
     */
    public void cancelFileMatch() {
        synchronized (lock) {
            fileMatchCancel.set(true);
        }
    }

    /**
     * Hand a viewed-file match result to the UI executor, which delivers it
     * only if no newer request, pattern, or scan replaced it meanwhile.
     *
     * @param positions  the positions found
     * @param cancel     the request's cancel flag
     * @param generation the match generation the request was made in
     * @param onResult   receives the positions
     */
    private void deliverFileMatch(
            MatchPositions positions, AtomicBoolean cancel, long generation, Consumer<MatchPositions> onResult) {
        ui(() -> {
            if (!cancel.get() && isCurrentMatch(generation)) {
                onResult.accept(positions);
            }
        });
    }

    /**
     * Find every match position in one file's text. A pattern that errors,
     * times out, is too complex, is cancelled, or has too many matches to
     * record gives no positions, and anything but a cancel is logged.
     *
     * @param matchRegex the pattern
     * @param matchFlags Pattern flag bitmask
     * @param text       the file's text as read
     * @param cancel     stops the match when set
     * @return every match position in text, or none if the match failed
     */
    private MatchPositions findAllPositions(String matchRegex, int matchFlags, String text, AtomicBoolean cancel) {
        MatchServiceResult result;
        try {
            result = matchService.findMatches(matchRegex, text, matchFlags, cancel, true);
        } catch (RuntimeException | OutOfMemoryError e) {
            // MatchService throws OutOfMemoryError itself when there are too many
            // positions to record. Highlights are a view aid, so show none.
            LOGGER.log(Level.WARNING, "Could not find matches in the viewed file", e);
            return MatchPositions.empty();
        }
        if (result.isSuccess() && result.hasAllPositions()) {
            return result.getAllPositions();
        }
        if (!result.isCancelled()) {
            String reason = result.hasWarning() ? result.getWarning() : result.getErrorDescription();
            LOGGER.log(Level.WARNING, "No highlights for the viewed file: {0}", reason);
        }
        return MatchPositions.empty();
    }

    /** Stop the workers. Pending results are dropped. */
    public void shutdown() {
        synchronized (lock) {
            scanGeneration++;
            matchGeneration++;
            scanner.cancel();
            fileMatchCancel.set(true);
        }
        worker.shutdownNow();
        fileReadWorker.shutdownNow();
        fileMatchWorker.shutdownNow();
    }

    private void runScan(Path scanFolder, long generation) {
        if (!isCurrentScan(generation)) {
            return;
        }
        try {
            long[] lastPost = {0};
            ScanResult result = scanner.scan(scanFolder, (done, total) -> {
                if (throttled(lastPost) && isCurrentScan(generation)) {
                    ui(() -> {
                        if (isCurrentScan(generation)) {
                            listener.onScanProgress(done);
                        }
                    });
                }
            });
            synchronized (lock) {
                if (scanGeneration != generation) {
                    return;
                }
                Map<Path, ScannedFile> byPath = new HashMap<>();
                for (ScannedFile entry : result.getEntries()) {
                    byPath.put(entry.getRelativePath(), entry);
                }
                filesByPath = byPath;
                scanReady = true;
                // Both callbacks are queued under the lock so the UI always sees
                // "scan finished" before the "match started" that follows it.
                ui(() -> {
                    if (isCurrentScan(generation)) {
                        listener.onScanFinished(scanFolder, result);
                    }
                });
                startMatchLocked();
            }
        } catch (RuntimeException e) {
            fail(generation, true, "Could not scan folder: " + e);
        }
    }

    /** Queue a match with the current pattern. Caller holds lock. */
    private void startMatchLocked() {
        // The viewed file's matches belong to the old pattern.
        fileMatchCancel.set(true);
        matchGeneration++;
        long generation = matchGeneration;
        String matchRegex = regex;
        int matchFlags = flags;
        stage = Stage.MATCHING;
        matchFailed = false;
        ui(listener::onMatchStarted);
        submit(() -> runMatch(matchRegex, matchFlags, generation));
    }

    private void runMatch(String matchRegex, int matchFlags, long generation) {
        if (!isCurrentMatch(generation)) {
            return;
        }
        try {
            long[] lastPost = {0};
            FolderMatchResult result = scanner.match(matchRegex, matchFlags, (done, total) -> {
                if ((done == total || throttled(lastPost)) && isCurrentMatch(generation)) {
                    ui(() -> {
                        if (isCurrentMatch(generation)) {
                            listener.onMatchProgress(done, total);
                        }
                    });
                }
            });
            synchronized (lock) {
                if (matchGeneration != generation) {
                    return;
                }
                stage = Stage.IDLE;
            }
            ui(() -> {
                if (isCurrentMatch(generation)) {
                    listener.onMatchFinished(result);
                }
            });
        } catch (RuntimeException e) {
            fail(generation, false, "Could not match files: " + e);
        }
    }

    private void fail(long generation, boolean scanStage, String message) {
        synchronized (lock) {
            boolean current = scanStage ? scanGeneration == generation : matchGeneration == generation;
            if (!current) {
                return;
            }
            stage = Stage.IDLE;
            matchFailed = !scanStage;
            // A viewed-file match still running for the failed pattern must not
            // repaint highlights after the failure clears them.
            fileMatchCancel.set(true);
        }
        ui(() -> listener.onFailure(message));
    }

    private boolean isCurrentScan(long generation) {
        synchronized (lock) {
            return scanGeneration == generation;
        }
    }

    private boolean isCurrentMatch(long generation) {
        synchronized (lock) {
            return matchGeneration == generation;
        }
    }

    /** True at most once per interval; keeps the UI queue from flooding. */
    private static boolean throttled(long[] lastPost) {
        long now = System.nanoTime();
        if (now - lastPost[0] >= PROGRESS_INTERVAL_NANOS) {
            lastPost[0] = now;
            return true;
        }
        return false;
    }

    private void submit(Runnable task) {
        try {
            worker.submit(task);
        } catch (RejectedExecutionException e) {
            // shutdown() ran first; the window is closing, so drop the work.
        }
    }

    private void ui(Runnable task) {
        uiExecutor.execute(task);
    }
}
