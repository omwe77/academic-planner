package com.academicplanner.repository;

import com.academicplanner.model.TeachingSchedule;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stores teaching timetable sessions in an {@link ArrayList}.
 */
public class TeachingScheduleRepository {

    private final List<TeachingSchedule> schedules = new ArrayList<>();

    public void add(TeachingSchedule schedule) {
        if (schedule == null) {
            throw new IllegalArgumentException("Schedule must not be null.");
        }
        schedules.add(schedule);
    }

    public void add(int index, TeachingSchedule schedule) {
        if (schedule == null) {
            throw new IllegalArgumentException("Schedule must not be null.");
        }
        int pos = Math.max(0, Math.min(index, schedules.size()));
        schedules.add(pos, schedule);
    }

    public int indexOf(String id) {
        for (int i = 0; i < schedules.size(); i++) {
            if (schedules.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    public boolean update(TeachingSchedule updated) {
        for (int i = 0; i < schedules.size(); i++) {
            if (schedules.get(i).getId().equals(updated.getId())) {
                schedules.set(i, updated);
                return true;
            }
        }
        return false;
    }

    public TeachingSchedule delete(String id) {
        for (int i = 0; i < schedules.size(); i++) {
            if (schedules.get(i).getId().equals(id)) {
                return schedules.remove(i);
            }
        }
        return null;
    }

    public TeachingSchedule findById(String id) {
        for (TeachingSchedule s : schedules) {
            if (s.getId().equals(id)) {
                return s;
            }
        }
        return null;
    }

    /**
     * Checks for an overlapping session on the same day in the same room or for
     * the same class.
     */
    public TeachingSchedule findConflict(DayOfWeek day,
                                         LocalTime start,
                                         LocalTime end,
                                         String room,
                                         String className,
                                         String excludeId) {
        for (TeachingSchedule s : schedules) {
            if (excludeId != null && excludeId.equals(s.getId())) {
                continue;
            }
            if (s.getDayOfWeek() != day) {
                continue;
            }
            boolean overlaps = start.isBefore(s.getEndTime()) && end.isAfter(s.getStartTime());
            if (!overlaps) {
                continue;
            }
            boolean sameRoom = room != null && !room.trim().isEmpty()
                    && s.getRoom().equalsIgnoreCase(room.trim());
            boolean sameClass = className != null && !className.trim().isEmpty()
                    && s.getClassName().equalsIgnoreCase(className.trim());
            if (sameRoom || sameClass) {
                return s;
            }
        }
        return null;
    }

    public boolean referencesModule(String moduleCode) {
        for (TeachingSchedule s : schedules) {
            if (s.getModuleCode().equalsIgnoreCase(moduleCode)) {
                return true;
            }
        }
        return false;
    }

    public List<TeachingSchedule> getAll() {
        return Collections.unmodifiableList(schedules);
    }

    public void replaceAll(List<TeachingSchedule> loaded) {
        schedules.clear();
        if (loaded != null) {
            schedules.addAll(loaded);
        }
    }

    public int size() {
        return schedules.size();
    }
}
