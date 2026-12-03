package com.regez.core.model.scanning;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;

/**
 * Purpose: Abstracts reading file attributes so that
 *          platform-specific behavior (e.g. Windows
 *          junctions) can be simulated in tests.
 */
@FunctionalInterface
interface FileAttributeReader {

    /**
     * Reads basic file attributes without following links.
     *
     * @param path the path to read attributes for
     * @return the file attributes
     * @throws IOException if the attributes cannot be read
     */
    BasicFileAttributes readAttributes(Path path) throws IOException;
}
