package com.regez.core.model.scanning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.regez.core.model.io.FileReader;
import com.regez.core.model.matching.MatchService;
import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/**
 * Purpose: Tests for FolderScanner covering scan rules,
 *          caching, matching, skip reasons, and cancel support.
 */
class FolderScannerTest {

    @TempDir
    Path tempDir;

    private FileReader fileReader;
    private MatchService matchService;
    private FolderScanner scanner;

    @BeforeEach
    void setUp() {
        fileReader = new FileReader();
        matchService = new MatchService();
        scanner = new FolderScanner(fileReader, matchService);
    }

    @Test
    void scanReadsUtf8Files() throws IOException {
        Files.writeString(tempDir.resolve("hello.txt"), "hello world");

        ScanResult result = scanner.scan(tempDir, null);

        assertEquals(1, result.getFilesScanned());
        assertEquals(0, result.getFilesSkipped());
        assertFalse(result.isFileCapReached());

        ScannedFile entry = result.getEntries().get(0);
        assertEquals("hello world", entry.getContent());
        assertFalse(entry.isSkipped());
    }

    @Test
    void scanSkipsHiddenFiles() throws IOException {
        Files.writeString(tempDir.resolve(".hidden"), "secret");
        Files.writeString(tempDir.resolve("visible.txt"), "hello");

        ScanResult result = scanner.scan(tempDir, null);

        assertEquals(1, result.getFilesScanned());
        assertEquals(1, result.getFilesSkipped());

        ScannedFile hidden = result.getEntries().stream()
                .filter(e -> e.getRelativePath().toString().contains(".hidden"))
                .findFirst()
                .orElseThrow();
        assertEquals(SkipReason.HIDDEN, hidden.getSkipReason());
    }

    @Test
    void scanSkipsHiddenDirectories() throws IOException {
        Path hiddenDir = tempDir.resolve(".secret");
        Files.createDirectory(hiddenDir);
        Files.writeString(hiddenDir.resolve("inside.txt"), "hidden content");
        Files.writeString(tempDir.resolve("visible.txt"), "hello");

        ScanResult result = scanner.scan(tempDir, null);

        assertEquals(1, result.getFilesScanned());

        boolean hasHiddenDir =
                result.getEntries().stream().anyMatch(e -> e.getSkipReason() == SkipReason.HIDDEN && e.isDirectory());
        assertTrue(hasHiddenDir);

        boolean hasInsideFile = result.getEntries().stream()
                .anyMatch(e -> e.getRelativePath().toString().contains("inside.txt"));
        assertFalse(hasInsideFile);
    }

    @Test
    void scanSkipsExcludedFolders() throws IOException {
        Path nodeModules = tempDir.resolve("node_modules");
        Files.createDirectory(nodeModules);
        Files.writeString(nodeModules.resolve("lib.js"), "module.exports = {};");

        Path gitDir = tempDir.resolve(".git");
        Files.createDirectory(gitDir);
        Files.writeString(gitDir.resolve("config"), "core");

        Files.writeString(tempDir.resolve("app.js"), "console.log('hi')");

        ScanResult result = scanner.scan(tempDir, null);

        assertEquals(1, result.getFilesScanned());

        long excludedCount = result.getEntries().stream()
                .filter(e -> e.getSkipReason() == SkipReason.EXCLUDED_FOLDER)
                .count();
        assertEquals(1, excludedCount);

        long hiddenCount = result.getEntries().stream()
                .filter(e -> e.getSkipReason() == SkipReason.HIDDEN)
                .count();
        assertEquals(1, hiddenCount);
    }

    @Test
    void scanSkipsBinaryFiles() throws IOException {
        byte[] binary = new byte[100];
        binary[50] = 0;
        Files.write(tempDir.resolve("image.bin"), binary);
        Files.writeString(tempDir.resolve("text.txt"), "hello");

        ScanResult result = scanner.scan(tempDir, null);

        assertEquals(1, result.getFilesScanned());
        assertEquals(1, result.getFilesSkipped());

        ScannedFile binaryFile = result.getEntries().stream()
                .filter(e -> e.getRelativePath().toString().contains("image.bin"))
                .findFirst()
                .orElseThrow();
        assertEquals(SkipReason.BINARY, binaryFile.getSkipReason());
    }

    @Test
    void scanSkipsSymlinks() throws IOException {
        Path realFile = tempDir.resolve("real.txt");
        Files.writeString(realFile, "content");
        Path link = tempDir.resolve("link.txt");
        try {
            Files.createSymbolicLink(link, realFile);
        } catch (FileSystemException e) {
            if (!OS.WINDOWS.isCurrentOs() || System.getenv("CI") != null) {
                throw e;
            }
            assumeTrue(false, "Symlink creation needs admin or Developer Mode on Windows: " + e.getMessage());
        }

        ScanResult result = scanner.scan(tempDir, null);

        ScannedFile symlink = result.getEntries().stream()
                .filter(e -> e.getRelativePath().toString().contains("link.txt"))
                .findFirst()
                .orElseThrow();
        assertEquals(SkipReason.SYMLINK, symlink.getSkipReason());
    }

    @Test
    void scanRecordsDirectoryEntries() throws IOException {
        Path subDir = tempDir.resolve("src");
        Files.createDirectory(subDir);
        Files.writeString(subDir.resolve("main.java"), "class Main {}");

        ScanResult result = scanner.scan(tempDir, null);

        ScannedFile dirEntry = result.getEntries().stream()
                .filter(ScannedFile::isDirectory)
                .findFirst()
                .orElseThrow();
        assertEquals("src", dirEntry.getRelativePath().toString());
        assertFalse(dirEntry.isSkipped());
    }

    @Test
    void scanWalksSubdirectoriesRecursively() throws IOException {
        Path a = tempDir.resolve("a");
        Path ab = a.resolve("b");
        Files.createDirectories(ab);
        Files.writeString(a.resolve("one.txt"), "1");
        Files.writeString(ab.resolve("two.txt"), "2");
        Files.writeString(tempDir.resolve("root.txt"), "0");

        ScanResult result = scanner.scan(tempDir, null);

        assertEquals(3, result.getFilesScanned());
    }

    @Test
    void scanReportsProgress() throws IOException {
        Files.writeString(tempDir.resolve("a.txt"), "a");
        Files.writeString(tempDir.resolve("b.txt"), "b");
        Files.writeString(tempDir.resolve("c.txt"), "c");

        List<Integer> progress = new ArrayList<>();
        scanner.scan(tempDir, (scanned, total) -> progress.add(scanned));

        assertEquals(List.of(1, 2, 3), progress);
    }

    @Test
    void scanEnforcesFileCapWithSmallCap() throws IOException {
        FolderScanner capped = new FolderScanner(fileReader, matchService, 3, DEFAULT_CACHE_BYTES);

        for (int i = 0; i < 5; i++) {
            Files.writeString(tempDir.resolve("file" + i + ".txt"), "content");
        }

        ScanResult result = capped.scan(tempDir, null);

        assertEquals(3, result.getFilesScanned());
        assertTrue(result.isFileCapReached());
    }

    @Test
    void scanEvictsFromCacheWhenCapExceeded() throws IOException {
        long smallCache = 40;
        FolderScanner capped = new FolderScanner(fileReader, matchService, 100, smallCache);

        Files.writeString(tempDir.resolve("a.txt"), "aaaaaaaaaa");
        Files.writeString(tempDir.resolve("b.txt"), "bbbbbbbbbb");
        Files.writeString(tempDir.resolve("c.txt"), "cccccccccc");

        ScanResult result = capped.scan(tempDir, null);

        assertEquals(3, result.getFilesScanned());

        long cachedCount = result.getEntries().stream()
                .filter(e -> !e.isDirectory() && !e.isSkipped() && e.getContent() != null)
                .count();
        long uncachedCount = result.getEntries().stream()
                .filter(e -> !e.isDirectory() && !e.isSkipped() && e.getContent() == null)
                .count();

        assertTrue(cachedCount >= 1);
        assertTrue(uncachedCount >= 1);
    }

    @Test
    void matchFindsPatternInCachedContent() throws IOException {
        Files.writeString(tempDir.resolve("hello.txt"), "hello world");
        Files.writeString(tempDir.resolve("bye.txt"), "goodbye world");

        scanner.scan(tempDir, null);
        FolderMatchResult result = scanner.match("world", 0, null);

        assertEquals(2, result.getFilesMatched());
        assertEquals(2, result.getTotalMatches());
    }

    @Test
    void matchRerunsWithoutRereadingFiles() throws IOException {
        Files.writeString(tempDir.resolve("data.txt"), "abc 123 def 456");

        scanner.scan(tempDir, null);

        FolderMatchResult first = scanner.match("\\d+", 0, null);
        assertEquals(2, first.getTotalMatches());

        FolderMatchResult second = scanner.match("[a-z]+", 0, null);
        assertEquals(2, second.getTotalMatches());
    }

    @Test
    void matchIncludesErrorResultsForInvalidRegex() throws IOException {
        Files.writeString(tempDir.resolve("file.txt"), "hello");
        scanner.scan(tempDir, null);

        FolderMatchResult result = scanner.match("[invalid", 0, null);

        assertEquals(0, result.getFilesMatched());
        assertEquals(1, result.getFileResults().size());
        assertTrue(result.getFileResults().get(0).getMatchResult().isError());
    }

    @Test
    void matchReportsRereadFailure() throws IOException {
        long tinyCache = 2;
        FolderScanner capped = new FolderScanner(fileReader, matchService, 100, tinyCache);

        Files.writeString(tempDir.resolve("a.txt"), "hello world");

        capped.scan(tempDir, null);

        ScannedFile entry = capped.scan(tempDir, null).getEntries().stream()
                .filter(e -> !e.isDirectory())
                .findFirst()
                .orElseThrow();
        assertEquals(null, entry.getContent());

        Files.delete(tempDir.resolve("a.txt"));

        FolderMatchResult result = capped.match("hello", 0, null);

        assertTrue(result.getFileResults().get(0).isReadError());
    }

    @Test
    void matchRecordsLineOfEachMatch() throws IOException {
        Files.writeString(tempDir.resolve("pets.txt"), "cat\r\ndog\r\ncat\n");
        scanner.scan(tempDir, null);

        FileMatchResult file = scanner.match("cat", 0, null).getFileResults().get(0);

        assertEquals(2, file.getMatchResult().getMatches().size());
        assertEquals(1, file.getMatchLine(0));
        assertEquals(3, file.getMatchLine(1));
    }

    @Test
    void matchRecordsLinesForFileRereadFromDisk() throws IOException {
        FolderScanner capped = new FolderScanner(fileReader, matchService, 100, 1);
        Files.writeString(tempDir.resolve("a.txt"), "x\ny\ncat");

        ScannedFile entry = capped.scan(tempDir, null).getEntries().get(0);
        assertEquals(null, entry.getContent());

        FileMatchResult file = capped.match("cat", 0, null).getFileResults().get(0);

        assertEquals(3, file.getMatchLine(0));
    }

    @Test
    void matchThrowsIfNoScanRun() {
        assertThrows(IllegalStateException.class, () -> scanner.match("test", 0, null));
    }

    @Test
    void matchReportsProgress() throws IOException {
        Files.writeString(tempDir.resolve("a.txt"), "a");
        Files.writeString(tempDir.resolve("b.txt"), "b");

        scanner.scan(tempDir, null);

        List<Integer> progress = new ArrayList<>();
        scanner.match("a", 0, (scanned, total) -> progress.add(scanned));

        assertEquals(List.of(1, 2), progress);
    }

    @Test
    void cancelStopsScanPromptly() throws Exception {
        for (int i = 0; i < 100; i++) {
            Files.writeString(tempDir.resolve("file" + i + ".txt"), "content " + i);
        }

        List<Integer> progress = new ArrayList<>();
        AtomicBoolean scanDone = new AtomicBoolean(false);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch cancelCalled = new CountDownLatch(1);

        Thread scanThread = new Thread(() -> {
            scanner.scan(tempDir, (scanned, total) -> {
                progress.add(scanned);
                if (scanned == 1) {
                    started.countDown();
                    try {
                        cancelCalled.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            });
            scanDone.set(true);
        });

        scanThread.start();
        started.await();
        scanner.cancel();
        cancelCalled.countDown();
        scanThread.join(5000);

        assertTrue(scanDone.get());
        assertTrue(progress.size() < 100);
    }

    @Test
    void cancelStopsMatchPromptly() throws Exception {
        for (int i = 0; i < 100; i++) {
            Files.writeString(tempDir.resolve("file" + i + ".txt"), "content " + i);
        }

        scanner.scan(tempDir, null);

        List<Integer> progress = new ArrayList<>();
        AtomicBoolean matchDone = new AtomicBoolean(false);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch cancelCalled = new CountDownLatch(1);

        Thread matchThread = new Thread(() -> {
            scanner.match("content", 0, (scanned, total) -> {
                progress.add(scanned);
                if (scanned == 1) {
                    started.countDown();
                    try {
                        cancelCalled.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            });
            matchDone.set(true);
        });

        matchThread.start();
        started.await();
        scanner.cancel();
        cancelCalled.countDown();
        matchThread.join(5000);

        assertTrue(matchDone.get());
        assertTrue(progress.size() < 100);
    }

    @Test
    void constructorRejectsNullFileReader() {
        assertThrows(IllegalArgumentException.class, () -> new FolderScanner(null, matchService));
    }

    @Test
    void constructorRejectsNullMatchService() {
        assertThrows(IllegalArgumentException.class, () -> new FolderScanner(fileReader, null));
    }

    @Test
    void scanRejectsNullFolder() {
        assertThrows(IllegalArgumentException.class, () -> scanner.scan(null, null));
    }

    @Test
    void matchWithEmptyPatternReturnsNoMatches() throws IOException {
        Files.writeString(tempDir.resolve("file.txt"), "hello");
        scanner.scan(tempDir, null);

        FolderMatchResult result = scanner.match("", 0, null);

        assertEquals(0, result.getFilesMatched());
    }

    @Test
    void scanSortsEntriesAlphabetically() throws IOException {
        Files.writeString(tempDir.resolve("zebra.txt"), "z");
        Files.writeString(tempDir.resolve("apple.txt"), "a");
        Files.writeString(tempDir.resolve("mango.txt"), "m");

        ScanResult result = scanner.scan(tempDir, null);

        List<String> names = result.getEntries().stream()
                .map(e -> e.getRelativePath().getFileName().toString())
                .toList();
        assertEquals(List.of("apple.txt", "mango.txt", "zebra.txt"), names);
    }

    @Test
    void scanSkipsJunctionReportedAsOther() throws IOException {
        Path junctionTarget = tempDir.resolve("junction_target");
        Files.createDirectory(junctionTarget);
        Files.writeString(junctionTarget.resolve("inside.txt"), "looped");
        Files.writeString(tempDir.resolve("normal.txt"), "hello");

        FileAttributeReader fakeReader = path -> {
            BasicFileAttributes real = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (path.getFileName().toString().equals("junction_target")) {
                return junctionAttributes(real);
            }
            return real;
        };

        FolderScanner junctionScanner = new FolderScanner(
                fileReader, matchService, FolderScanner.DEFAULT_FILE_CAP, DEFAULT_CACHE_BYTES, fakeReader);

        ScanResult result = junctionScanner.scan(tempDir, null);

        ScannedFile junction = result.getEntries().stream()
                .filter(e -> e.getRelativePath().toString().contains("junction_target"))
                .findFirst()
                .orElseThrow();
        assertEquals(SkipReason.SYMLINK, junction.getSkipReason());
        assertTrue(junction.isSkipped());

        boolean walkedInside = result.getEntries().stream()
                .anyMatch(e -> e.getRelativePath().toString().contains("inside.txt"));
        assertFalse(walkedInside);
    }

    /**
     * Returns attributes mimicking a Windows NTFS junction:
     * isSymbolicLink=false, isOther=true, isDirectory=true.
     *
     * @param real the real attributes to delegate size/time to
     * @return fake junction attributes
     */
    private static BasicFileAttributes junctionAttributes(BasicFileAttributes real) {
        return new BasicFileAttributes() {
            @Override
            public FileTime lastModifiedTime() {
                return real.lastModifiedTime();
            }

            @Override
            public FileTime lastAccessTime() {
                return real.lastAccessTime();
            }

            @Override
            public FileTime creationTime() {
                return real.creationTime();
            }

            @Override
            public boolean isRegularFile() {
                return false;
            }

            @Override
            public boolean isDirectory() {
                return true;
            }

            @Override
            public boolean isSymbolicLink() {
                return false;
            }

            @Override
            public boolean isOther() {
                return true;
            }

            @Override
            public long size() {
                return real.size();
            }

            @Override
            public Object fileKey() {
                return real.fileKey();
            }
        };
    }

    private static final long DEFAULT_CACHE_BYTES = FolderScanner.DEFAULT_CACHE_CAP_BYTES;
}
