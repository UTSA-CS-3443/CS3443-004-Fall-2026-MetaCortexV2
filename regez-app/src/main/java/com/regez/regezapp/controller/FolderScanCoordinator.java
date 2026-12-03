/* *************************************************
 *  Purpose: Runs the two-stage folder scan off the
 *           UI thread. A new folder restarts both
 *           stages; a pattern or flag change cancels
 *           only the match stage and reruns it on
 *           the cached content.
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.io.FileReadResult;
import com.regez.core.model.io.FileReader;
import com.regez.core.model.scanning.FileContent;
import com.regez.core.model.scanning.FolderMatchResult;
import com.regez.core.model.scanning.FolderScanner;
import com.regez.core.model.scanning.ScanResult;
import com.regez.core.model.scanning.ScannedFile;
import com.regez.regezapp.view.FolderScanListener;
import com.regez.regezapp.view.FolderScanRequests;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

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
class FolderScanCoordinator implements FolderScanRequests {

    private static final long PROGRESS_INTERVAL_NANOS = 50_000_000L;

    /** Which stage the worker is running, so a new request knows what to cancel. */
    private enum Stage {
        IDLE,
        SCANNING,
        MATCHING
    }

    private final FolderScanner scanner;
    private final FileReader fileReader;
    private final ExecutorService worker;
    private final ExecutorService fileReadWorker;
    private final Executor uiExecutor;
    private final FolderScanListener listener;
    private final Object lock = new Object();

    // Everything below is guarded by lock. Each scan or match takes the next
    // generation number; a result is delivered only if its generation is
    // still the latest, so a superseded run never reaches the view.
    private Stage stage = Stage.IDLE;
    private long scanGeneration;
    private long matchGeneration;
    private Path folder;
    private boolean scanReady;
    private boolean matchFailed;
    private String regex = "";
    private int flags;
    private Map<Path, ScannedFile> filesByPath = Map.of();

    /**
     * Creates a coordinator with its own scan and file-read threads. Both
     * are daemon threads, so they never keep the app open.
     *
     * @param scanner    scanner that owns the content cache
     * @param fileReader reader used when a file's content was not cached
     * @param uiExecutor runs listener callbacks (e.g. Platform::runLater)
     * @param listener   result callbacks
     * @throws IllegalArgumentException if any argument is null
     */
    FolderScanCoordinator(
            FolderScanner scanner, FileReader fileReader, Executor uiExecutor, FolderScanListener listener) {
        if (scanner == null || fileReader == null || uiExecutor == null || listener == null) {
            throw new IllegalArgumentException("Arguments must not be null");
        }
        this.scanner = scanner;
        this.fileReader = fileReader;
        this.uiExecutor = uiExecutor;
        this.listener = listener;
        this.worker = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "regez-folder-scan");
            t.setDaemon(true);
            return t;
        });
        // Separate from the scan worker so clicking a file never queues behind a scan or match.
        this.fileReadWorker = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "regez-folder-file-read");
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
    @Override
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
    @Override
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
    @Override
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
    FileContent readContent(Path relativePath) {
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
    @Override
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

    /**
     * Answers for entries that need no disk read: unknown paths, folders,
     * skipped files, and cached files.
     *
     * @param entry the scanned entry, or null if the path is not in the scan
     * @return the text or an error message, or null if the file must be read
     */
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

    /**
     * Reads a file that was not cached. Never throws, so a failure on the
     * read worker still reaches the view as an error message.
     *
     * @param root the chosen folder
     * @param relativePath path relative to root
     * @return the text, or an error message
     */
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

    /** Stops both workers. Pending results are dropped. */
    void shutdown() {
        synchronized (lock) {
            scanGeneration++;
            matchGeneration++;
            scanner.cancel();
        }
        worker.shutdownNow();
        fileReadWorker.shutdownNow();
    }

    /**
     * Runs the scan stage on the worker, then queues a match with the
     * current pattern. Progress and results are dropped if a newer scan
     * started meanwhile.
     *
     * @param scanFolder the folder to scan
     * @param generation the scan generation this run belongs to
     */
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
        matchGeneration++;
        long generation = matchGeneration;
        String matchRegex = regex;
        int matchFlags = flags;
        stage = Stage.MATCHING;
        matchFailed = false;
        ui(listener::onMatchStarted);
        submit(() -> runMatch(matchRegex, matchFlags, generation));
    }

    /**
     * Runs the match stage on the worker against the cached scan.
     * Progress and the result are dropped if a newer match started
     * meanwhile.
     *
     * @param matchRegex the pattern to match
     * @param matchFlags Pattern flag bitmask
     * @param generation the match generation this run belongs to
     */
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

    /**
     * Reports a stage that threw, unless a newer run already replaced it.
     * A failed match is remembered so asking for the same pattern again
     * retries it.
     *
     * @param generation the generation of the run that failed
     * @param scanStage true for the scan stage, false for the match stage
     * @param message the message to show
     */
    private void fail(long generation, boolean scanStage, String message) {
        synchronized (lock) {
            boolean current = scanStage ? scanGeneration == generation : matchGeneration == generation;
            if (!current) {
                return;
            }
            stage = Stage.IDLE;
            matchFailed = !scanStage;
        }
        ui(() -> listener.onFailure(message));
    }

    /**
     * @param generation a scan generation
     * @return true if no newer scan has started
     */
    private boolean isCurrentScan(long generation) {
        synchronized (lock) {
            return scanGeneration == generation;
        }
    }

    /**
     * @param generation a match generation
     * @return true if no newer match or scan has started
     */
    private boolean isCurrentMatch(long generation) {
        synchronized (lock) {
            return matchGeneration == generation;
        }
    }

    /**
     * Limits progress updates so they do not flood the UI queue.
     *
     * @param lastPost holds the time of the last update, in nanoseconds;
     *     a one-element array so the progress lambda can update it
     * @return true at most once per interval, recording the time
     */
    private static boolean throttled(long[] lastPost) {
        long now = System.nanoTime();
        if (now - lastPost[0] >= PROGRESS_INTERVAL_NANOS) {
            lastPost[0] = now;
            return true;
        }
        return false;
    }

    /**
     * Queues work on the scan worker, dropping it if the coordinator was
     * shut down.
     *
     * @param task the work to run
     */
    private void submit(Runnable task) {
        try {
            worker.submit(task);
        } catch (RejectedExecutionException e) {
            // shutdown() ran first; the window is closing, so drop the work.
        }
    }

    /**
     * Runs a listener callback through the UI executor.
     *
     * @param task the callback to run
     */
    private void ui(Runnable task) {
        uiExecutor.execute(task);
    }
}
