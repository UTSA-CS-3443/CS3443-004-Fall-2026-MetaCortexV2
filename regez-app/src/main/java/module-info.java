module com.regez.regezapp {
    requires javafx.controls;
    requires javafx.fxml;
    requires regez.core;

    opens com.regez.regezapp to
            javafx.fxml;

    exports com.regez.regezapp;
}
