package com.regez.core.model.io;

import java.util.Arrays;

/**
 * Purpose: Immutable result of reading a file via FileReader.
 *          Holds either the decoded text content with a line
 *          index, or an error message explaining the failure.
 */
public class FileReadResult {

    private final String content;
    private final int[] lineStarts;
    private final String errorMessage;
    private final FileReadErrorKind errorKind;

    private FileReadResult(String content, int[] lineStarts, String errorMessage, FileReadErrorKind errorKind) {
        this.content = content;
        this.lineStarts = lineStarts;
        this.errorMessage = errorMessage;
        this.errorKind = errorKind;
    }

    /**
     * Creates a successful result with decoded content and line index.
     *
     * @param content the decoded file text
     * @param lineStarts character offsets where each line begins
     * @return a success result
     * @throws IllegalArgumentException if content is null, lineStarts is
     *         null or empty, or lineStarts[0] is not 0
     */
    public static FileReadResult success(String content, int[] lineStarts) {
        if (content == null) {
            throw new IllegalArgumentException("Content must not be null");
        }
        if (lineStarts == null || lineStarts.length == 0) {
            throw new IllegalArgumentException("Line starts must not be null or empty");
        }
        if (lineStarts[0] != 0) {
            throw new IllegalArgumentException("First line must start at offset 0");
        }
        return new FileReadResult(content, Arrays.copyOf(lineStarts, lineStarts.length), null, null);
    }

    /**
     * Creates an error result with the given message.
     *
     * @param errorMessage description of the failure
     * @return an error result
     * @throws IllegalArgumentException if errorMessage is null or blank
     */
    public static FileReadResult error(String errorMessage) {
        if (errorMessage == null || errorMessage.isBlank()) {
            throw new IllegalArgumentException("Error message must not be null or blank");
        }
        return new FileReadResult(null, null, errorMessage, FileReadErrorKind.IO_ERROR);
    }

    /**
     * Creates an error result with the given message and kind.
     *
     * @param errorMessage description of the failure
     * @param kind the structured error category
     * @return an error result
     * @throws IllegalArgumentException if errorMessage is null or blank,
     *         or kind is null
     */
    public static FileReadResult error(String errorMessage, FileReadErrorKind kind) {
        if (errorMessage == null || errorMessage.isBlank()) {
            throw new IllegalArgumentException("Error message must not be null or blank");
        }
        if (kind == null) {
            throw new IllegalArgumentException("Error kind must not be null");
        }
        return new FileReadResult(null, null, errorMessage, kind);
    }

    /**
     * Returns whether this result represents a read failure.
     *
     * @return true if the read failed
     */
    public boolean isError() {
        return errorMessage != null;
    }

    /**
     * Returns the decoded file content, or null if this is an error result.
     *
     * @return the file content
     */
    public String getContent() {
        return content;
    }

    /**
     * Returns a copy of the line-start offsets, or null if this is an error result.
     *
     * @return the line-start offsets
     */
    public int[] getLineStarts() {
        return lineStarts == null ? null : Arrays.copyOf(lineStarts, lineStarts.length);
    }

    /**
     * Returns the number of lines, or 0 if this is an error result.
     *
     * @return the line count
     */
    public int getLineCount() {
        return lineStarts == null ? 0 : lineStarts.length;
    }

    /**
     * Returns the error message, or null if this is a success result.
     *
     * @return the error message
     */
    public String getErrorMessage() {
        return errorMessage;
    }

    /**
     * Returns the structured error category, or null if this is
     * a success result.
     *
     * @return the error kind
     */
    public FileReadErrorKind getErrorKind() {
        return errorKind;
    }
}
