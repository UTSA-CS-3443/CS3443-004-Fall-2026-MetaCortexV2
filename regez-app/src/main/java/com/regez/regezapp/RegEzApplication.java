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
    private static final List<String> FONTS =
            List.of("Inter-Regular.ttf", "Inter-Bold.ttf", "JetBrainsMono-Regular.ttf", "JetBrainsMono-Bold.ttf");

    @Override
    public void start(Stage stage) throws IOException {
        loadFonts();

        FXMLLoader fxmlLoader = new FXMLLoader(RegEzApplication.class.getResource("shell/shell.fxml"));
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene =
                new Scene(fxmlLoader.load(), Math.min(1280, screen.getWidth()), Math.min(800, screen.getHeight()));
        scene.getStylesheets()
                .add(RegEzApplication.class.getResource("shell/theme-light.css").toExternalForm());

        stage.setTitle("RegEz");
        stage.setMinWidth(1024);
        stage.setMinHeight(640);
        stage.setScene(scene);
        stage.show();
    }

    private void loadFonts() throws IOException {
        for (String file : FONTS) {
            try (InputStream in = RegEzApplication.class.getResourceAsStream("fonts/" + file)) {
                if (in == null || Font.loadFont(in, 14) == null) {
                    throw new IllegalStateException("Could not load font " + file);
                }
            }
        }
    }
}
