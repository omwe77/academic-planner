package com.academicplanner.service;

import com.academicplanner.model.Module;
import com.academicplanner.repository.ModuleRepository;
import com.academicplanner.util.DateUtils;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * All input rules in one place, so controllers and views stay thin and every rule
 * has exactly one implementation.
 *
 * <p>Rules covered (coursework brief page 6):</p>
 * <ul>
 *   <li>no duplicate category/module codes;</li>
 *   <li>title must not be empty;</li>
 *   <li>due date must be a real date inside a reasonable range;</li>
 *   <li>estimated hours must be a number and must not be negative;</li>
 *   <li>every failure produces a clear, specific message.</li>
 * </ul>
 */
public class ValidationService {

    /** @throws ValidationException when the module fields are not acceptable */
    public void validateModule(String code,
                               String name,
                               String creditsText,
                               ModuleRepository modules,
                               String originalCode) throws ValidationException {
        if (isBlank(code)) {
            throw new ValidationException("Module code is required.");
        }
        if (code.trim().length() > 12) {
            throw new ValidationException("Module code must be 12 characters or fewer.");
        }
        if (isBlank(name)) {
            throw new ValidationException("Module name is required.");
        }

        int credits = parseCredits(creditsText);

        boolean codeChanged = originalCode == null || !originalCode.equalsIgnoreCase(code.trim());
        if (codeChanged && modules.containsCode(code.trim())) {
            throw new ValidationException(
                    "Module code \"" + code.trim() + "\" already exists. Duplicate categories are not allowed.");
        }
        if (credits < 0 || credits > 200) {
            throw new ValidationException("Credits must be between 0 and 200.");
        }
    }

    /**
     * Validates coursework fields and returns the parsed values the caller needs.
     *
     * @throws ValidationException when any field breaks a rule
     */
    public CourseworkInput validateCoursework(String title,
                                              String description,
                                              String moduleCode,
                                              String dueDateText,
                                              String hoursText,
                                              ModuleRepository modules) throws ValidationException {
        if (isBlank(title)) {
            throw new ValidationException("Title is required and must not be empty.");
        }
        if (title.trim().length() > 80) {
            throw new ValidationException("Title must be 80 characters or fewer.");
        }
        if (isBlank(moduleCode)) {
            throw new ValidationException("Please choose a module.");
        }
        Module module = modules.findByCode(moduleCode.trim());
        if (module == null) {
            throw new ValidationException("Module \"" + moduleCode.trim() + "\" does not exist.");
        }

        LocalDate dueDate = parseDate(dueDateText);

        double hours = parseHours(hoursText);

        return new CourseworkInput(title.trim(),
                description == null ? "" : description.trim(),
                module.getCode(),
                dueDate,
                hours);
    }

    /** @throws ValidationException when a study task title is empty */
    public void validateTask(String title) throws ValidationException {
        if (isBlank(title)) {
            throw new ValidationException("Task description is required.");
        }
        if (title.trim().length() > 100) {
            throw new ValidationException("Task description must be 100 characters or fewer.");
        }
    }

    /**
     * Converts text to a date, translating a bad format into a clear message.
     * {@link DateTimeParseException} is a runtime exception, so it is caught here
     * rather than leaking to the event dispatch thread.
     */
    private LocalDate parseDate(String text) throws ValidationException {
        LocalDate date;
        try {
            date = DateUtils.parse(text);
        } catch (DateTimeParseException ex) {
            throw new ValidationException(
                    "Due date must be a valid date in the form yyyy-MM-dd (for example 2026-12-18).");
        }
        if (!DateUtils.isWithinReasonableRange(date)) {
            throw new ValidationException("Due date must be between "
                    + DateUtils.reasonableRangeDescription() + ".");
        }
        return date;
    }

    /**
     * Converts text to hours.
     * {@link NumberFormatException} from {@link Double#parseDouble(String)} is
     * caught explicitly and reported as a validation message.
     */
    private double parseHours(String text) throws ValidationException {
        if (isBlank(text)) {
            throw new ValidationException("Estimated hours is required.");
        }
        double hours;
        try {
            hours = Double.parseDouble(text.trim());
        } catch (NumberFormatException ex) {
            throw new ValidationException("Estimated hours must be a number (for example 4 or 2.5).");
        }
        if (Double.isNaN(hours) || Double.isInfinite(hours)) {
            throw new ValidationException("Estimated hours must be a finite number.");
        }
        if (hours < 0) {
            throw new ValidationException("Estimated hours cannot be negative.");
        }
        if (hours > 1000) {
            throw new ValidationException("Estimated hours looks unrealistic; please enter 1000 or fewer.");
        }
        return hours;
    }

    /**
     * Converts credits text.
     * throws ValidationException on a non-numeric value.
     */
    private int parseCredits(String text) throws ValidationException {
        if (isBlank(text)) {
            throw new ValidationException("Credits is required.");
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException ex) {
            throw new ValidationException("Credits must be a whole number (for example 20).");
        }
    }

    private boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }

    /** Small value object carrying validated coursework fields. */
    public static final class CourseworkInput {
        private final String title;
        private final String description;
        private final String moduleCode;
        private final LocalDate dueDate;
        private final double estimatedHours;

        CourseworkInput(String title,
                        String description,
                        String moduleCode,
                        LocalDate dueDate,
                        double estimatedHours) {
            this.title = title;
            this.description = description;
            this.moduleCode = moduleCode;
            this.dueDate = dueDate;
            this.estimatedHours = estimatedHours;
        }

        public String getTitle() {
            return title;
        }

        public String getDescription() {
            return description;
        }

        public String getModuleCode() {
            return moduleCode;
        }

        public LocalDate getDueDate() {
            return dueDate;
        }

        public double getEstimatedHours() {
            return estimatedHours;
        }
    }
}
