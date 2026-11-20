/* *************************************************
 *  Purpose: Top-level controller that owns the tab
 *           bar, loads each screen's FXML, and creates
 *           the single Settings and PatternStore
 *           instances every screen shares.
 ************************************************* */

package com.regez.regezapp.shell;

import com.regez.core.storage.JsonPatternStore;
import com.regez.core.storage.JsonSettings;
import com.regez.core.storage.PatternStore;
import com.regez.core.storage.Settings;
import com.regez.core.storage.StorageLocation;
import com.regez.regezapp.welcome.WelcomeController;
import com.regez.regezapp.workspace.WorkspaceContract;
import com.regez.regezapp.workspace.WorkspaceController;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

public class ShellController {
    private static final PseudoClass ACTIVE = PseudoClass.getPseudoClass("active");
    private static final Logger LOG = System.getLogger(ShellController.class.getName());
    private static final String SCREEN_STYLE = "screen";
    private static final String SCREEN_TITLE_STYLE = "screen-title";
    private static final String SCREEN_NOTE_STYLE = "screen-note";
    private static final String UNAVAILABLE_MESSAGE =
            "The %s screen couldn't be opened. The other screens still work. Details are in the log.";

    @FXML
    private BorderPane root;

    @FXML
    private Button homeTab;

    @FXML
    private Button workspaceTab;

    @FXML
    private Button tutorialTab;

    @FXML
    private Button referenceTab;

    private Parent welcome;
    private Parent workspace;
    private Parent tutorial;
    private Parent reference;

    private WorkspaceContract workspaceContract;
    private WelcomeController welcomeController;

    @FXML
    private void initialize() {
        // One Settings and one PatternStore instance for every screen: two
        // instances on the same file would each overwrite the other's
        // changes, and a store only sees writes made through itself.
        Path storage = StorageLocation.defaultDirectory();
        Settings settings = new JsonSettings(storage.resolve(StorageLocation.SETTINGS_FILE));
        Optional<PatternStore> patternStore = openPatternStore(storage, settings);

        FXMLLoader welcomeLoader = loader("/com/regez/regezapp/welcome/welcome.fxml");
        welcome = loadWith(welcomeLoader);
        welcomeController = welcomeLoader.getController();
        welcomeController.setNavigation(this::showWorkspace, this::showTutorial, this::showReference);
        patternStore.ifPresent(welcomeController::setPatternStore);

        FXMLLoader workspaceLoader = loader("/com/regez/regezapp/workspace/workspace.fxml");
        workspace = loadWith(workspaceLoader);
        WorkspaceController controller = workspaceLoader.getController();
        controller.setSettings(settings);
        patternStore.ifPresent(controller::setPatternStore);
        workspaceContract = controller;
        welcomeController.setWorkspace(workspaceContract);

        // Welcome and Workspace are essential, so their failures stop startup.
        // Tutorial and Reference are not: a failure there shows a placeholder.
        tutorial = loadOptional("/com/regez/regezapp/tutorial/tutorial.fxml", "Tutorial");
        reference = loadOptional("/com/regez/regezapp/reference/reference.fxml", "Reference");
        showHome();
    }

    public WorkspaceContract getWorkspaceContract() {
        return workspaceContract;
    }

    /** Shows Welcome, refreshing its list so new saves appear (WS-52). */
    @FXML
    private void showHome() {
        welcomeController.refreshPatterns();
        show(welcome, homeTab);
    }

    @FXML
    private void showWorkspace() {
        show(workspace, workspaceTab);
    }

    @FXML
    private void showTutorial() {
        show(tutorial, tutorialTab);
    }

    @FXML
    private void showReference() {
        show(reference, referenceTab);
    }

    private void show(Parent screen, Button tab) {
        root.setCenter(screen);
        for (Button b : List.of(homeTab, workspaceTab, tutorialTab, referenceTab)) {
            b.pseudoClassStateChanged(ACTIVE, b == tab);
        }
    }

    /**
     * Opens the saved patterns file. A failure is logged rather than thrown
     * so the rest of the app still opens; Welcome then says the list is
     * unavailable.
     *
     * @param storage the app's storage folder
     * @param settings the shared settings, which record whether the
     *     examples were seeded
     * @return the store, or empty if the file could not be read or written
     */
    private static Optional<PatternStore> openPatternStore(Path storage, Settings settings) {
        Path file = storage.resolve(StorageLocation.PATTERNS_FILE);
        try {
            return Optional.of(new JsonPatternStore(file, settings));
        } catch (UncheckedIOException e) {
            LOG.log(Level.ERROR, "Could not open saved patterns file " + file, e);
            return Optional.empty();
        }
    }

    /**
     * Loads a non-essential screen, showing a placeholder if it fails so
     * the other screens still open.
     *
     * @param path the classpath location of the FXML file
     * @param screenName the screen's name as shown on its tab
     * @return the loaded screen, or a placeholder explaining it could not open
     */
    private Parent loadOptional(String path, String screenName) {
        return ScreenLoading.loadOrFallback(path, () -> load(path), () -> unavailableScreen(screenName), LOG);
    }

    /**
     * Builds the placeholder shown in place of a screen that failed to load.
     *
     * @param screenName the screen's name as shown on its tab
     * @return a screen with the name and a short explanation
     */
    private static Parent unavailableScreen(String screenName) {
        Label title = new Label(screenName);
        title.getStyleClass().add(SCREEN_TITLE_STYLE);
        Label note = new Label(String.format(UNAVAILABLE_MESSAGE, screenName));
        note.getStyleClass().add(SCREEN_NOTE_STYLE);
        VBox screen = new VBox(title, note);
        screen.getStyleClass().add(SCREEN_STYLE);
        return screen;
    }

    /**
     * Loads a screen whose controller the shell does not need.
     *
     * @param path the classpath location of the FXML file
     * @return the loaded screen
     * @throws UncheckedIOException if the FXML cannot be loaded
     */
    private Parent load(String path) {
        return loadWith(loader(path));
    }

    /**
     * Creates a loader for a screen's FXML so its controller can be read
     * after loading.
     *
     * @param path the classpath location of the FXML file
     * @return a loader for that file
     */
    private static FXMLLoader loader(String path) {
        return new FXMLLoader(ShellController.class.getResource(path));
    }

    /**
     * Loads a screen with the given loader.
     *
     * @param loader the loader for the screen's FXML
     * @return the loaded screen
     * @throws UncheckedIOException if the FXML cannot be loaded
     */
    private static Parent loadWith(FXMLLoader loader) {
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load " + loader.getLocation(), e);
        }
    }
}
