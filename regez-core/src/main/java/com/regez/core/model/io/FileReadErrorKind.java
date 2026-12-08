package com.regez.core.model.io;

/**
 * Purpose: Categorizes the reason a file read failed, so
 *          callers can branch on structured types instead
 *          of parsing error message strings.
 */
public enum FileReadErrorKind {
    BINARY,
    OVER_SIZE_LIMIT,
    NOT_FOUND,
    IO_ERROR
}
