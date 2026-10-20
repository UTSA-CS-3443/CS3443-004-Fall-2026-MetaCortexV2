/* *************************************************
 *  Purpose: Top-level controller that owns the tab
 *           bar, loads each screen's FXML, and holds
 *           the shared WorkspaceContract instance.
 ************************************************* */

package com.regez.regezapp.shell;

import com.regez.regezapp.workspace.StubWorkspaceContract;
import com.regez.regezapp.workspace.WorkspaceContract;
import java.io.IOException;
import java.io.UncheckedIOException;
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

    @FXML
    private void initialize() {
        workspaceContract = new StubWorkspaceContract();

        welcome = load("/com/regez/regezapp/welcome/welcome.fxml");
        workspace = load("/com/regez/regezapp/workspace/workspace.fxml");
        tutorial = load("/com/regez/regezapp/tutorial/tutorial.fxml");
        reference = load("/com/regez/regezapp/reference/reference.fxml");
        showHome();
    }

    public WorkspaceContract getWorkspaceContract() {
        return workspaceContract;
    }

    @FXML
    private void showHome() {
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
        try {
            return FXMLLoader.load(ShellController.class.getResource(path));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load " + path, e);
        }
    }
}
