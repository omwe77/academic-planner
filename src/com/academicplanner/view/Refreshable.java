package com.academicplanner.view;

/**
 * Implemented by every screen so the frame can refresh all of them after a change.
 */
public interface Refreshable {

    /** Reloads the panel's data from the repositories. */
    void refresh();
}
