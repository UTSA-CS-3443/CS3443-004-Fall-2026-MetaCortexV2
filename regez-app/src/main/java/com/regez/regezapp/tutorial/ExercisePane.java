/* *************************************************
 *  Purpose: One exercise in the Tutorial accordion:
 *           a clickable collapsed row, and when
 *           expanded the prompt, pattern input, test
 *           string chips, status line, feedback line,
 *           and Submit (TUT-4 to TUT-8, TUT-11, TUT-12).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.content.Exercise;
import com.regez.core.content.TestString;
import com.regez.core.grading.ExerciseStatus;
import com.regez.core.grading.GradeResult;
import com.regez.core.grading.GradeStatus;
import com.regez.core.grading.GradeTestCaseResult;
import com.regez.core.grading.TestCaseOutcome;
import com.regez.regezapp.tutorial.ExerciseText.Feedback;
import com.regez.regezapp.tutorial.ExerciseText.FeedbackKind;
import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * The view of one {@link ExerciseState}. Typing grades live after a short
 * pause; Submit grades the current pattern at once and applies the result.
 */
final class ExercisePane {
    private static final Logger LOG = System.getLogger(ExercisePane.class.getName());
    private static final Duration GRADE_DELAY = Duration.millis(150);
    private static final PseudoClass EXPANDED = PseudoClass.getPseudoClass("expanded");
    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("warning");
    private static final PseudoClass FAILURE = PseudoClass.getPseudoClass("failure");
    private static final PseudoClass SUCCESS = PseudoClass.getPseudoClass("success");
    private static final String CARD_CLASS = "exercise-card";
    private static final String NUMBER_CLASS = "exercise-number";
    private static final String TITLE_CLASS = "exercise-title";
    private static final String SOLVED_PATTERN_CLASS = "exercise-solved-pattern";
    private static final String MONO_CLASS = "mono";
    private static final String SUMMARY_CLASS = "exercise-summary";
    private static final String HEADER_CONTENT_CLASS = "exercise-header-content";
    private static final String HEADER_CLASS = "exercise-header";
    private static final String PROMPT_CLASS = "exercise-prompt";
    private static final String PASSING_CLASS = "exercise-passing";
    private static final String FEEDBACK_CLASS = "exercise-feedback";
    private static final String PRIMARY_BUTTON_CLASS = "primary-button";
    private static final String ACTIONS_CLASS = "exercise-actions";
    private static final String BODY_CLASS = "exercise-body";
    private static final String PATTERN_FIELD_CLASS = "pattern-field";
    private static final String PATTERN_FRAME_CLASS = "pattern-frame";
    private static final String CHIPS_CLASS = "exercise-chips";
    private static final String SECTION_HEADING_CLASS = "workspace-section-heading";
    private static final String CHIP_SECTION_CLASS = "exercise-chip-section";
    private static final String DELIMITER_CLASS = "pattern-delimiter";
    private static final String EXPANDED_SUFFIX = ", expanded";
    private static final String COLLAPSED_SUFFIX = ", collapsed";
    private static final String INPUT_ACCESSIBLE_PREFIX = "Pattern for exercise ";
    private static final String SHOULD_MATCH_HEADING = "SHOULD MATCH";
    private static final String SHOULD_NOT_MATCH_HEADING = "SHOULD NOT MATCH";
    private static final String PATTERN_PROMPT = "type a pattern";
    private static final String DELIMITER = "/";
    private static final String SUBMIT_LABEL = "Submit";
    private static final String SAVE_FAILED_MESSAGE = "Your answer could not be saved. "
            + "Check that the RegEz storage folder can be read and written, then press Submit again.";

    private final ExerciseState state;
    private final ExerciseGrader grader;
    private final Runnable onStatusChanged;
    private final int totalCount;

    private final VBox root = new VBox();
    private final Button header = new Button();
    private final Label solvedPattern = new Label();
    private final Label summary = new Label();
    private final VBox body = new VBox();
    private final HBox patternFrame = new HBox();
    private final TextField patternInput = new TextField();
    private final List<TestStringChip> chips = new ArrayList<>();
    private final Label passingLine = new Label();
    private final Label feedbackLine = new Label();
    private final Button submitButton = new Button(SUBMIT_LABEL);
    private final PauseTransition gradeDelay = new PauseTransition(GRADE_DELAY);
    private Runnable cancelGrading = () -> {};

    /**
     * Builds the pane, collapsed, and grades the saved pattern so the
     * collapsed row can show how many cases pass.
     *
     * @param state the exercise's state
     * @param grader grades patterns in the background
     * @param onHeaderClicked receives this pane when its row is clicked
     * @param onStatusChanged runs after Submit changes the saved status
     * @throws NullPointerException if any argument is null
     */
    ExercisePane(
            ExerciseState state,
            ExerciseGrader grader,
            Consumer<ExercisePane> onHeaderClicked,
            Runnable onStatusChanged) {
        this.state = Objects.requireNonNull(state, "state");
        this.grader = Objects.requireNonNull(grader, "grader");
        this.onStatusChanged = Objects.requireNonNull(onStatusChanged, "onStatusChanged");
        Objects.requireNonNull(onHeaderClicked, "onHeaderClicked");
        Exercise exercise = state.exercise();
        totalCount = exercise.shouldMatch().size() + exercise.shouldNotMatch().size();

        buildHeader(exercise, onHeaderClicked);
        buildBody(exercise);
        root.getChildren().addAll(header, body);
        root.getStyleClass().add(CARD_CLASS);
        setExpanded(false);
        render();
        gradeNow(false);
    }

    /** @return the pane's node, for adding to the accordion */
    Node node() {
        return root;
    }

    /** @return the exercise's state */
    ExerciseState state() {
        return state;
    }

    /**
     * Shows or hides the exercise's body.
     *
     * @param isExpanded true to show the prompt, input, and test strings
     */
    void setExpanded(boolean isExpanded) {
        body.setVisible(isExpanded);
        body.setManaged(isExpanded);
        root.pseudoClassStateChanged(EXPANDED, isExpanded);
        String name = state.exercise().id() + " " + state.exercise().title();
        header.setAccessibleText(name + (isExpanded ? EXPANDED_SUFFIX : COLLAPSED_SUFFIX));
    }

    /** @return true if the body is shown */
    boolean isExpanded() {
        return body.isVisible();
    }

    /** Moves keyboard focus to the pattern input. */
    void focusInput() {
        patternInput.requestFocus();
    }

    /**
     * Stops any pending or running grade, so a result for this pane can
     * no longer save a pattern, for example after the lesson is reset.
     */
    void dispose() {
        gradeDelay.stop();
        cancelGrading.run();
    }

    /**
     * Builds the collapsed row: id, title, and on the right the solved
     * pattern and summary.
     *
     * @param exercise the exercise
     * @param onHeaderClicked receives this pane when the row is clicked
     */
    private void buildHeader(Exercise exercise, Consumer<ExercisePane> onHeaderClicked) {
        Label number = styledLabel(exercise.id(), NUMBER_CLASS);
        Label title = styledLabel(exercise.title(), TITLE_CLASS);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        solvedPattern.getStyleClass().addAll(SOLVED_PATTERN_CLASS, MONO_CLASS);
        summary.getStyleClass().add(SUMMARY_CLASS);
        HBox content = new HBox(number, title, spacer, solvedPattern, summary);
        content.getStyleClass().add(HEADER_CONTENT_CLASS);
        header.setGraphic(content);
        header.setMaxWidth(Double.MAX_VALUE);
        header.getStyleClass().add(HEADER_CLASS);
        header.setOnAction(event -> onHeaderClicked.accept(this));
    }

    /**
     * Builds the expanded body.
     *
     * @param exercise the exercise
     */
    private void buildBody(Exercise exercise) {
        Label prompt = styledLabel(exercise.prompt(), PROMPT_CLASS);
        prompt.setWrapText(true);
        buildPatternFrame(exercise);
        passingLine.getStyleClass().add(PASSING_CLASS);
        feedbackLine.getStyleClass().add(FEEDBACK_CLASS);
        feedbackLine.setWrapText(true);
        submitButton.getStyleClass().add(PRIMARY_BUTTON_CLASS);
        submitButton.setOnAction(event -> submit());
        HBox actions = new HBox(submitButton);
        actions.getStyleClass().add(ACTIONS_CLASS);
        body.getChildren()
                .addAll(
                        prompt,
                        patternFrame,
                        chipSection(SHOULD_MATCH_HEADING, exercise.shouldMatch()),
                        chipSection(SHOULD_NOT_MATCH_HEADING, exercise.shouldNotMatch()),
                        passingLine,
                        feedbackLine,
                        actions);
        body.getStyleClass().add(BODY_CLASS);
    }

    /**
     * Builds the pattern input, styled like the Workspace input but with
     * no flag toggles (TUT-5).
     *
     * @param exercise the exercise
     */
    private void buildPatternFrame(Exercise exercise) {
        patternInput.setText(state.pattern());
        patternInput.setPromptText(PATTERN_PROMPT);
        patternInput.getStyleClass().addAll(PATTERN_FIELD_CLASS, MONO_CLASS);
        patternInput.setAccessibleText(INPUT_ACCESSIBLE_PREFIX + exercise.id());
        HBox.setHgrow(patternInput, Priority.ALWAYS);
        patternInput.textProperty().addListener((observable, oldText, newText) -> onPatternTyped(newText));
        patternInput.setOnAction(event -> submit());
        patternFrame.getChildren().addAll(delimiter(), patternInput, delimiter());
        patternFrame.getStyleClass().add(PATTERN_FRAME_CLASS);
        gradeDelay.setOnFinished(event -> gradeNow(false));
    }

    /**
     * Builds a heading and its list of test string chips.
     *
     * @param heading the list heading
     * @param testStrings the strings in the list
     * @return the section
     */
    private VBox chipSection(String heading, List<TestString> testStrings) {
        FlowPane list = new FlowPane();
        list.getStyleClass().add(CHIPS_CLASS);
        for (TestString testString : testStrings) {
            TestStringChip chip = new TestStringChip(testString.string());
            chips.add(chip);
            list.getChildren().add(chip.node());
        }
        VBox section = new VBox(styledLabel(heading, SECTION_HEADING_CLASS), list);
        section.getStyleClass().add(CHIP_SECTION_CLASS);
        return section;
    }

    /**
     * Records a typed pattern and grades it after a short pause.
     *
     * @param newPattern the text now in the input
     */
    private void onPatternTyped(String newPattern) {
        state.setPattern(newPattern);
        cancelGrading.run();
        render();
        gradeDelay.playFromStart();
    }

    /** Grades the current pattern now and applies Submit when the grade arrives. */
    private void submit() {
        gradeDelay.stop();
        gradeNow(true);
    }

    /**
     * Grades the current pattern, replacing any grade still running.
     *
     * @param isSubmit true to apply Submit with the result
     */
    private void gradeNow(boolean isSubmit) {
        cancelGrading.run();
        String pattern = state.pattern();
        cancelGrading = grader.grade(state.exercise(), pattern, result -> onGraded(pattern, result, isSubmit));
    }

    /**
     * Applies a grade: records it, or applies Submit with it.
     *
     * @param pattern the pattern that was graded
     * @param result the grade
     * @param isSubmit true if Submit asked for this grade
     */
    private void onGraded(String pattern, GradeResult result, boolean isSubmit) {
        if (!isSubmit) {
            if (state.recordResult(pattern, result)) {
                render();
            }
            return;
        }
        ExerciseStatus before = state.status();
        try {
            state.submit(pattern, result);
        } catch (UncheckedIOException e) {
            LOG.log(
                    Level.WARNING,
                    "Could not save Submit for exercise " + state.exercise().id(),
                    e);
            render();
            showFeedback(new Feedback(FeedbackKind.ERROR, SAVE_FAILED_MESSAGE));
            return;
        }
        render();
        if (state.status() != before) {
            onStatusChanged.run();
        }
    }

    /** Redraws the summary, chips, status line, and feedback from the state. */
    private void render() {
        GradeResult result = state.result();
        boolean isSolved = state.status() == ExerciseStatus.SOLVED;
        summary.setText(ExerciseText.collapsedSummary(state.status(), result, totalCount));
        solvedPattern.setText(isSolved ? state.pattern() : "");
        solvedPattern.setVisible(isSolved);
        solvedPattern.setManaged(isSolved);
        showOutcomes(result);
        int passed = result == null ? 0 : result.passedTests();
        passingLine.setText(ExerciseText.passingSummary(passed, totalCount));
        showFeedback(ExerciseText.feedback(result, state.status()));
        submitButton.setDisable(state.pattern().isEmpty());
    }

    /**
     * Shows each chip's outcome, or not checked before a grade arrives.
     *
     * @param result the grade, or null
     */
    private void showOutcomes(GradeResult result) {
        List<GradeTestCaseResult> results = result == null ? List.of() : result.results();
        for (int i = 0; i < chips.size(); i++) {
            TestCaseOutcome outcome = i < results.size() ? results.get(i).outcome() : TestCaseOutcome.NEUTRAL;
            chips.get(i).setOutcome(outcome);
        }
        boolean isInvalid = result != null && result.status() == GradeStatus.INVALID_PATTERN;
        patternFrame.pseudoClassStateChanged(ERROR, isInvalid);
    }

    /**
     * Shows the feedback line, styled by its kind and hidden when empty.
     *
     * @param feedback the feedback
     */
    private void showFeedback(Feedback feedback) {
        feedbackLine.setText(feedback.text());
        boolean isShown =
                feedback.kind() != FeedbackKind.NONE && !feedback.text().isEmpty();
        feedbackLine.setVisible(isShown);
        feedbackLine.setManaged(isShown);
        feedbackLine.pseudoClassStateChanged(ERROR, feedback.kind() == FeedbackKind.ERROR);
        feedbackLine.pseudoClassStateChanged(WARNING, feedback.kind() == FeedbackKind.WARNING);
        feedbackLine.pseudoClassStateChanged(FAILURE, feedback.kind() == FeedbackKind.FAILURE);
        feedbackLine.pseudoClassStateChanged(SUCCESS, feedback.kind() == FeedbackKind.SUCCESS);
    }

    /** @return a "/" delimiter like the Workspace input's */
    private static Label delimiter() {
        Label delimiter = styledLabel(DELIMITER, DELIMITER_CLASS);
        delimiter.getStyleClass().add(MONO_CLASS);
        return delimiter;
    }

    /**
     * Creates a label with one style class.
     *
     * @param text the label text
     * @param styleClass the style class
     * @return the label
     */
    private static Label styledLabel(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }
}
