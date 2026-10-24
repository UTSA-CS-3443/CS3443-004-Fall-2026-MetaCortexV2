package com.regez.core.scanning;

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

    private static final int FILE_CAP = 10_000;
    private static final long CACHE_CAP_BYTES = 256L * 1024 * 1024;
    private static final Set<String> EXCLUDED_FOLDERS = Set.of(".git", "node_modules", "target", "build");

    private final FileReader fileReader;
    private final MatchService matchService;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    private Path rootFolder;
    private List<ScannedFile> scannedFiles;
    private long cacheSizeBytes;

    /**
     * Constructs a DefaultFolderScanner.
     *
     * @param fileReader the file reader for reading file contents
     * @param matchService the match service for pattern matching
     * @throws IllegalArgumentException if either argument is null
     */
    public DefaultFolderScanner(FileReader fileReader, MatchService matchService) {
        if (fileReader == null) {
            throw new IllegalArgumentException("FileReader must not be null");
        }
        if (matchService == null) {
            throw new IllegalArgumentException("MatchService must not be null");
        }
        this.fileReader = fileReader;
        this.matchService = matchService;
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

        ScanResult result = new ScanResult(scannedFiles, fileCount[0], skipCount[0], capReached[0]);
        return result;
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
                    continue;
                }
            }

            MatchServiceResult matchResult = matchService.findMatches(regex, content, flags);

            if (matchResult.getTotalCount() > 0) {
                results.add(new FileMatchResult(entry.getRelativePath(), matchResult));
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
                scannedFiles.add(new ScannedFile(relativePath, false, SkipReason.SYMLINK, null));
                skipCount[0]++;
                continue;
            }

            if (isHidden(child, fileName)) {
                boolean isDir = Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS);
                scannedFiles.add(new ScannedFile(relativePath, isDir, SkipReason.HIDDEN, null));
                skipCount[0]++;
                continue;
            }

            if (Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS)) {
                if (EXCLUDED_FOLDERS.contains(fileName)) {
                    scannedFiles.add(new ScannedFile(relativePath, true, SkipReason.EXCLUDED_FOLDER, null));
                    skipCount[0]++;
                    continue;
                }
                scannedFiles.add(new ScannedFile(relativePath, true, null, null));
                walkFolder(child, root, fileCount, skipCount, capReached, listener);
                continue;
            }

            if (fileCount[0] >= FILE_CAP) {
                capReached[0] = true;
                scannedFiles.add(new ScannedFile(relativePath, false, SkipReason.FILE_CAP_REACHED, null));
                skipCount[0]++;
                continue;
            }

            FileReadResult readResult = fileReader.readFile(child);

            if (readResult.isError()) {
                SkipReason reason = toSkipReason(readResult.getErrorMessage());
                scannedFiles.add(new ScannedFile(relativePath, false, reason, null));
                skipCount[0]++;
                continue;
            }

            String content = readResult.getContent();
            long contentBytes = (long) content.length() * 2;
            String cached;

            if (cacheSizeBytes + contentBytes <= CACHE_CAP_BYTES) {
                cached = content;
                cacheSizeBytes += contentBytes;
            } else {
                cached = null;
            }

            scannedFiles.add(new ScannedFile(relativePath, false, null, cached));
            fileCount[0]++;

            if (listener != null) {
                listener.onProgress(fileCount[0], FILE_CAP);
            }
        }
    }

    /**
     * Maps a FileReadResult error message to a SkipReason.
     *
     * @param errorMessage the error message from FileReader
     * @return the corresponding SkipReason
     */
    private SkipReason toSkipReason(String errorMessage) {
        if (errorMessage.contains("binary")) {
            return SkipReason.BINARY;
        }
        if (errorMessage.contains("2 MB")) {
            return SkipReason.OVER_SIZE_LIMIT;
        }
        return SkipReason.READ_ERROR;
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
