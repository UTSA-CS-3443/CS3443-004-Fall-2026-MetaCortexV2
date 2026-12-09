# RegEz

A JavaFX desktop app for learning regular expressions by watching them match in real time.

**Team MetaCortexV2:** Caleb Cohen, Jacob Hauck, Christopher Patterson, Morne Veldsman

## What it does

RegEz has four screens, reached from the tab bar at the top of the window:

- **Home** welcomes you, links to the other screens, and lists the patterns you have saved so you can edit or delete them.
- **Workspace** is a live regex tester. Type a pattern and see every match highlighted as you type, with a list of every match and the line it is on. Toggle the case-insensitive, multiline, dotall and comments flags. Test against text you type or paste, a file you open, or every text file in a folder on your computer. Folder mode only reads files, never changes them, and skips hidden, binary and over-2 MB files. Save a pattern under a name to use it later.
- **Tutorial** teaches regex in 9 short lessons, from literals and character classes through quantifiers, anchors, flags, groups, alternation and lookarounds. Each lesson has exercises that check your pattern as you type, with a hint and a solution you can reveal. Progress is saved, so you can pick up where you left off.
- **Reference** lists every Java regex token on one page with a search box. Click a token to try it in the Workspace.

## Data files

The lessons and the Reference page are JSON files bundled with the app (`regez-core/src/main/resources/com/regez/core/content/`).

Your own data is saved as JSON in a `RegEz` storage folder, which the app creates the first time it needs it:

| OS | Folder |
|---|---|
| macOS and Linux | `~/.regez/` |
| Windows | `%APPDATA%\RegEz\` |

It holds `patterns.json` (saved patterns), `progress.json` (Tutorial progress) and `settings.json` (the last flags and folder you used). Delete the folder to start fresh.

## Modules
The app follows the Model-View-Controller pattern across two Maven modules. See [docs/uml.md](docs/uml.md) for the class diagram.

* `regez-core` is the **model**: matching, grading, folder scanning, lesson content and file storage. It has no JavaFX dependencies.
* `regez-app` holds the **controller** (`com.regez.regezapp.controller`) and **view** (`com.regez.regezapp.view` plus the FXML files) packages, built with JavaFX and RichTextFX.

## UML Diagram

The class diagram shows how the app splits into Model (`regez-core`), View and Controller (`regez-app`). Click it to open the full-size image. [docs/uml.md](docs/uml.md) explains how to read the diagram and lists what was left out, and [docs/uml/mvc.svg](docs/uml/mvc.svg) is the same diagram as a vector image.

[![RegEz MVC class diagram](docs/uml/mvc.png)](docs/uml/mvc.png)

## Prerequisites
* **Java Development Kit (JDK) 21** is required. Check with `java -version`.
* **Apache Maven 3.9+** (Option 1) or use the bundled Maven wrapper (Option 2)
* **Internet access for the first build only.** The first build downloads the Maven dependencies (including JavaFX and RichTextFX), and the Maven wrapper also downloads Maven itself. After that first build, everything is cached locally and the app builds and runs offline.

### Option 1: Global Maven install
```bash
brew install maven
```

### Option 2: Maven wrapper (no install needed)
Use `./mvnw` (macOS/Linux) or `mvnw.cmd` (Windows) in place of `mvn` in all commands below. For example, on macOS or Linux:
```bash
./mvnw install -DskipTests
./mvnw javafx:run -pl regez-app
```

## Build Commands

When setting up for the first time, or after making structural changes to `regez-core`, install the modules to your local Maven cache:
```bash
mvn clean install
```

For everyday compilation and running unit tests without reinstalling artifacts:
```bash
mvn clean verify
```

## Code Formatting

This project uses [Spotless](https://github.com/diffplug/spotless) with [Palantir Java Format](https://github.com/palantir/palantir-java-format) to enforce consistent code style (4-space indentation).

To auto-fix formatting:
```bash
mvn spotless:apply
```

To check for violations without fixing (this runs automatically during `mvn verify`):
```bash
mvn spotless:check
```

## Run Commands
Install from the root so the app can find `regez-core`, then launch the app.
The first time you run these, you need internet access so Maven can download dependencies; after that, the app runs offline.
```bash
mvn install -DskipTests
mvn javafx:run -pl regez-app
```

The launch command takes `regez-core` from your local Maven cache, not from the source tree.
After changing only `regez-app` code you can re-run without reinstalling.
After changing `regez-core` code, including by pulling or merging `main`, run `mvn install -DskipTests` from the root again before launching, or the app runs the old core code.

## Known Issues

- In Folder mode, the file view highlights only the selected match, not every match ([#92](https://github.com/UTSA-CS-3443/CS3443-004-Fall-2026-MetaCortexV2/issues/92))
- On very long files, the content view's scrollbar thumb shrinks to a sliver that is hard to see or drag ([#112](https://github.com/UTSA-CS-3443/CS3443-004-Fall-2026-MetaCortexV2/issues/112))
- In the Workspace, with many lines, the scrollbar can poke past the content view's rounded corners ([#88](https://github.com/UTSA-CS-3443/CS3443-004-Fall-2026-MetaCortexV2/issues/88))
- Text mode lags when a single line has thousands of matches ([#67](https://github.com/UTSA-CS-3443/CS3443-004-Fall-2026-MetaCortexV2/issues/67))
- The Workspace's left column can't be resized, so long labels such as file counts get cut off ([#86](https://github.com/UTSA-CS-3443/CS3443-004-Fall-2026-MetaCortexV2/issues/86))
- The folder chooser doesn't open in the last folder you used after you restart the app ([#100](https://github.com/UTSA-CS-3443/CS3443-004-Fall-2026-MetaCortexV2/issues/100))
- Saving or deleting a pattern does its work on the UI thread, which can cause brief pauses ([#87](https://github.com/UTSA-CS-3443/CS3443-004-Fall-2026-MetaCortexV2/issues/87))
- Most confirmation and error dialogs use the default JavaFX look instead of the app theme ([#102](https://github.com/UTSA-CS-3443/CS3443-004-Fall-2026-MetaCortexV2/issues/102))
- If a saved data file is corrupted, the app silently resets it (keeping a `.bak` copy) without telling you ([#103](https://github.com/UTSA-CS-3443/CS3443-004-Fall-2026-MetaCortexV2/issues/103))

## License

This project is licensed under the BSD 2-Clause License. See [LICENSE](LICENSE) for the full text.
