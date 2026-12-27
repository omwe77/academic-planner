package com.academicplanner.controller;

import com.academicplanner.model.ExamSchedule;
import com.academicplanner.repository.ExamScheduleRepository;
import com.academicplanner.repository.ModuleRepository;
import com.academicplanner.service.ValidationException;
import com.academicplanner.util.DateUtils;
import com.academicplanner.util.IdGenerator;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Coordinates Teacher/Admin CRUD for examination schedules with date/time
 * validation, conflict detection, and role enforcement.
 */
public class ExamScheduleController {

    private final ExamScheduleRepository exams;
    private final ModuleRepository modules;
    private final SessionContext session;
    private final Runnable saveAll;

    private AppListener listener;

    public ExamScheduleController(ExamScheduleRepository exams,
                                  ModuleRepository modules,
                                  SessionContext session,
                                  Runnable saveAll) {
        this.exams = exams;
        this.modules = modules;
        this.session = session;
        this.saveAll = saveAll;
    }

    public void setListener(AppListener listener) {
        this.listener = listener;
    }

    public List<ExamSchedule> getAll() {
        return exams.getAll();
    }

    public ExamSchedule add(String moduleCode,
                            String className,
                            String dateText,
                            String startText,
                            String endText,
                            String venue,
                            String instructions) throws ValidationException {
        session.requireAdmin();
        ValidatedExam v = validate(null, moduleCode, className, dateText, startText, endText, venue, instructions);
        ExamSchedule created = new ExamSchedule(IdGenerator.nextId(),
                v.moduleCode, v.className, v.date, v.start, v.end, v.venue, v.instructions);
        exams.add(created);
        if (!ControllerSupport.persistAndNotify(saveAll, () -> exams.delete(created.getId()),
                listener, "Added exam for " + v.moduleCode)) {
            return null;
        }
        return created;
    }

    public boolean update(String id,
                          String moduleCode,
                          String className,
                          String dateText,
                          String startText,
                          String endText,
                          String venue,
                          String instructions) throws ValidationException {
        session.requireAdmin();
        ExamSchedule existing = exams.findById(id);
        if (existing == null) {
            throw new ValidationException("That examination record no longer exists.");
        }
        ValidatedExam v = validate(id, moduleCode, className, dateText, startText, endText, venue, instructions);
        ExamSchedule before = existing.copy();
        existing.setModuleCode(v.moduleCode);
        existing.setClassName(v.className);
        existing.setExamDate(v.date);
        existing.setStartTime(v.start);
        existing.setEndTime(v.end);
        existing.setVenue(v.venue);
        existing.setInstructions(v.instructions);
        return ControllerSupport.persistAndNotify(saveAll, () -> exams.update(before),
                listener, "Updated exam for " + v.moduleCode);
    }

    public boolean delete(String id) {
        session.requireAdmin();
        int position = exams.indexOf(id);
        ExamSchedule removed = exams.delete(id);
        if (removed == null) {
            return false;
        }
        return ControllerSupport.persistAndNotify(saveAll, () -> exams.add(position, removed),
                listener, "Deleted exam for " + removed.getModuleCode());
    }

    private ValidatedExam validate(String excludeId,
                                   String moduleCode,
                                   String className,
                                   String dateText,
                                   String startText,
                                   String endText,
                                   String venue,
                                   String instructions) throws ValidationException {
        if (moduleCode == null || moduleCode.trim().isEmpty()
                || modules.findByCode(moduleCode.trim()) == null) {
            throw new ValidationException("Please select an existing module.");
        }
        if (className == null || className.trim().isEmpty()) {
            throw new ValidationException("Class name is required.");
        }
        LocalDate date;
        try {
            date = DateUtils.parse(dateText);
        } catch (DateTimeParseException ex) {
            throw new ValidationException("Exam date must use yyyy-MM-dd format (for example 2026-12-28).");
        }
        if (!DateUtils.isWithinReasonableRange(date)) {
            throw new ValidationException("Exam date must be between "
                    + DateUtils.reasonableRangeDescription() + ".");
        }
        LocalTime start = parseTime(startText, "Start time");
        LocalTime end = parseTime(endText, "End time");
        if (!end.isAfter(start)) {
            throw new ValidationException("Exam end time must be after start time.");
        }
        if (venue == null || venue.trim().isEmpty()) {
            throw new ValidationException("Exam venue is required.");
        }
        ExamSchedule conflict = exams.findConflict(date, start, end, className, venue, excludeId);
        if (conflict != null) {
            throw new ValidationException("Exam conflict with " + conflict.getModuleCode()
                    + " (" + conflict.getClassName() + ", " + conflict.getVenue() + " "
                    + conflict.getStartTime() + "-" + conflict.getEndTime() + ").");
        }
        String cleanInstructions = instructions == null ? "" : instructions.trim();
        return new ValidatedExam(moduleCode.trim().toUpperCase(), className.trim(),
                date, start, end, venue.trim(), cleanInstructions);
    }

    private LocalTime parseTime(String text, String label) throws ValidationException {
        if (text == null || text.trim().isEmpty()) {
            throw new ValidationException(label + " is required (HH:mm).");
        }
        try {
            return LocalTime.parse(text.trim());
        } catch (DateTimeParseException ex) {
            throw new ValidationException(label + " must use 24-hour HH:mm format (for example 09:30).");
        }
    }

    private static final class ValidatedExam {
        final String moduleCode;
        final String className;
        final LocalDate date;
        final LocalTime start;
        final LocalTime end;
        final String venue;
        final String instructions;

        ValidatedExam(String moduleCode, String className, LocalDate date,
                      LocalTime start, LocalTime end, String venue, String instructions) {
            this.moduleCode = moduleCode;
            this.className = className;
            this.date = date;
            this.start = start;
            this.end = end;
            this.venue = venue;
            this.instructions = instructions;
        }
    }
}
