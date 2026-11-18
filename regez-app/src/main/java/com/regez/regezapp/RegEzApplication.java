package com.regez.regezapp;

import java.io.IOException;
import java.io.InputStream;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.List;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;

public class RegEzApplication extends Application {
    private static final Logger LOG = System.getLogger(RegEzApplication.class.getName());
    private static final String APP_TITLE = "RegEz";
    private static final String STARTUP_ERROR_HEADER = "RegEz could not start";
    private static final double DEFAULT_WIDTH = 1280;
    private static final double DEFAULT_HEIGHT = 800;
    private static final double MIN_WIDTH = 1024;
    private static final double MIN_HEIGHT = 640;
    private static final double FONT_SIZE = 14;
    private static final List<String> FONTS =
            List.of("Inter-Regular.ttf", "Inter-Bold.ttf", "JetBrainsMono-Regular.ttf", "JetBrainsMono-Bold.ttf");

    /**
     * Opens the main window. If startup fails, logs the error and shows a
     * dialog naming the cause before exiting, instead of exiting silently.
     *
     * @param stage the primary stage supplied by JavaFX
     */
    @Override
    public void start(Stage stage) {
        try {
            showMainWindow(stage);
        } catch (IOException | RuntimeException e) {
            // Last-resort handler at the entry point: any failure here would
            // otherwise only reach stderr, several wrappers deep.
            LOG.log(Level.ERROR, "RegEz could not start", e);
            showStartupError(e);
            Platform.exit();
        }
    }

    /**
     * Loads the fonts and the shell, then shows the main window.
     *
     * @param stage the primary stage supplied by JavaFX
     * @throws IOException if a font or the shell FXML cannot be loaded
     */
    private void showMainWindow(Stage stage) throws IOException {
        loadFonts();

        FXMLLoader fxmlLoader = new FXMLLoader(RegEzApplication.class.getResource("shell/shell.fxml"));
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(
                fxmlLoader.load(),
                Math.min(DEFAULT_WIDTH, screen.getWidth()),
                Math.min(DEFAULT_HEIGHT, screen.getHeight()));
        scene.getStylesheets()
                .add(RegEzApplication.class.getResource("shell/theme-light.css").toExternalForm());

        stage.setTitle(APP_TITLE);
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        stage.setScene(scene);
        stage.show();
    }

    /**
     * Shows a blocking dialog explaining that startup failed.
     *
     * @param error the exception that stopped startup
     */
    private static void showStartupError(Throwable error) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(APP_TITLE);
        alert.setHeaderText(STARTUP_ERROR_HEADER);
        alert.setContentText(StartupFailure.describe(error));
        alert.showAndWait();
    }

    /**
     * Registers the bundled fonts so the stylesheet can use them.
     *
     * @throws IOException if a font file cannot be read
     * @throws IllegalStateException if a font is missing or JavaFX rejects it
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
