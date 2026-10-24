package com.regez.core.scanning;

import com.regez.core.io.FileReadErrorKind;
import com.regez.core.io.FileReadResult;
import com.regez.core.io.FileReader;
import com.regez.core.matching.MatchService;
import com.regez.core.matching.MatchServiceResult;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Purpose: Scans a folder tree recursively, caches file
 *          contents, and matches a pattern against them.
 *          Implements the two-stage design from WS-6: scan
 *          once per folder, match per pattern change.
 */
public class DefaultFolderScanner implements FolderScanner {

    static final int DEFAULT_FILE_CAP = 10_000;
    static final long DEFAULT_CACHE_CAP_BYTES = 256L * 1024 * 1024;
    private static final Set<String> EXCLUDED_FOLDERS = Set.of(".git", "node_modules", "target", "build");

    private final FileReader fileReader;
    private final MatchService matchService;
    private final int fileCap;
    private final long cacheCapBytes;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    private Path rootFolder;
    private List<ScannedFile> scannedFiles;
    private long cacheSizeBytes;

    /**
     * Constructs a DefaultFolderScanner with default caps.
     *
     * @param fileReader the file reader for reading file contents
     * @param matchService the match service for pattern matching
     * @throws IllegalArgumentException if either argument is null
     */
    public DefaultFolderScanner(FileReader fileReader, MatchService matchService) {
        this(fileReader, matchService, DEFAULT_FILE_CAP, DEFAULT_CACHE_CAP_BYTES);
    }

    /**
     * Constructs a DefaultFolderScanner with configurable caps
     * for testing.
     *
     * @param fileReader the file reader for reading file contents
     * @param matchService the match service for pattern matching
     * @param fileCap maximum number of files to read
     * @param cacheCapBytes maximum cache size in bytes
     * @throws IllegalArgumentException if fileReader or
     *         matchService is null, or caps are not positive
     */
    DefaultFolderScanner(FileReader fileReader, MatchService matchService, int fileCap, long cacheCapBytes) {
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
    }

    @Override
    public ScanResult scan(Path folder, ScanProgressListener listener) {
        if (folder == null) {
            throw new IllegalArgumentException("Folder must not be null");
        }
        cancelled.set(false);
        rootFolder = folder;
        scannedFiles = new ArrayList<>();
        cacheSizeBytes = 0;

        int[] fileCount = {0};
        int[] skipCount = {0};
        boolean[] capReached = {false};

        walkFolder(folder, folder, fileCount, skipCount, capReached, listener);

        return new ScanResult(scannedFiles, fileCount[0], skipCount[0], capReached[0]);
    }

    @Override
    public FolderMatchResult match(String regex, int flags, ScanProgressListener listener) {
        if (scannedFiles == null) {
            throw new IllegalStateException("No scan has been run");
        }
        cancelled.set(false);

        List<ScannedFile> readableFiles = new ArrayList<>();
        for (ScannedFile entry : scannedFiles) {
            if (!entry.isDirectory() && !entry.isSkipped()) {
                readableFiles.add(entry);
            }
        }

        List<FileMatchResult> results = new ArrayList<>();
        int filesMatched = 0;
        long totalMatches = 0;

        for (int i = 0; i < readableFiles.size(); i++) {
            if (cancelled.get()) {
                break;
            }

            ScannedFile entry = readableFiles.get(i);
            String content = entry.getContent();

            if (content == null) {
                content = rereadFromDisk(entry);
                if (content == null) {
                    results.add(new FileMatchResult(
                            entry.getRelativePath(), MatchServiceResult.error("File could not be re-read", -1)));
                    continue;
                }
            }

            MatchServiceResult matchResult = matchService.findMatches(regex, content, flags);

            results.add(new FileMatchResult(entry.getRelativePath(), matchResult));

            if (!matchResult.isError() && matchResult.getTotalCount() > 0) {
                filesMatched++;
                totalMatches += matchResult.getTotalCount();
            }

            if (listener != null) {
                listener.onProgress(i + 1, readableFiles.size());
            }
        }

        return new FolderMatchResult(results, filesMatched, totalMatches);
    }

    @Override
    public void cancel() {
        cancelled.set(true);
    }

    /**
     * Recursively walks the folder tree, reading files and
     * applying skip rules.
     *
     * @param current the current directory being walked
     * @param root the root folder for relative path computation
     * @param fileCount mutable counter for files read
     * @param skipCount mutable counter for skipped entries
     * @param capReached mutable flag for the file cap
     * @param listener the progress callback
     */
    private void walkFolder(
            Path current,
            Path root,
            int[] fileCount,
            int[] skipCount,
            boolean[] capReached,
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
            scannedFiles.add(ScannedFile.skipped(relativePath, true, SkipReason.READ_ERROR));
            skipCount[0]++;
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

            if (Files.isSymbolicLink(child)) {
                scannedFiles.add(ScannedFile.skipped(relativePath, false, SkipReason.SYMLINK));
                skipCount[0]++;
                continue;
            }

            if (isHidden(child, fileName)) {
                boolean isDir = Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS);
                scannedFiles.add(ScannedFile.skipped(relativePath, isDir, SkipReason.HIDDEN));
                skipCount[0]++;
                continue;
            }

            if (Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS)) {
                if (EXCLUDED_FOLDERS.contains(fileName)) {
                    scannedFiles.add(ScannedFile.skipped(relativePath, true, SkipReason.EXCLUDED_FOLDER));
                    skipCount[0]++;
                    continue;
                }
                scannedFiles.add(ScannedFile.directory(relativePath));
                walkFolder(child, root, fileCount, skipCount, capReached, listener);
                continue;
            }

            if (fileCount[0] >= fileCap) {
                capReached[0] = true;
                scannedFiles.add(ScannedFile.skipped(relativePath, false, SkipReason.FILE_CAP_REACHED));
                skipCount[0]++;
                continue;
            }

            FileReadResult readResult = fileReader.readFile(child);

            if (readResult.isError()) {
                SkipReason reason = toSkipReason(readResult.getErrorKind());
                scannedFiles.add(ScannedFile.skipped(relativePath, false, reason));
                skipCount[0]++;
                continue;
            }

            String content = readResult.getContent();
            long contentBytes = (long) content.length() * 2;
            String cached;

            if (cacheSizeBytes + contentBytes <= cacheCapBytes) {
                cached = content;
                cacheSizeBytes += contentBytes;
            } else {
                cached = null;
            }

            scannedFiles.add(ScannedFile.file(relativePath, cached));
            fileCount[0]++;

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
     * Checks whether a file or directory is hidden. Returns true
     * on IOException since an unreadable entry should be skipped.
     *
     * @param path the path to check
     * @param fileName the file name
     * @return true if hidden or unreadable
     */
    private boolean isHidden(Path path, String fileName) {
        if (fileName.startsWith(".")) {
            return true;
        }
        try {
            return Files.isHidden(path);
        } catch (IOException e) {
            return true;
        }
    }

    /**
     * Re-reads a file from disk when its content was not cached.
     *
     * @param entry the scanned file entry
     * @return the file content, or null on error
     */
    private String rereadFromDisk(ScannedFile entry) {
        Path fullPath = rootFolder.resolve(entry.getRelativePath());
        FileReadResult result = fileReader.readFile(fullPath);
        if (result.isError()) {
            return null;
        }
        return result.getContent();
    }
}
