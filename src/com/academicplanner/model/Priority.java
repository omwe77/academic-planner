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
     * Parses a stored label back into a constant.
     *
     * @param text stored value (case-insensitive)
     * @return the matching constant, or {@link #MEDIUM} when unrecognised
     */
    public static Priority fromString(String text) {
        if (text != null) {
            for (Priority p : values()) {
                if (p.name().equalsIgnoreCase(text.trim()) || p.label.equalsIgnoreCase(text.trim())) {
                    return p;
                }
            }
        }
        return MEDIUM;
    }
}
