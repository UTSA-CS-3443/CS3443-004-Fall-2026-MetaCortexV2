module regez.core {
    requires com.google.gson;

    exports com.regez.core.model.matching;
    exports com.regez.core.model.scanning;
    exports com.regez.core.model.storage;
    exports com.regez.core.model.grading;
    exports com.regez.core.model.content;
    exports com.regez.core.model.io;
    exports com.regez.core.model.tutorial;

    // Gson reads and writes the private JSON model classes reflectively.
    opens com.regez.core.model.storage to
            com.google.gson;
}
