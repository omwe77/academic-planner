package com.academicplanner.repository;

import com.academicplanner.model.ExamSchedule;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stores examination schedules in an {@link ArrayList}.
 */
public class ExamScheduleRepository {

    private final List<ExamSchedule> exams = new ArrayList<>();

    public void add(ExamSchedule exam) {
        if (exam == null) {
            throw new IllegalArgumentException("Exam schedule must not be null.");
        }
        exams.add(exam);
    }

    public void add(int index, ExamSchedule exam) {
        if (exam == null) {
            throw new IllegalArgumentException("Exam schedule must not be null.");
        }
        int pos = Math.max(0, Math.min(index, exams.size()));
        exams.add(pos, exam);
    }

    public int indexOf(String id) {
        for (int i = 0; i < exams.size(); i++) {
            if (exams.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    public boolean update(ExamSchedule updated) {
        for (int i = 0; i < exams.size(); i++) {
            if (exams.get(i).getId().equals(updated.getId())) {
                exams.set(i, updated);
                return true;
            }
        }
        return false;
    }

    public ExamSchedule delete(String id) {
        for (int i = 0; i < exams.size(); i++) {
            if (exams.get(i).getId().equals(id)) {
                return exams.remove(i);
            }
        }
        return null;
    }

    public ExamSchedule findById(String id) {
        for (ExamSchedule e : exams) {
            if (e.getId().equals(id)) {
                return e;
            }
        }
        return null;
    }

    /**
     * Detects overlapping exams on the same date for the same class or venue.
     */
    public ExamSchedule findConflict(LocalDate date,
                                     LocalTime start,
                                     LocalTime end,
                                     String className,
                                     String venue,
                                     String excludeId) {
        for (ExamSchedule e : exams) {
            if (excludeId != null && excludeId.equals(e.getId())) {
                continue;
            }
            if (!date.equals(e.getExamDate())) {
                continue;
            }
            boolean overlaps = start.isBefore(e.getEndTime()) && end.isAfter(e.getStartTime());
            if (!overlaps) {
                continue;
            }
            boolean sameClass = className != null && !className.trim().isEmpty()
                    && e.getClassName().equalsIgnoreCase(className.trim());
            boolean sameVenue = venue != null && !venue.trim().isEmpty()
                    && e.getVenue().equalsIgnoreCase(venue.trim());
            if (sameClass || sameVenue) {
                return e;
            }
        }
        return null;
    }

    public boolean referencesModule(String moduleCode) {
        for (ExamSchedule e : exams) {
            if (e.getModuleCode().equalsIgnoreCase(moduleCode)) {
                return true;
            }
        }
        return false;
    }

    public List<ExamSchedule> getAll() {
        return Collections.unmodifiableList(exams);
    }

    public void replaceAll(List<ExamSchedule> loaded) {
        exams.clear();
        if (loaded != null) {
            exams.addAll(loaded);
        }
    }

    public int size() {
        return exams.size();
    }
}
