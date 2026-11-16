/* *************************************************
 *  Purpose: Top-level controller that owns the tab
 *           bar, loads each screen's FXML, and holds
 *           the shared WorkspaceContract, Settings,
 *           and PatternStore instances.
 ************************************************* */

package com.regez.regezapp.shell;

import com.regez.core.storage.JsonPatternStore;
import com.regez.core.storage.JsonSettings;
import com.regez.core.storage.Settings;
import com.regez.core.storage.StorageLocation;
import com.regez.regezapp.welcome.WelcomeController;
import com.regez.regezapp.workspace.WorkspaceContract;
import com.regez.regezapp.workspace.WorkspaceController;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;

public class ShellController {
    private static final PseudoClass ACTIVE = PseudoClass.getPseudoClass("active");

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
        // One Settings instance for every screen: two instances on the same
        // file would each overwrite the other's changes.
        Path storage = StorageLocation.defaultDirectory();
        Settings settings = new JsonSettings(storage.resolve(StorageLocation.SETTINGS_FILE));

        FXMLLoader welcomeLoader = loader("/com/regez/regezapp/welcome/welcome.fxml");
        welcome = loadWith(welcomeLoader);
        welcomeController = welcomeLoader.getController();
        welcomeController.setNavigation(this::showWorkspace, this::showTutorial, this::showReference);
        welcomeController.setPatternStore(
                new JsonPatternStore(storage.resolve(StorageLocation.PATTERNS_FILE), settings));

        FXMLLoader workspaceLoader = loader("/com/regez/regezapp/workspace/workspace.fxml");
        workspace = loadWith(workspaceLoader);
        WorkspaceController controller = workspaceLoader.getController();
        controller.setSettings(settings);
        workspaceContract = controller;

        tutorial = load("/com/regez/regezapp/tutorial/tutorial.fxml");
        reference = load("/com/regez/regezapp/reference/reference.fxml");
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
