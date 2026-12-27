package com.academicplanner.model;

/**
 * Priority level assigned to a piece of coursework.
 * Declared as an enum so the set of legal values cannot drift.
 */
public enum Priority {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    private final String label;

    Priority(String label) {
        this.label = label;
    }

    /** Human readable label used in tables and combo boxes. */
    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }

    /**
     * Parses a stored label strictly into a constant.
     *
     * @throws IllegalArgumentException when the value is null or unrecognised
     */
    public static Priority fromString(String text) {
        if (text != null) {
            String trimmed = text.trim();
            for (Priority p : values()) {
                if (p.name().equalsIgnoreCase(trimmed) || p.label.equalsIgnoreCase(trimmed)) {
                    return p;
                }
            }
        }
        throw new IllegalArgumentException("invalid priority value \"" + text + "\"");
    }
}
