/* *************************************************
 *  Purpose: Top-level controller that owns the tab
 *           bar, loads each screen's FXML, and creates
 *           the single Settings, PatternStore, and
 *           ProgressStore instances, so a screen that
 *           needs one always gets the same instance.
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.content.JsonContentLoader;
import com.regez.core.model.storage.InMemoryProgressStore;
import com.regez.core.model.storage.InMemorySettings;
import com.regez.core.model.storage.JsonPatternStore;
import com.regez.core.model.storage.JsonProgressStore;
import com.regez.core.model.storage.JsonSettings;
import com.regez.core.model.storage.PatternStore;
import com.regez.core.model.storage.ProgressStore;
import com.regez.core.model.storage.Settings;
import com.regez.core.model.storage.StorageLocation;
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

/**
 * Controller for shell.fxml, the app's top-level window. It loads the
 * Welcome, Tutorial, Workspace and Reference screens, switches between
 * them from the tab bar, and hands each screen the shared storage objects.
 * If the settings or progress file cannot be opened, it falls back to an
 * in-memory store and tells the user those changes will not be saved.
 */
public class ShellController {
    private static final PseudoClass ACTIVE = PseudoClass.getPseudoClass("active");
    private static final Logger LOG = System.getLogger(ShellController.class.getName());
    private static final String SETTINGS_UNAVAILABLE_MESSAGE =
            "Settings could not be opened, so settings changed in this session (such as flags) "
                    + "will not be saved. "
                    + "Check that the RegEz storage folder can be read and written.";
    private static final String PROGRESS_UNAVAILABLE_MESSAGE =
            "Tutorial progress could not be opened, so exercises solved in this session "
                    + "will not be saved. "
                    + "Check that the RegEz storage folder can be read and written.";

    @FXML
    private BorderPane root;

    @FXML
    private Label storageNotice;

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
    private TutorialController tutorialController;

    /**
     * Opens the shared stores, loads every screen's FXML, and wires the
     * screens to each other and to the stores. Called by FXMLLoader.
     */
    @FXML
    private void initialize() {
        // One Settings, PatternStore, and ProgressStore instance for every
        // screen: two instances on the same file would each overwrite the
        // other's changes, and a store only sees writes made through itself.
        Path storage = StorageLocation.defaultDirectory();
        Settings settings = openSettings(storage);
        Optional<PatternStore> patternStore = openPatternStore(storage, settings);
        ProgressStore progressStore = openProgressStore(storage);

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

        FXMLLoader tutorialLoader = loader("/com/regez/regezapp/tutorial/tutorial.fxml");
        tutorial = loadWith(tutorialLoader);
        tutorialController = tutorialLoader.getController();
        tutorialController.setWorkspace(workspaceContract, this::showWorkspace);
        // Lessons are bundled and checked by ContentValidationTest, so a load
        // failure is a build defect and is left to stop startup.
        tutorialController.setLessons(new JsonContentLoader().loadLessons(), progressStore);

        FXMLLoader referenceLoader = loader("/com/regez/regezapp/reference/reference.fxml");
        reference = loadWith(referenceLoader);
        ReferenceController referenceController = referenceLoader.getController();
        referenceController.setWorkspace(workspaceContract, this::showWorkspace);
        showHome();
    }

    /**
     * Returns the Workspace screen's contract, which other screens use to
     * send it a pattern or test text.
     *
     * @return the Workspace's contract
     */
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

    /** Shows Tutorial, re-reading progress so lesson statuses are current. */
    @FXML
    private void showTutorial() {
        tutorialController.refresh();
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
     * Opens the settings file. A failure is logged rather than thrown so
     * the app still opens: settings then live in memory for this session
     * and the notice under the top bar says they will not be saved.
     *
     * <p>With in-memory settings the "examples seeded" flag starts false
     * every launch, so the pattern store (if it opens) re-runs seeding.
     * Seeding skips names already present, so the only effect is that a
     * deleted or renamed example comes back; that is acceptable for a
     * session that cannot save settings anyway.
     *
     * @param storage the app's storage folder
     * @return the file-backed settings, or in-memory settings if the file
     *     could not be read or written
     */
    private Settings openSettings(Path storage) {
        Path file = storage.resolve(StorageLocation.SETTINGS_FILE);
        try {
            return new JsonSettings(file);
        } catch (UncheckedIOException e) {
            LOG.log(Level.ERROR, "Could not open settings file " + file, e);
            showNotice(SETTINGS_UNAVAILABLE_MESSAGE);
            return new InMemorySettings();
        }
    }

    /**
     * Opens the tutorial progress file. A failure is logged rather than
     * thrown so the app still opens: progress then lives in memory for this
     * session and the notice under the top bar says it will not be saved.
     *
     * @param storage the app's storage folder
     * @return the file-backed store, or an in-memory store if the file
     *     could not be read or written
     */
    private ProgressStore openProgressStore(Path storage) {
        Path file = storage.resolve(StorageLocation.PROGRESS_FILE);
        try {
            return new JsonProgressStore(file);
        } catch (UncheckedIOException e) {
            LOG.log(Level.ERROR, "Could not open progress file " + file, e);
            showNotice(PROGRESS_UNAVAILABLE_MESSAGE);
            return new InMemoryProgressStore();
        }
    }

    /**
     * Shows a message in the notice under the top bar, on its own line
     * after any message already there.
     *
     * @param message the message to add
     */
    private void showNotice(String message) {
        String current = storageNotice.getText();
        boolean isEmpty = current == null || current.isEmpty();
        storageNotice.setText(isEmpty ? message : current + System.lineSeparator() + message);
        storageNotice.setVisible(true);
        storageNotice.setManaged(true);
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
