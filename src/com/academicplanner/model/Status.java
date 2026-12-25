package com.academicplanner.model;

/**
 * Lifecycle status of a piece of coursework.
 */
public enum Status {
    NOT_STARTED("Not started"),
    IN_PROGRESS("In progress"),
    SUBMITTED("Submitted");

    private final String label;

    Status(String label) {
        this.label = label;
    }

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
     * @return the matching constant, or {@link #NOT_STARTED} when unrecognised
     */
    public static Status fromString(String text) {
        if (text != null) {
            for (Status s : values()) {
                if (s.name().equalsIgnoreCase(text.trim()) || s.label.equalsIgnoreCase(text.trim())) {
                    return s;
                }
            }
        }
        return NOT_STARTED;
    }
}
