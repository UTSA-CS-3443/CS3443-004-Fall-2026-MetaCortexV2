# RegEz

A JavaFX desktop app for learning regular expressions by watching them match in real time.

**Team MetaCortexV2:** Caleb Cohen, Jacob Hauck, Christopher Patterson, Morne Veldsman

## Run it

You need **JDK 21 or newer**. Nothing else; the Maven wrapper downloads Maven and JavaFX for you.

```sh
./mvnw javafx:run        # macOS / Linux
mvnw.cmd javafx:run      # Windows
```

**IntelliJ:** File → Open → pick this folder. In the Maven panel, run `Plugins → javafx → javafx:run`.

## Project layout

```
src/main/java/edu/utsa/cs3443/regez/        Java code (Main.java is the entry point)
src/main/resources/edu/utsa/cs3443/regez/   FXML, CSS, data files
```

## Working together

1. `git pull` before you start.
2. Make a branch: `git checkout -b your-name/what-youre-doing`
3. Commit, then `git push -u origin HEAD`.
4. Open a pull request on GitHub and get one teammate to look at it before merging.

Don't push straight to `main`.

## Milestones

| Dates | Goal |
|---|---|
| 9/21 – 10/4 | Repo + skeleton with navigation between all four screens |
| 10/5 – 10/18 | Workspace text mode: live match highlighting |
| 10/19 – 11/1 | Workspace folder mode: recursive scan, file tree with match counts |
| 11/2 – 11/15 | Tutorial, Practice, save/load/export |
| 11/16 – 11/29 | Testing, bug fixes, polish |
| Final week | Demo + submit |
