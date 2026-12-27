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
     * Parses a stored label strictly into a constant.
     *
     * @throws IllegalArgumentException when the value is null or unrecognised
     */
    public static Status fromString(String text) {
        if (text != null) {
            String trimmed = text.trim();
            for (Status s : values()) {
                if (s.name().equalsIgnoreCase(trimmed) || s.label.equalsIgnoreCase(trimmed)) {
                    return s;
                }
            }
        }
        throw new IllegalArgumentException("invalid status value \"" + text + "\"");
    }
}
