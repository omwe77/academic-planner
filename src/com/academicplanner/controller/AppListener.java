package com.academicplanner.controller;

/**
 * Callback the views register so controllers can report success and failure
 * without depending on Swing classes themselves. That keeps the controller layer
 * free of UI imports, as MVC requires.
 */
public interface AppListener {

    /** Called after a change so every screen can refresh and the status bar updates. */
    void dataChanged(String message);

    /** Called when an operation failed for a reason the user should see. */
    void error(String message);
}
