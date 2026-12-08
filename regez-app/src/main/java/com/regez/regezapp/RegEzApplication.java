/* *************************************************
 *  Purpose: The JavaFX application. Loads the
 *           bundled fonts, the shell screen and its
 *           theme, and shows the main window.
 ************************************************* */

package com.regez.regezapp;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;

/**
 * Opens the main window on the shell screen, which hosts every other
 * screen. The window starts at a default size, shrunk to fit the screen,
 * and has a minimum size.
 */
public class RegEzApplication extends Application {
    private static final double DEFAULT_WIDTH = 1280;
    private static final double DEFAULT_HEIGHT = 800;
    private static final double MIN_WIDTH = 1024;
    private static final double MIN_HEIGHT = 640;
    private static final double FONT_SIZE = 14;
    private static final List<String> FONTS =
            List.of("Inter-Regular.ttf", "Inter-Bold.ttf", "JetBrainsMono-Regular.ttf", "JetBrainsMono-Bold.ttf");

    /**
     * Loads the fonts and the shell screen, then shows the window.
     *
     * @param stage the primary stage JavaFX provides
     * @throws IOException if the shell FXML or a font cannot be read
     * @throws IllegalStateException if a bundled font is missing or invalid
     */
    @Override
    public void start(Stage stage) throws IOException {
        loadFonts();

        FXMLLoader fxmlLoader = new FXMLLoader(RegEzApplication.class.getResource("shell/shell.fxml"));
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(
                fxmlLoader.load(),
                Math.min(DEFAULT_WIDTH, screen.getWidth()),
                Math.min(DEFAULT_HEIGHT, screen.getHeight()));
        scene.getStylesheets()
                .add(RegEzApplication.class.getResource("shell/theme-light.css").toExternalForm());

        stage.setTitle("RegEz");
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        stage.setScene(scene);
        stage.show();
    }

    /**
     * Registers the bundled fonts with JavaFX so the stylesheet can use
     * them by name. Fails at startup rather than falling back to a system
     * font, so a packaging mistake is caught at once.
     *
     * @throws IOException if a font file cannot be read
     * @throws IllegalStateException if a font is missing or cannot be loaded
     */
    private void loadFonts() throws IOException {
        for (String file : FONTS) {
            try (InputStream in = RegEzApplication.class.getResourceAsStream("fonts/" + file)) {
                if (in == null || Font.loadFont(in, FONT_SIZE) == null) {
                    throw new IllegalStateException("Could not load font " + file);
                }
            }
        }
    }
}
