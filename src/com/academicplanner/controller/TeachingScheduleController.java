package com.academicplanner.controller;

import com.academicplanner.model.TeachingSchedule;
import com.academicplanner.repository.ModuleRepository;
import com.academicplanner.repository.TeachingScheduleRepository;
import com.academicplanner.service.ValidationException;
import com.academicplanner.util.IdGenerator;

import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Coordinates Teacher/Admin CRUD for teaching timetable entries with conflict
 * detection and role enforcement.
 */
public class TeachingScheduleController {

    private final TeachingScheduleRepository schedules;
    private final ModuleRepository modules;
    private final SessionContext session;
    private final Runnable saveAll;

    private AppListener listener;

    public TeachingScheduleController(TeachingScheduleRepository schedules,
                                      ModuleRepository modules,
                                      SessionContext session,
                                      Runnable saveAll) {
        this.schedules = schedules;
        this.modules = modules;
        this.session = session;
        this.saveAll = saveAll;
    }

    public void setListener(AppListener listener) {
        this.listener = listener;
    }

    public List<TeachingSchedule> getAll() {
        return schedules.getAll();
    }

    public TeachingSchedule add(String moduleCode,
                                String className,
                                DayOfWeek day,
                                String startText,
                                String endText,
                                String room,
                                String teacherName) throws ValidationException {
        session.requireAdmin();
        ValidatedSchedule v = validate(null, moduleCode, className, day, startText, endText, room, teacherName);
        TeachingSchedule created = new TeachingSchedule(IdGenerator.nextId(),
                v.moduleCode, v.className, day, v.start, v.end, v.room, v.teacherName);
        schedules.add(created);
        persistAndNotify("Added timetable session for " + v.moduleCode);
        return created;
    }

    public void update(String id,
                       String moduleCode,
                       String className,
                       DayOfWeek day,
                       String startText,
                       String endText,
                       String room,
                       String teacherName) throws ValidationException {
        session.requireAdmin();
        TeachingSchedule existing = schedules.findById(id);
        if (existing == null) {
            throw new ValidationException("That timetable session no longer exists.");
        }
        ValidatedSchedule v = validate(id, moduleCode, className, day, startText, endText, room, teacherName);
        existing.setModuleCode(v.moduleCode);
        existing.setClassName(v.className);
        existing.setDayOfWeek(day);
        existing.setStartTime(v.start);
        existing.setEndTime(v.end);
        existing.setRoom(v.room);
        existing.setTeacherName(v.teacherName);
        persistAndNotify("Updated timetable session for " + v.moduleCode);
    }

    public void delete(String id) {
        session.requireAdmin();
        TeachingSchedule removed = schedules.delete(id);
        if (removed != null) {
            persistAndNotify("Deleted timetable session for " + removed.getModuleCode());
        }
    }

    private ValidatedSchedule validate(String excludeId,
                                       String moduleCode,
                                       String className,
                                       DayOfWeek day,
                                       String startText,
                                       String endText,
                                       String room,
                                       String teacherName) throws ValidationException {
        if (moduleCode == null || moduleCode.trim().isEmpty()
                || modules.findByCode(moduleCode.trim()) == null) {
            throw new ValidationException("Please select an existing module.");
        }
        if (className == null || className.trim().isEmpty()) {
            throw new ValidationException("Class name is required (for example L5C1).");
        }
        if (day == null) {
            throw new ValidationException("Day of week is required.");
        }
        LocalTime start = parseTime(startText, "Start time");
        LocalTime end = parseTime(endText, "End time");
        if (!end.isAfter(start)) {
            throw new ValidationException("End time must be after start time.");
        }
        if (room == null || room.trim().isEmpty()) {
            throw new ValidationException("Room is required.");
        }
        if (teacherName == null || teacherName.trim().isEmpty()) {
            throw new ValidationException("Teacher name is required.");
        }
        TeachingSchedule conflict = schedules.findConflict(day, start, end, room, className, excludeId);
        if (conflict != null) {
            throw new ValidationException("Schedule conflict with " + conflict.getModuleCode()
                    + " (" + conflict.getClassName() + ", " + conflict.getRoom() + " "
                    + conflict.getStartTime() + "-" + conflict.getEndTime() + ").");
        }
        return new ValidatedSchedule(moduleCode.trim().toUpperCase(), className.trim(),
                start, end, room.trim(), teacherName.trim());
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

    private void persistAndNotify(String message) {
        try {
            saveAll.run();
        } catch (RuntimeException ex) {
            if (ex.getCause() instanceof IOException && listener != null) {
                listener.error("Could not save data: " + ex.getCause().getMessage());
            }
        }
        if (listener != null) {
            listener.dataChanged(message);
        }
    }

    private static final class ValidatedSchedule {
        final String moduleCode;
        final String className;
        final LocalTime start;
        final LocalTime end;
        final String room;
        final String teacherName;

        ValidatedSchedule(String moduleCode, String className, LocalTime start,
                          LocalTime end, String room, String teacherName) {
            this.moduleCode = moduleCode;
            this.className = className;
            this.start = start;
            this.end = end;
            this.room = room;
            this.teacherName = teacherName;
        }
    }
}
