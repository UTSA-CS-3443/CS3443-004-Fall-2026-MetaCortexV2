# Regez Application

A modular Java layout managed by Maven.

## Modules
* `regez-core`: Logic, parsing, and data validation (No JavaFX dependencies).
* `regez-app`: JavaFX GUI environment utilizing RichTextFX components.

## Prerequisites
* **Java Development Kit (JDK) 21**
* **Apache Maven 3.9+**

## Build Commands

When setting up for the first time, or after making structural changes to `regez-core`, install the modules to your local Maven cache:
```bash
mvn clean install
```

For everyday compilation and running unit tests without reinstalling artifacts:
```bash
mvn clean verify
```

## Run Commands
To spin up the JavaFX application window directly from the command line:
```bash
mvn javafx:run -pl regez-app
```