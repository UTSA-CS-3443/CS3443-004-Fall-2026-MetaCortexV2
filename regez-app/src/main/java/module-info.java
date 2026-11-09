module com.regez.regezapp {
    requires javafx.controls;
    requires javafx.fxml;
    requires regez.core;
    requires org.fxmisc.richtext;
    requires org.fxmisc.flowless;

    opens com.regez.regezapp to
            javafx.fxml;
    opens com.regez.regezapp.shell to
            javafx.fxml;
    opens com.regez.regezapp.workspace to
            javafx.fxml;

    exports com.regez.regezapp;
    exports com.regez.regezapp.workspace;
}
