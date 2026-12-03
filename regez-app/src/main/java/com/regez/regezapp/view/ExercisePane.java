/* *************************************************
 *  Purpose: One exercise in the Tutorial accordion:
 *           a clickable collapsed row, and when
 *           expanded the prompt, pattern input, test
 *           string chips, status line, feedback line,
 *           hint and solution panels, Submit, and Open
 *           in Workspace (TUT-4 to TUT-6, TUT-8 to
 *           TUT-12, TUT-14).
 ************************************************* */

package com.regez.regezapp.view;

import static com.regez.regezapp.view.TutorialNodes.setShown;
import static com.regez.regezapp.view.TutorialNodes.styledLabel;

import com.regez.core.model.content.Exercise;
import com.regez.core.model.content.TestString;
import com.regez.core.model.grading.ExerciseStatus;
import com.regez.core.model.grading.GradeResult;
import com.regez.core.model.grading.GradeStatus;
import com.regez.core.model.grading.TestCaseOutcome;
import com.regez.regezapp.controller.ExerciseActions;
import com.regez.regezapp.controller.ExerciseGrader;
import com.regez.regezapp.controller.ExerciseGrader.GradingHandle;
import com.regez.regezapp.controller.ExerciseState;
import com.regez.regezapp.controller.ExerciseText;
import com.regez.regezapp.controller.ExerciseText.Feedback;
import com.regez.regezapp.controller.ExerciseText.FeedbackKind;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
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
 * pause, and the previous grade stays on screen until the new one arrives.
 * Submit, or Enter in the input, grades the current pattern at once and
 * applies the result; typing before that grade arrives cancels the Submit,
 * since the pattern it was for is gone. The running Submit lives on the
 * state, so a pane shown after the learner came back to the lesson shows
 * it and can cancel it too.
 */
final class ExercisePane {
    private static final Logger LOG = System.getLogger(ExercisePane.class.getName());
    private static final Duration GRADE_DELAY = Duration.millis(150);
    private static final PseudoClass EXPANDED = PseudoClass.getPseudoClass("expanded");
    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("warning");
    private static final Map<FeedbackKind, PseudoClass> FEEDBACK_STYLES = feedbackStyles();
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
    private static final String SAVE_WARNING_CLASS = "exercise-save-warning";
    private static final String PRIMARY_BUTTON_CLASS = "primary-button";
    private static final String ACTIONS_CLASS = "exercise-actions";
    private static final String BODY_CLASS = "exercise-body";
    private static final String PATTERN_FIELD_CLASS = "pattern-field";
    private static final String PATTERN_FRAME_CLASS = "pattern-frame";
    private static final String CHIPS_CLASS = "exercise-chips";
    private static final String SECTION_HEADING_CLASS = "workspace-section-heading";
    private static final String CHIP_SECTION_CLASS = "exercise-chip-section";
    private static final String DELIMITER_CLASS = "pattern-delimiter";
    private static final String ACCESSIBLE_SEPARATOR = ", ";
    private static final String EXPANDED_LABEL = "expanded";
    private static final String COLLAPSED_LABEL = "collapsed";
    private static final String INPUT_ACCESSIBLE_PREFIX = "Pattern for exercise ";
    private static final String SHOULD_MATCH_HEADING = "SHOULD MATCH";
    private static final String SHOULD_NOT_MATCH_HEADING = "SHOULD NOT MATCH";
    private static final String PATTERN_PROMPT = "type a pattern";
    private static final String DELIMITER = "/";
    private static final String SUBMIT_LABEL = "Submit";
    private static final String CHECKING_LABEL = "Checking…";
    private static final String OPEN_IN_WORKSPACE_LABEL = "Open in Workspace";
    private static final String SECONDARY_BUTTON_CLASS = "lesson-button";

    private final ExerciseState state;
    private final ExerciseGrader grader;
    private final Runnable onSubmitFinished;
    private final ExerciseActions actions;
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
    private final Label saveWarning = new Label(ExerciseText.PATTERN_SAVE_FAILED_MESSAGE);
    private final Button submitButton = new Button(SUBMIT_LABEL);
    private final PauseTransition gradeDelay = new PauseTransition(GRADE_DELAY);
    /** The pending live grade, from typing or loading; Submit's is on the state. */
    private GradingHandle liveGrading = GradingHandle.NONE;

    private boolean isExpanded;
    private boolean isDisposed;
    /** Overrides the grade's feedback line, or null to show the grade's own. */
    private Feedback notice;

    /**
     * Builds the pane, collapsed, and grades the saved pattern so the
     * collapsed row can show how many cases pass.
     *
     * @param state the exercise's state
     * @param grader grades patterns in the background
     * @param onHeaderClicked receives this pane when its row is clicked
     * @param onSubmitFinished runs after a Submit's result is applied,
     *     saved or not, so other views of the same state can redraw
     * @param actions what the pane asks the screen to do
     * @throws NullPointerException if any argument is null
     */
    ExercisePane(
            ExerciseState state,
            ExerciseGrader grader,
            Consumer<ExercisePane> onHeaderClicked,
            Runnable onSubmitFinished,
            ExerciseActions actions) {
        this.state = Objects.requireNonNull(state, "state");
        this.grader = Objects.requireNonNull(grader, "grader");
        this.onSubmitFinished = Objects.requireNonNull(onSubmitFinished, "onSubmitFinished");
        this.actions = Objects.requireNonNull(actions, "actions");
        Objects.requireNonNull(onHeaderClicked, "onHeaderClicked");
        Exercise exercise = state.exercise();
        totalCount = exercise.shouldMatch().size() + exercise.shouldNotMatch().size();

        buildHeader(exercise, onHeaderClicked);
        buildBody(exercise);
        root.getChildren().addAll(header, body);
        root.getStyleClass().add(CARD_CLASS);
        setExpanded(false);
        gradeLive();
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
     * @param shouldExpand true to show the prompt, input, and test strings
     */
    void setExpanded(boolean shouldExpand) {
        isExpanded = shouldExpand;
        setShown(body, shouldExpand);
        root.pseudoClassStateChanged(EXPANDED, shouldExpand);
        render();
    }

    /** @return true if the body is shown */
    boolean isExpanded() {
        return isExpanded;
    }

    /** Redraws the pane from its state, for when another pane changed it. */
    void refresh() {
        render();
    }

    /** Moves keyboard focus to the pattern input. */
    void focusInput() {
        patternInput.requestFocus();
    }

    /**
     * Stops any pending or running grade, so a result for this pane can
     * no longer save a pattern, for example before the lesson is reset.
     * The pane must not be used again.
     */
    void dispose() {
        isDisposed = true;
        gradeDelay.stop();
        liveGrading.cancel();
        state.cancelSubmit();
    }

    /**
     * Prepares the pane to be replaced when the learner moves to another
     * lesson, keeping their work: an edit whose grade has not arrived is
     * saved now, and a running Submit is left to finish and save its
     * result. Any other grade is stopped.
     *
     * @return true if a Submit is still running, so the caller must keep
     *     the pane until it can be disposed; false for a disposed pane,
     *     which saves nothing
     */
    boolean leave() {
        if (isDisposed) {
            return false;
        }
        gradeDelay.stop();
        state.savePattern();
        liveGrading.cancel();
        return state.isSubmitting();
    }

    /** @return true if a Submit grade is still running for this pane's exercise */
    boolean isSubmitting() {
        return !isDisposed && state.isSubmitting();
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
        saveWarning.getStyleClass().add(SAVE_WARNING_CLASS);
        saveWarning.setWrapText(true);
        submitButton.getStyleClass().add(PRIMARY_BUTTON_CLASS);
        submitButton.setOnAction(event -> submit());
        HelpPanels help = new HelpPanels(exercise, this::useSolution);
        Button openButton = new Button(OPEN_IN_WORKSPACE_LABEL);
        openButton.getStyleClass().add(SECONDARY_BUTTON_CLASS);
        openButton.setOnAction(event -> actions.onOpenInWorkspace().accept(state.exercise(), state.pattern()));
        HBox actionRow = new HBox(submitButton);
        actionRow.getChildren().addAll(help.buttons());
        actionRow.getChildren().add(openButton);
        actionRow.getStyleClass().add(ACTIONS_CLASS);
        body.getChildren()
                .addAll(
                        prompt,
                        patternFrame,
                        chipSection(SHOULD_MATCH_HEADING, exercise.shouldMatch()),
                        chipSection(SHOULD_NOT_MATCH_HEADING, exercise.shouldNotMatch()),
                        passingLine,
                        feedbackLine);
        // The save warning sits by the feedback line, above any open help.
        body.getChildren().add(saveWarning);
        body.getChildren().addAll(help.panels());
        body.getChildren().add(actionRow);
        body.getStyleClass().add(BODY_CLASS);
    }

    /**
     * Builds the pattern input, styled like the Workspace input but with
     * no flag toggles (TUT-5).
     *
     * @param exercise the exercise
     */
    private void buildPatternFrame(Exercise exercise) {
        // Set the saved text before listening, so loading it is not a keystroke.
        patternInput.setText(state.pattern());
        patternInput.setPromptText(PATTERN_PROMPT);
        patternInput.getStyleClass().addAll(PATTERN_FIELD_CLASS, MONO_CLASS);
        patternInput.setAccessibleText(INPUT_ACCESSIBLE_PREFIX + exercise.id());
        HBox.setHgrow(patternInput, Priority.ALWAYS);
        patternInput.textProperty().addListener((observable, oldText, newText) -> onPatternTyped(newText));
        patternInput.setOnAction(event -> submit());
        patternFrame.getChildren().addAll(delimiter(), patternInput, delimiter());
        patternFrame.getStyleClass().add(PATTERN_FRAME_CLASS);
        gradeDelay.setOnFinished(event -> gradeLive());
    }

    /**
     * Builds a heading and its list of test string chips. Chips must be
     * added should-match first, then should-not-match, to line up with
     * {@link ExerciseText#chipOutcomes}.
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
     * Puts the solution in the input as an edit, so it is graded and saved
     * the usual way and Ctrl+Z brings back the learner's own pattern;
     * pressing Submit then solves the exercise like any other passing
     * pattern (TUT-11). If the input already holds the solution it is
     * graded again, which also clears an earlier grading error.
     *
     * @param solution the solution pattern
     */
    private void useSolution(String solution) {
        if (patternInput.getText().equals(solution)) {
            notice = null;
            gradeLive();
            render();
        } else {
            // replaceText keeps the undo history; setText would clear it.
            patternInput.replaceText(0, patternInput.getLength(), solution);
        }
        patternInput.requestFocus();
        patternInput.end();
    }

    /**
     * Records a typed pattern and grades it after a short pause. This also
     * cancels a Submit still being graded, since its pattern is gone.
     *
     * @param newPattern the text now in the input
     */
    private void onPatternTyped(String newPattern) {
        state.setPattern(newPattern);
        liveGrading.cancel();
        notice = null;
        render();
        gradeDelay.playFromStart();
    }

    /**
     * Grades the current pattern now and applies Submit when the grade
     * arrives. Does nothing for an empty pattern or while a Submit is
     * already running, even one started from another pane.
     */
    private void submit() {
        if (state.pattern().isEmpty() || state.isSubmitting()) {
            return;
        }
        gradeDelay.stop();
        liveGrading.cancel();
        String pattern = state.pattern();
        state.startSubmit(grader.grade(
                state.exercise(), pattern, result -> applySubmit(pattern, result), this::onSubmitGradingFailed));
        render();
    }

    /** Grades the current pattern for the live display, replacing any live grade still running. */
    private void gradeLive() {
        liveGrading.cancel();
        String pattern = state.pattern();
        liveGrading = grader.grade(
                state.exercise(), pattern, result -> onLiveGraded(pattern, result), this::onLiveGradingFailed);
    }

    /**
     * Records a live grade.
     *
     * @param pattern the pattern that was graded
     * @param result the grade
     */
    private void onLiveGraded(String pattern, GradeResult result) {
        if (state.recordResult(pattern, result)) {
            notice = null;
        }
        render();
    }

    /**
     * Applies Submit, then tells the accordion, which redraws every pane
     * showing this state. That way a pane shown after the learner came back
     * to the lesson also shows the new status or a failed save, which the
     * state records.
     *
     * @param pattern the pattern that was graded
     * @param result the grade
     */
    private void applySubmit(String pattern, GradeResult result) {
        if (!state.submit(pattern, result)) {
            LOG.log(Level.DEBUG, "Ignored a Submit grade for an older pattern");
        }
        notice = null;
        render();
        onSubmitFinished.run();
    }

    /**
     * Says a live grade failed, and marks the chips and counts not checked
     * so they do not show an older pattern's grade.
     */
    private void onLiveGradingFailed() {
        state.clearResult();
        notice = new Feedback(FeedbackKind.ERROR, ExerciseText.GRADING_FAILED_MESSAGE);
        render();
    }

    /**
     * Records that a Submit's grade failed, on the state so whichever pane
     * is shown reports it, then tells the accordion to redraw.
     */
    private void onSubmitGradingFailed() {
        state.failSubmit();
        render();
        onSubmitFinished.run();
    }

    /** Redraws the row, chips, status line, feedback, and Submit from the state. */
    private void render() {
        GradeResult result = state.result();
        boolean isSolved = state.status() == ExerciseStatus.SOLVED;
        String summaryText = ExerciseText.collapsedSummary(state.status(), result, totalCount);
        summary.setText(summaryText);
        solvedPattern.setText(isSolved ? state.pattern() : "");
        setShown(solvedPattern, isSolved);
        showOutcomes(result);
        passingLine.setText(ExerciseText.passingSummary(result == null ? 0 : result.passedTests(), totalCount));
        showFeedback(currentFeedback(result));
        setShown(saveWarning, state.isSaveFailing());
        boolean isSubmitting = state.isSubmitting();
        submitButton.setText(isSubmitting ? CHECKING_LABEL : SUBMIT_LABEL);
        submitButton.setDisable(state.pattern().isEmpty() || isSubmitting);
        header.setAccessibleText(String.join(
                ACCESSIBLE_SEPARATOR,
                state.exercise().id() + " " + state.exercise().title(),
                summaryText,
                isExpanded ? EXPANDED_LABEL : COLLAPSED_LABEL));
    }

    /**
     * Picks the feedback line: this pane's notice first, then a Submit
     * that could not be graded or saved, then the grade's own feedback.
     *
     * @param result the latest grade, or null
     * @return the feedback to show
     */
    private Feedback currentFeedback(GradeResult result) {
        if (notice != null) {
            return notice;
        }
        if (state.isSubmitGradingFailing()) {
            return new Feedback(FeedbackKind.ERROR, ExerciseText.GRADING_FAILED_MESSAGE);
        }
        if (state.isSubmitSaveFailing()) {
            return new Feedback(FeedbackKind.ERROR, ExerciseText.SUBMIT_SAVE_FAILED_MESSAGE);
        }
        return ExerciseText.feedback(result, state.status());
    }

    /**
     * Shows each chip's outcome and marks the input for an invalid or
     * stopped pattern.
     *
     * @param result the latest grade, or null
     */
    private void showOutcomes(GradeResult result) {
        List<TestCaseOutcome> outcomes = ExerciseText.chipOutcomes(result, chips.size());
        for (int i = 0; i < chips.size(); i++) {
            chips.get(i).setOutcome(outcomes.get(i));
        }
        GradeStatus status = result == null ? GradeStatus.EMPTY_PATTERN : result.status();
        boolean isStopped = status == GradeStatus.TIMED_OUT || status == GradeStatus.TOO_COMPLEX;
        patternFrame.pseudoClassStateChanged(ERROR, status == GradeStatus.INVALID_PATTERN);
        patternFrame.pseudoClassStateChanged(WARNING, isStopped);
    }

    /**
     * Shows the feedback line, styled by its kind and hidden when empty.
     *
     * @param feedback the feedback
     */
    private void showFeedback(Feedback feedback) {
        feedbackLine.setText(feedback.text());
        setShown(feedbackLine, feedback.kind() != FeedbackKind.NONE);
        FEEDBACK_STYLES.forEach((kind, style) -> feedbackLine.pseudoClassStateChanged(style, kind == feedback.kind()));
    }

    /** @return the CSS state for each visible feedback kind */
    private static Map<FeedbackKind, PseudoClass> feedbackStyles() {
        Map<FeedbackKind, PseudoClass> styles = new EnumMap<>(FeedbackKind.class);
        styles.put(FeedbackKind.ERROR, ERROR);
        styles.put(FeedbackKind.WARNING, WARNING);
        styles.put(FeedbackKind.FAILURE, PseudoClass.getPseudoClass("failure"));
        styles.put(FeedbackKind.SUCCESS, PseudoClass.getPseudoClass("success"));
        return Map.copyOf(styles);
    }

    /** @return a "/" delimiter like the Workspace input's */
    private static Label delimiter() {
        Label delimiter = styledLabel(DELIMITER, DELIMITER_CLASS);
        delimiter.getStyleClass().add(MONO_CLASS);
        return delimiter;
    }
}
