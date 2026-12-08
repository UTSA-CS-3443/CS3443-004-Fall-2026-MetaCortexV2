# RegEz

A JavaFX desktop app for learning regular expressions by watching them match in real time.

**Team MetaCortexV2:** Caleb Cohen, Jacob Hauck, Christopher Patterson, Morne Veldsman

## Working together

1. `git pull` before you start.
2. Make a branch: `git checkout -b your-name/what-youre-doing`
3. Commit, then `git push -u origin HEAD`.
4. Open a pull request on GitHub and get one teammate to look at it before merging.

Don't push straight to `main`.

## Milestones

| Week | Dates | Goal |
|---|---|---|
| 1 | 10/13 – 10/20 | Repo, CI, app shell with four empty screens, core interfaces and stubs |
| 2 | 10/20 – 10/27 | Core engine with unit tests, Workspace text mode, lessons 1–5 drafted |
| 3 | 10/27 – 11/03 | All screens wired end-to-end, all 9 lessons and Reference in repo |
| 4 | 11/03 – 11/08 | Cross-platform testing, bug fixes, demo |

## Modules
* `regez-core`: Logic, parsing, and data validation (No JavaFX dependencies).
* `regez-app`: JavaFX GUI environment utilizing RichTextFX components.

## Prerequisites
* **Java Development Kit (JDK) 21** is required. Check with `java -version`.
* **Apache Maven 3.9+** (Option 1) or use the bundled Maven wrapper (Option 2)
* **Internet access for the first build only.** The first build downloads the Maven dependencies (including JavaFX and RichTextFX), and the Maven wrapper also downloads Maven itself. After that first build, everything is cached locally and the app builds and runs offline.

### Option 1: Global Maven install
```bash
brew install maven
```

### Option 2: Maven wrapper (no install needed)
Use `./mvnw` (macOS/Linux) or `mvnw.cmd` (Windows) in place of `mvn` in all commands below.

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
