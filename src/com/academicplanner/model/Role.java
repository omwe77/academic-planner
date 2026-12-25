package com.academicplanner.model;

/**
 * User roles in Academic Planner.
 * ADMIN manages shared academic schedules and coursework definitions;
 * STUDENT views assigned schedules and manages personal progress and study tasks.
 */
public enum Role {
    ADMIN("Teacher / Admin"),
    STUDENT("Student");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
