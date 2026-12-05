# RegEz class diagram

RegEz follows the Model-View-Controller pattern across two Maven modules:

- **Model** (`regez-core`, `com.regez.core.model.*`): matching, grading,
  folder scanning, lesson content, and storage. It has no JavaFX or app
  imports, so it can be tested without a window.
- **View** (`regez-app`, `com.regez.regezapp.view` and the FXML files in
  `src/main/resources/com/regez/regezapp/<screen>/`): builds and updates
  the JavaFX nodes. Views read model types to draw them, and talk back
  through callbacks and interfaces they own, such as `FolderScanRequests`
  and `ExerciseGrading`. No view imports a controller.
- **Controller** (`regez-app`, `com.regez.regezapp.controller`): one per
  FXML screen, plus the classes that run work in the background. A
  controller creates the model services and views and connects them.

![RegEz MVC class diagram](uml/mvc.png)

The same diagram is available as a vector image in [uml/mvc.svg](uml/mvc.svg).

## Reading the diagram

- Each class box has three compartments: name, attributes, operations.
  `+` is public, `-` private, `#` protected and `~` package-private.
  Underlined operations are static, and `...` marks members left out.
- A solid arrow is an association (the class holds a reference). A dashed
  arrow is a dependency (it creates, calls or uses the target). A dashed
  line with a hollow triangle means implements, and a filled diamond is
  composition.
- Each FXML file is drawn as an `«artifact»` and names its controller with
  `fx:controller`. `RegEzApplication` loads `shell.fxml`, and
  `ShellController` loads the other four screens.
- The model classes sit inside their packages. A dashed arrow from a
  controller to a package means the controller uses classes in it; the
  controller's attributes show which ones.
- `TutorialController` hands its `ExerciseGrader`'s `grade` method to the
  exercise views as their `ExerciseGrading`, so the grader itself never
  appears in the view layer.

## Left out to keep it to one page

- Private helper methods, constants, and most JavaFX control fields. The
  Javadoc on each class covers these.
- JavaFX and JDK base classes, such as `VBox` and `CodeArea`.
- Arrows from views to the model types they draw; the views' attributes
  name those types.
- `TutorialController` also calls `OverwriteDialog`, which is drawn with
  the Home views.
- Controller helpers: `HighlightPlanner`, `MatchListBuilder`,
  `PatternSaver`, `PatternEditFlow`, `OpenExerciseFlow`, `LessonResetFlow`
  and `StubWorkspaceContract`.
- View helpers that only format text or build small nodes: `ExerciseText`,
  `LessonText`, `HelpText`, `HelpToggles`, `PatternWarning`,
  `MatchRangeFormatter`, `ScanSummaryFormatter`, `ViewOffsetMap`,
  `ExerciseActions` and `TutorialNodes`.
- The smaller model types: result and status enums, exceptions, the JSON
  and in-memory store implementations, and the remaining records.
