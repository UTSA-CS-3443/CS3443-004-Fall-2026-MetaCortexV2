module com.regez.regezapp {
    requires javafx.controls;
    requires javafx.fxml;
    requires regez.core;
    requires org.fxmisc.richtext;
    requires org.fxmisc.flowless;
    // RichTextFX returns ReactFX types (LiveList, Val) from its API. ReactFX has
    // no module name of its own, so Java derives "reactfx" from the jar's filename.
    requires reactfx;

    opens com.regez.regezapp to
            javafx.fxml;
    opens com.regez.regezapp.controller to
            javafx.fxml;
    opens com.regez.regezapp.shell to
            javafx.fxml;
    opens com.regez.regezapp.workspace to
            javafx.fxml;
    opens com.regez.regezapp.tutorial to
            javafx.fxml;
    opens com.regez.regezapp.welcome to
            javafx.fxml;
    opens com.regez.regezapp.reference to
            javafx.fxml;

    exports com.regez.regezapp;
    exports com.regez.regezapp.controller;
}
