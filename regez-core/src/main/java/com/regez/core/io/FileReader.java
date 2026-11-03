package com.regez.core.io;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Purpose: Reads a single text file safely for the RegEz
 *          application. Decodes as UTF-8 with fallback to
 *          ISO-8859-1, strips a leading BOM, rejects binary
 *          files, enforces a 2 MB size limit, and builds a
 *          line index.
 */
public class FileReader {

    private static final long MAX_FILE_SIZE = 2L * 1024 * 1024;
    private static final int BINARY_CHECK_SIZE = 8 * 1024;
    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    /**
     * Reads and decodes the file at the given path.
     *
     * @param path the file to read
     * @return a FileReadResult with the content and line index,
     *         or an error message if the file cannot be read
     * @throws IllegalArgumentException if path is null
     */
    public FileReadResult readFile(Path path) {
        if (path == null) {
            throw new IllegalArgumentException("Path must not be null");
        }
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            return FileReadResult.error("File not found: " + path, FileReadErrorKind.NOT_FOUND);
        }

        long size;
        try {
            size = Files.size(path);
        } catch (IOException e) {
            return FileReadResult.error("Cannot read file: " + path + " (" + e.getMessage() + ")");
        }
        if (size > MAX_FILE_SIZE) {
            return FileReadResult.error("File exceeds the 2 MB size limit", FileReadErrorKind.OVER_SIZE_LIMIT);
        }

        byte[] raw;
        try {
            raw = Files.readAllBytes(path);
        } catch (IOException e) {
            return FileReadResult.error("Cannot read file: " + path + " (" + e.getMessage() + ")");
        }

        if (raw.length > MAX_FILE_SIZE) {
            return FileReadResult.error("File exceeds the 2 MB size limit", FileReadErrorKind.OVER_SIZE_LIMIT);
        }

        if (containsNul(raw)) {
            return FileReadResult.error("File appears to be binary", FileReadErrorKind.BINARY);
        }

        byte[] decoded = stripBom(raw);
        String content = decode(decoded);
        int[] lineStarts = buildLineIndex(content);

        return FileReadResult.success(content, lineStarts);
    }

    /**
     * Checks for NUL bytes in the first BINARY_CHECK_SIZE bytes.
     *
     * @param raw the raw file bytes
     * @return true if a NUL byte is found
     */
    private boolean containsNul(byte[] raw) {
        int limit = Math.min(raw.length, BINARY_CHECK_SIZE);
        for (int i = 0; i < limit; i++) {
            if (raw[i] == 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Strips a leading UTF-8 BOM if present.
     *
     * @param raw the raw file bytes
     * @return the bytes without a leading BOM
     */
    private byte[] stripBom(byte[] raw) {
        if (raw.length >= UTF8_BOM.length && raw[0] == UTF8_BOM[0] && raw[1] == UTF8_BOM[1] && raw[2] == UTF8_BOM[2]) {
            byte[] stripped = new byte[raw.length - UTF8_BOM.length];
            System.arraycopy(raw, UTF8_BOM.length, stripped, 0, stripped.length);
            return stripped;
        }
        return raw;
    }

    /**
     * Decodes bytes as UTF-8 with REPORT error action, falling
     * back to ISO-8859-1 on encoding errors.
     *
     * @param bytes the bytes to decode
     * @return the decoded string
     */
    private String decode(byte[] bytes) {
        CharsetDecoder utf8 = StandardCharsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            CharBuffer result = utf8.decode(ByteBuffer.wrap(bytes));
            return result.toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, StandardCharsets.ISO_8859_1);
        }
    }

    /**
     * Builds a line index by scanning for line breaks.
     * Treats \r\n, \n, and \r each as one line break.
     *
     * @param content the decoded text
     * @return an array of character offsets where each line begins
     */
    private int[] buildLineIndex(String content) {
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        int length = content.length();
        for (int i = 0; i < length; i++) {
            char ch = content.charAt(i);
            if (ch == '\r') {
                if (i + 1 < length && content.charAt(i + 1) == '\n') {
                    i++;
                }
                if (i + 1 < length) {
                    starts.add(i + 1);
                }
            } else if (ch == '\n') {
                if (i + 1 < length) {
                    starts.add(i + 1);
                }
            }
        }
        return starts.stream().mapToInt(Integer::intValue).toArray();
    }
}
