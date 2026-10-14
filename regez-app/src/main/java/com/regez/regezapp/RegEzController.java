package com.regez.regezapp;

import javafx.fxml.FXML;
import javafx.scene.control.Label;

public class RegEzController {
    @FXML
    private Label welcomeText;

    @FXML
    protected void onHelloButtonClick() {
        welcomeText.setText("Welcome to JavaFX Application!");
    }
}
