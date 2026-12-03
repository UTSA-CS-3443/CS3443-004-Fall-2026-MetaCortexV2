package com.regez.core.model.io;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Purpose: Tests for FileReader covering UTF-8, ISO-8859-1
 *          fallback, BOM stripping, binary rejection, size
 *          limits, line index building, and error cases.
 */
class FileReaderTest {

    @TempDir
    Path tempDir;

    private FileReader reader;

    @BeforeEach
    void setUp() {
        reader = new FileReader();
    }

    @Test
    void cleanUtf8FileReadsSuccessfully() throws IOException {
        Path file = tempDir.resolve("utf8.txt");
        Files.writeString(file, "Hello, world!\nSecond line\n");

        FileReadResult result = reader.readFile(file);

        assertFalse(result.isError());
        assertEquals("Hello, world!\nSecond line\n", result.getContent());
        assertEquals(2, result.getLineCount());
        assertArrayEquals(new int[] {0, 14}, result.getLineStarts());
    }

    @Test
    void latin1FileFallsBackToIso88591() throws IOException {
        Path file = tempDir.resolve("latin1.txt");
        byte[] latin1 = "café".getBytes(Charset.forName("ISO-8859-1"));
        Files.write(file, latin1);

        FileReadResult result = reader.readFile(file);

        assertFalse(result.isError());
        assertEquals("café", result.getContent());
    }

    @Test
    void latin1WithInvalidUtf8BytesFallsBack() throws IOException {
        Path file = tempDir.resolve("invalid-utf8.txt");
        Files.write(file, new byte[] {0x48, 0x69, (byte) 0xFE, (byte) 0xFF});

        FileReadResult result = reader.readFile(file);

        assertFalse(result.isError());
        assertEquals(4, result.getContent().length());
    }

    @Test
    void utf8BomIsStripped() throws IOException {
        Path file = tempDir.resolve("bom.txt");
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] text = "BOM content".getBytes(StandardCharsets.UTF_8);
        byte[] combined = new byte[bom.length + text.length];
        System.arraycopy(bom, 0, combined, 0, bom.length);
        System.arraycopy(text, 0, combined, bom.length, text.length);
        Files.write(file, combined);

        FileReadResult result = reader.readFile(file);

        assertFalse(result.isError());
        assertEquals("BOM content", result.getContent());
    }

    @Test
    void binaryFileWithNulByteIsRejected() throws IOException {
        Path file = tempDir.resolve("binary.bin");
        byte[] data = new byte[] {0x48, 0x65, 0x6C, 0x00, 0x6F};
        Files.write(file, data);

        FileReadResult result = reader.readFile(file);

        assertTrue(result.isError());
        assertTrue(result.getErrorMessage().contains("binary"));
    }

    @Test
    void nulByteBeyond8kbIsNotDetected() throws IOException {
        Path file = tempDir.resolve("late-nul.txt");
        byte[] data = new byte[9000];
        java.util.Arrays.fill(data, (byte) 'a');
        data[8500] = 0x00;
        Files.write(file, data);

        FileReadResult result = reader.readFile(file);

        assertFalse(result.isError());
    }

    @Test
    void oversizedFileIsRejected() throws IOException {
        Path file = tempDir.resolve("big.txt");
        byte[] data = new byte[2 * 1024 * 1024 + 1];
        java.util.Arrays.fill(data, (byte) 'a');
        Files.write(file, data);

        FileReadResult result = reader.readFile(file);

        assertTrue(result.isError());
        assertTrue(result.getErrorMessage().contains("2 MB"));
    }

    @Test
    void exactlyTwoMbFileIsAccepted() throws IOException {
        Path file = tempDir.resolve("exact-2mb.txt");
        byte[] data = new byte[2 * 1024 * 1024];
        java.util.Arrays.fill(data, (byte) 'a');
        Files.write(file, data);

        FileReadResult result = reader.readFile(file);

        assertFalse(result.isError());
    }

    @Test
    void mixedLineEndingsProduceCorrectLineIndex() throws IOException {
        Path file = tempDir.resolve("mixed.txt");
        String content = "line1\r\nline2\nline3\rline4";
        Files.writeString(file, content);

        FileReadResult result = reader.readFile(file);

        assertFalse(result.isError());
        assertEquals(4, result.getLineCount());
        assertArrayEquals(new int[] {0, 7, 13, 19}, result.getLineStarts());
    }

    @Test
    void emptyFileReturnsEmptyContentOneLine() throws IOException {
        Path file = tempDir.resolve("empty.txt");
        Files.writeString(file, "");

        FileReadResult result = reader.readFile(file);

        assertFalse(result.isError());
        assertEquals("", result.getContent());
        assertEquals(1, result.getLineCount());
        assertArrayEquals(new int[] {0}, result.getLineStarts());
    }

    @Test
    void fileNotFoundReturnsError() {
        Path missing = tempDir.resolve("no-such-file.txt");

        FileReadResult result = reader.readFile(missing);

        assertTrue(result.isError());
        assertTrue(result.getErrorMessage().contains("not found"));
    }

    @Test
    void directoryReturnsError() {
        FileReadResult result = reader.readFile(tempDir);

        assertTrue(result.isError());
        assertTrue(result.getErrorMessage().contains("not found"));
    }

    @Test
    void errorResultHasNullContent() {
        Path missing = tempDir.resolve("nope.txt");

        FileReadResult result = reader.readFile(missing);

        assertTrue(result.isError());
        assertNull(result.getContent());
        assertNull(result.getLineStarts());
        assertEquals(0, result.getLineCount());
    }

    @Test
    void singleLineNoTrailingNewline() throws IOException {
        Path file = tempDir.resolve("single.txt");
        Files.writeString(file, "just one line");

        FileReadResult result = reader.readFile(file);

        assertFalse(result.isError());
        assertEquals(1, result.getLineCount());
        assertEquals("just one line", result.getContent());
    }

    @Test
    void crlfCountsAsOneLineBreak() throws IOException {
        Path file = tempDir.resolve("crlf.txt");
        Files.writeString(file, "a\r\nb\r\nc");

        FileReadResult result = reader.readFile(file);

        assertFalse(result.isError());
        assertEquals(3, result.getLineCount());
        assertArrayEquals(new int[] {0, 3, 6}, result.getLineStarts());
    }

    @Test
    void readFileNullPathThrows() {
        assertThrows(IllegalArgumentException.class, () -> reader.readFile(null));
    }

    @Test
    void successNullContentThrows() {
        assertThrows(IllegalArgumentException.class, () -> FileReadResult.success(null, new int[] {0}));
    }

    @Test
    void successNullLineStartsThrows() {
        assertThrows(IllegalArgumentException.class, () -> FileReadResult.success("text", null));
    }

    @Test
    void successEmptyLineStartsThrows() {
        assertThrows(IllegalArgumentException.class, () -> FileReadResult.success("text", new int[0]));
    }

    @Test
    void successLineStartsNotStartingAtZeroThrows() {
        assertThrows(IllegalArgumentException.class, () -> FileReadResult.success("text", new int[] {5}));
    }

    @Test
    void errorNullMessageThrows() {
        assertThrows(IllegalArgumentException.class, () -> FileReadResult.error(null));
    }

    @Test
    void errorBlankMessageThrows() {
        assertThrows(IllegalArgumentException.class, () -> FileReadResult.error("   "));
    }

    @Test
    void errorWithNullKindThrows() {
        assertThrows(IllegalArgumentException.class, () -> FileReadResult.error("something failed", null));
    }

    @Test
    void errorWithNullMessageAndKindThrows() {
        assertThrows(IllegalArgumentException.class, () -> FileReadResult.error(null, FileReadErrorKind.IO_ERROR));
    }

    @Test
    void binaryFileHasBinaryErrorKind() throws IOException {
        Path file = tempDir.resolve("bin.dat");
        Files.write(file, new byte[] {0x48, 0x00, 0x6C});

        FileReadResult result = reader.readFile(file);

        assertTrue(result.isError());
        assertEquals(FileReadErrorKind.BINARY, result.getErrorKind());
    }

    @Test
    void missingFileHasNotFoundErrorKind() {
        Path missing = tempDir.resolve("gone.txt");

        FileReadResult result = reader.readFile(missing);

        assertTrue(result.isError());
        assertEquals(FileReadErrorKind.NOT_FOUND, result.getErrorKind());
    }

    @Test
    void oversizedFileHasOverSizeLimitErrorKind() throws IOException {
        Path file = tempDir.resolve("huge.txt");
        byte[] data = new byte[2 * 1024 * 1024 + 1];
        java.util.Arrays.fill(data, (byte) 'a');
        Files.write(file, data);

        FileReadResult result = reader.readFile(file);

        assertTrue(result.isError());
        assertEquals(FileReadErrorKind.OVER_SIZE_LIMIT, result.getErrorKind());
    }
}
