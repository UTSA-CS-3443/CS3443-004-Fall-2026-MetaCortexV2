/* *************************************************
 *  Purpose: Parses every FXML file under the app's
 *           main resources as XML so a malformed
 *           file fails the build instead of
 *           crashing the app at startup.
 ************************************************* */

package com.regez.regezapp;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

class FxmlWellFormedTest {
    // Surefire runs each module's tests with the module directory as the working directory.
    private static final Path MAIN_RESOURCES = Path.of("src", "main", "resources");
    private static final String FXML_EXTENSION = ".fxml";

    /**
     * Guards against a wrong resource path or extension making the per-file checks vacuous.
     *
     * @throws IOException if the resources directory cannot be walked
     */
    @Test
    void atLeastOneFxmlFileIsDiscovered() throws IOException {
        assertFalse(
                findFxmlFiles().isEmpty(),
                "No " + FXML_EXTENSION + " files found under " + MAIN_RESOURCES.toAbsolutePath());
    }

    /**
     * Creates one test per discovered FXML file, so a failure names the offending file.
     *
     * @return a well-formedness test for each FXML file
     * @throws IOException if the resources directory cannot be walked
     */
    @TestFactory
    Stream<DynamicTest> everyFxmlFileIsWellFormedXml() throws IOException {
        return findFxmlFiles().stream()
                .map(fxmlFile -> DynamicTest.dynamicTest(
                        MAIN_RESOURCES.relativize(fxmlFile).toString(), () -> assertWellFormed(fxmlFile)));
    }

    /**
     * Finds every FXML file under the main resources directory.
     *
     * @return the FXML file paths in a stable order
     * @throws IOException if the resources directory cannot be walked
     */
    private static List<Path> findFxmlFiles() throws IOException {
        try (Stream<Path> paths = Files.walk(MAIN_RESOURCES)) {
            return paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(FXML_EXTENSION))
                    .sorted()
                    .toList();
        }
    }

    /**
     * Fails the test if the file is not well-formed XML.
     *
     * @param fxmlFile the FXML file to parse
     * @throws IOException if the file cannot be read
     * @throws ParserConfigurationException if the JDK cannot supply a SAX parser
     */
    private static void assertWellFormed(Path fxmlFile) throws IOException, ParserConfigurationException {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            // Without this the parser accepts fx:id on a file that never declares xmlns:fx,
            // which FXMLLoader rejects.
            factory.setNamespaceAware(true);
            SAXParser parser = factory.newSAXParser();
            parser.parse(fxmlFile.toFile(), new DefaultHandler());
        } catch (SAXException e) {
            fail(fxmlFile + " is not well-formed XML: " + e.getMessage(), e);
        }
    }
}
