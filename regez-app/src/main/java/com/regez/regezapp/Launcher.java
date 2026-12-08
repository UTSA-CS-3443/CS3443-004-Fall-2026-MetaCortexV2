/* *************************************************
 *  Purpose: The app's entry point. Starts JavaFX
 *           with RegEzApplication.
 ************************************************* */

package com.regez.regezapp;

import javafx.application.Application;

/**
 * Starts the app. Kept apart from {@link RegEzApplication} because a
 * main class that extends {@link Application} will not start from a
 * plain classpath jar unless JavaFX is on the module path; launching
 * through this class avoids that check.
 */
public class Launcher {

    /**
     * Launches the JavaFX application.
     *
     * @param args the command-line arguments, passed on to JavaFX
     */
    public static void main(String[] args) {
        Application.launch(RegEzApplication.class, args);
    }
}
