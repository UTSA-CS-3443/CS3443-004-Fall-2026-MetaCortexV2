package edu.utsa.cs3443.regez;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("RegEz");
        stage.setScene(new Scene(new StackPane(), 1100, 700));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
