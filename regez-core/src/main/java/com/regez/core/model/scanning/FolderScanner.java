package com.regez.core.model.scanning;

import com.regez.core.model.io.FileReadErrorKind;
import com.regez.core.model.io.FileReadResult;
import com.regez.core.model.io.FileReader;
import com.regez.core.model.io.LineIndex;
import com.regez.core.model.matching.MatchInfo;
import com.regez.core.model.matching.MatchService;
import com.regez.core.model.matching.MatchServiceResult;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Purpose: Scans a folder tree recursively, caches file
 *          contents, and matches a pattern against them.
 *          Implements the two-stage design from WS-6: scan
 *          once per folder, match per pattern change.
 */
public class FolderScanner {

    static final int DEFAULT_FILE_CAP = 10_000;
    static final long DEFAULT_CACHE_CAP_BYTES = 256L * 1024 * 1024;
    private static final Set<String> EXCLUDED_FOLDERS = Set.of(".git", "node_modules", "target", "build");
    private static final int BYTES_PER_CHAR = 2;

    private static final FileAttributeReader DEFAULT_ATTRIBUTE_READER =
            path -> Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);

    private final FileReader fileReader;
    private final MatchService matchService;
    private final int fileCap;
    private final long cacheCapBytes;
    private final FileAttributeReader attributeReader;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    private Path rootFolder;
    private List<ScannedFile> scannedFiles;
    private long cacheSizeBytes;

    /**
     * Constructs a FolderScanner with default caps.
     *
     * @param fileReader the file reader for reading file contents
     * @param matchService the match service for pattern matching
     * @throws IllegalArgumentException if either argument is null
     */
    public FolderScanner(FileReader fileReader, MatchService matchService) {
        this(fileReader, matchService, DEFAULT_FILE_CAP, DEFAULT_CACHE_CAP_BYTES);
    }

    /**
     * Constructs a FolderScanner with configurable caps
     * for testing.
     *
     * @param fileReader the file reader for reading file contents
     * @param matchService the match service for pattern matching
     * @param fileCap maximum number of files to read
     * @param cacheCapBytes maximum cache size in bytes
     * @throws IllegalArgumentException if fileReader or
     *         matchService is null, or caps are not positive
     */
    FolderScanner(FileReader fileReader, MatchService matchService, int fileCap, long cacheCapBytes) {
        this(fileReader, matchService, fileCap, cacheCapBytes, DEFAULT_ATTRIBUTE_READER);
    }

    /**
     * Constructs a FolderScanner with configurable caps and attribute
     * reader, so tests can simulate links and unreadable entries.
     *
     * @param fileReader the file reader for reading file contents
     * @param matchService the match service for pattern matching
     * @param fileCap maximum number of files to read
     * @param cacheCapBytes maximum cache size in bytes
     * @param attributeReader reads each entry's attributes without
     *        following links
     * @throws IllegalArgumentException if fileReader or
     *         matchService is null, or caps are not positive
     */
    FolderScanner(
            FileReader fileReader,
            MatchService matchService,
            int fileCap,
            long cacheCapBytes,
            FileAttributeReader attributeReader) {
        if (fileReader == null) {
            throw new IllegalArgumentException("FileReader must not be null");
        }
        if (matchService == null) {
            throw new IllegalArgumentException("MatchService must not be null");
        }
        if (fileCap <= 0) {
            throw new IllegalArgumentException("File cap must be positive");
        }
        if (cacheCapBytes <= 0) {
            throw new IllegalArgumentException("Cache cap must be positive");
        }
        this.fileReader = fileReader;
        this.matchService = matchService;
        this.fileCap = fileCap;
        this.cacheCapBytes = cacheCapBytes;
        this.attributeReader = attributeReader;
    }

    /**
     * Walks a folder tree, reading every text file up to the file cap
     * and caching contents up to the cache cap, and keeps the result
     * for later {@link #match} calls. Entries that are skipped keep
     * their reason. A cancelled scan returns no entries.
     *
     * @param folder the folder to scan
     * @param listener receives the number of files read so far, with
     *        the file cap as the total; may be null
     * @return every entry found, or none if the scan was cancelled
     * @throws IllegalArgumentException if folder is null
     */
    public ScanResult scan(Path folder, ScanProgressListener listener) {
        if (folder == null) {
            throw new IllegalArgumentException("Folder must not be null");
        }
        cancelled.set(false);
        rootFolder = folder;

        List<ScannedFile> pending = new ArrayList<>();
        long[] pendingCacheSize = {0};
        int[] fileCount = {0};

        walkFolder(folder, folder, pending, pendingCacheSize, fileCount, listener);

        // Only a finished walk replaces the cached file list; a cancelled
        // walk may have stopped partway through the tree.
        if (!cancelled.get()) {
            scannedFiles = pending;
            cacheSizeBytes = pendingCacheSize[0];
        }

        return new ScanResult(cancelled.get() ? List.of() : scannedFiles, fileCount[0] >= fileCap);
    }

    /**
     * Matches a pattern against every readable file of the last scan,
     * using cached contents and rereading files past the cache cap from
     * disk. Stops early, with the results so far, if cancelled.
     *
     * @param regex the pattern; null or empty gives no results
     * @param flags Pattern flag bitmask
     * @param listener receives the number of files matched so far and
     *        the number to match; may be null
     * @return one result per file matched, or a single error result if
     *         the pattern does not compile
     * @throws IllegalStateException if no scan has been run
     */
    public FolderMatchResult match(String regex, int flags, ScanProgressListener listener) {
        if (scannedFiles == null) {
            throw new IllegalStateException("No scan has been run");
        }
        cancelled.set(false);

        if (regex == null || regex.isEmpty()) {
            return new FolderMatchResult(List.of());
        }

        // An invalid pattern is reported as one error result with an empty
        // path, since it applies to the whole folder rather than one file.
        Pattern pattern;
        try {
            pattern = matchService.compilePattern(regex, flags);
        } catch (PatternSyntaxException e) {
            return new FolderMatchResult(List.of(
                    new FileMatchResult(Path.of(""), MatchServiceResult.error(e.getDescription(), e.getIndex()))));
        } catch (IllegalArgumentException e) {
            return new FolderMatchResult(
                    List.of(new FileMatchResult(Path.of(""), MatchServiceResult.error(e.getMessage(), -1))));
        }

        List<ScannedFile> readableFiles = new ArrayList<>();
        for (ScannedFile entry : scannedFiles) {
            if (!entry.isDirectory() && !entry.isSkipped()) {
                readableFiles.add(entry);
            }
        }

        List<FileMatchResult> results = new ArrayList<>();

        for (int i = 0; i < readableFiles.size(); i++) {
            if (cancelled.get()) {
                break;
            }

            ScannedFile entry = readableFiles.get(i);
            String content = entry.getContent();

            if (content == null) {
                FileReadResult rereadResult = rereadFromDisk(entry);
                if (rereadResult.isError()) {
                    results.add(new FileMatchResult(entry.getRelativePath(), rereadResult.getErrorMessage()));
                    continue;
                }
                content = rereadResult.getContent();
            }

            MatchServiceResult matchResult = matchService.findMatches(pattern, content, cancelled);

            results.add(new FileMatchResult(entry.getRelativePath(), matchResult, matchLines(matchResult, content)));

            if (listener != null) {
                listener.onProgress(i + 1, readableFiles.size());
            }
        }

        return new FolderMatchResult(results);
    }

    /**
     * Asks a running scan or match to stop as soon as it can. Safe to
     * call from another thread; the next scan or match clears it.
     */
    public void cancel() {
        cancelled.set(true);
    }

    /**
     * Recursively walks the folder tree, reading files and
     * applying skip rules.
     *
     * @param current the current directory being walked
     * @param root the root folder for relative path computation
     * @param pending accumulator for scanned entries
     * @param pendingCacheSize mutable cache size counter
     * @param fileCount mutable counter for files read
     * @param listener the progress callback
     */
    private void walkFolder(
            Path current,
            Path root,
            List<ScannedFile> pending,
            long[] pendingCacheSize,
            int[] fileCount,
            ScanProgressListener listener) {
        if (cancelled.get()) {
            return;
        }

        List<Path> children;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(current)) {
            children = new ArrayList<>();
            for (Path child : stream) {
                children.add(child);
            }
        } catch (IOException e) {
            Path relativePath = root.relativize(current);
            pending.add(ScannedFile.skipped(relativePath, true, SkipReason.READ_ERROR));
            return;
        }

        children.sort((a, b) ->
                a.getFileName().toString().compareToIgnoreCase(b.getFileName().toString()));

        for (Path child : children) {
            if (cancelled.get()) {
                return;
            }

            Path relativePath = root.relativize(child);
            String fileName = child.getFileName().toString();

            BasicFileAttributes attrs;
            try {
                attrs = attributeReader.readAttributes(child);
            } catch (IOException e) {
                pending.add(ScannedFile.skipped(relativePath, false, SkipReason.READ_ERROR));
                continue;
            }

            if (attrs.isSymbolicLink() || attrs.isOther()) {
                pending.add(ScannedFile.skipped(relativePath, false, SkipReason.SYMLINK));
                continue;
            }

            if (isHidden(child, fileName)) {
                pending.add(ScannedFile.skipped(relativePath, attrs.isDirectory(), SkipReason.HIDDEN));
                continue;
            }

            if (attrs.isDirectory()) {
                if (EXCLUDED_FOLDERS.contains(fileName)) {
                    pending.add(ScannedFile.skipped(relativePath, true, SkipReason.EXCLUDED_FOLDER));
                    continue;
                }
                pending.add(ScannedFile.directory(relativePath));
                walkFolder(child, root, pending, pendingCacheSize, fileCount, listener);
                continue;
            }

            // Once the cap is hit no more files are read or listed, and
            // ScanResult.isFileCapReached reports it.
            if (fileCount[0] >= fileCap) {
                return;
            }

            FileReadResult readResult = fileReader.readFile(child);

            if (readResult.isError()) {
                SkipReason reason = toSkipReason(readResult.getErrorKind());
                pending.add(ScannedFile.skipped(relativePath, false, reason));
                continue;
            }

            String content = readResult.getContent();
            long contentBytes = (long) content.length() * BYTES_PER_CHAR;
            String cached;

            // Past the cache cap, only the entry is kept; match() rereads it.
            if (pendingCacheSize[0] + contentBytes <= cacheCapBytes) {
                cached = content;
                pendingCacheSize[0] += contentBytes;
            } else {
                cached = null;
            }

            pending.add(ScannedFile.file(relativePath, cached));
            fileCount[0]++;

            // The total is unknown until the walk ends, so the file cap
            // stands in for it; the app shows this stage as indeterminate.
            if (listener != null) {
                listener.onProgress(fileCount[0], fileCap);
            }
        }
    }

    /**
     * Maps a FileReadErrorKind to a SkipReason.
     *
     * @param kind the error kind from FileReader
     * @return the corresponding SkipReason
     */
    private SkipReason toSkipReason(FileReadErrorKind kind) {
        if (kind == null) {
            return SkipReason.READ_ERROR;
        }
        return switch (kind) {
            case BINARY -> SkipReason.BINARY;
            case OVER_SIZE_LIMIT -> SkipReason.OVER_SIZE_LIMIT;
            default -> SkipReason.READ_ERROR;
        };
    }

    /**
     * Checks whether a file or directory is hidden.
     *
     * @param path the path to check
     * @param fileName the file name
     * @return true if hidden
     */
    private boolean isHidden(Path path, String fileName) {
        if (fileName.startsWith(".")) {
            return true;
        }
        try {
            return Files.isHidden(path);
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Finds the 1-based line of each stored match, while the file's
     * text is at hand, so the Matches panel can show "path : line"
     * without keeping or rereading the text (WS-30).
     *
     * @param matchResult the file's match result
     * @param content the text that was matched
     * @return one line number per stored match, in order
     */
    private static int[] matchLines(MatchServiceResult matchResult, String content) {
        List<MatchInfo> matches = matchResult.getMatches();
        int[] lines = new int[matches.size()];
        if (lines.length == 0) {
            return lines;
        }
        LineIndex index = LineIndex.of(content);
        for (int i = 0; i < lines.length; i++) {
            lines[i] = index.lineOf(matches.get(i).getStart());
        }
        return lines;
    }

    /**
     * Re-reads a file from disk when its content was not cached.
     *
     * @param entry the scanned file entry
     * @return the read result
     */
    private FileReadResult rereadFromDisk(ScannedFile entry) {
        Path fullPath = rootFolder.resolve(entry.getRelativePath());
        return fileReader.readFile(fullPath);
    }
}
