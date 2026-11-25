module regez.core {
    requires com.google.gson;

    exports com.regez.core.matching;
    exports com.regez.core.scanning;
    exports com.regez.core.storage;
    exports com.regez.core.grading;
    exports com.regez.core.content;
    exports com.regez.core.io;
    exports com.regez.core.tutorial;

    // Gson reads and writes the private JSON model classes reflectively.
    opens com.regez.core.storage to
            com.google.gson;
}
