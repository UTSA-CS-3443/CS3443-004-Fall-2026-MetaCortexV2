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

public class RegEzApplication extends Application {
    private static final double DEFAULT_WIDTH = 1280;
    private static final double DEFAULT_HEIGHT = 800;
    private static final double MIN_WIDTH = 1024;
    private static final double MIN_HEIGHT = 640;
    private static final double FONT_SIZE = 14;
    private static final List<String> FONTS =
            List.of("Inter-Regular.ttf", "Inter-Bold.ttf", "JetBrainsMono-Regular.ttf", "JetBrainsMono-Bold.ttf");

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
