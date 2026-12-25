package com.academicplanner.service;

/**
 * Raised when user input fails validation.
 *
 * <p>The message is written to be shown directly to the user, which is how the
 * coursework's "show clear error message for all invalid inputs" rule is met.</p>
 */
public class ValidationException extends Exception {

    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message);
    }
}
