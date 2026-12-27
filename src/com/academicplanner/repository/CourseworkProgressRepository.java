package com.academicplanner.repository;

import com.academicplanner.model.CourseworkProgress;
import com.academicplanner.model.Status;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stores per-student coursework progress so each student's status is isolated
 * from other students and from shared coursework definitions.
 */
public class CourseworkProgressRepository {

    private final List<CourseworkProgress> records = new ArrayList<>();

    public Status getStatus(String courseworkId, String studentId, Status fallback) {
        CourseworkProgress match = find(courseworkId, studentId);
        return match != null ? match.getStatus() : fallback;
    }

    public CourseworkProgress find(String courseworkId, String studentId) {
        if (courseworkId == null || studentId == null) {
            return null;
        }
        for (CourseworkProgress p : records) {
            if (p.getCourseworkId().equals(courseworkId) && p.getStudentId().equals(studentId)) {
                return p;
            }
        }
        return null;
    }

    public void setStatus(String courseworkId, String studentId, Status status) {
        CourseworkProgress existing = find(courseworkId, studentId);
        if (existing != null) {
            existing.setStatus(status);
        } else {
            records.add(new CourseworkProgress(courseworkId, studentId, status, LocalDateTime.now()));
        }
    }

    public List<CourseworkProgress> listForCoursework(String courseworkId) {
        List<CourseworkProgress> matches = new ArrayList<>();
        if (courseworkId == null) {
            return matches;
        }
        for (CourseworkProgress p : records) {
            if (courseworkId.equals(p.getCourseworkId())) {
                matches.add(new CourseworkProgress(
                        p.getCourseworkId(), p.getStudentId(), p.getStatus(), p.getUpdatedAt()));
            }
        }
        return matches;
    }

    public void restoreAll(List<CourseworkProgress> snapshots) {
        if (snapshots == null) {
            return;
        }
        for (CourseworkProgress snap : snapshots) {
            CourseworkProgress existing = find(snap.getCourseworkId(), snap.getStudentId());
            if (existing != null) {
                records.remove(existing);
            }
            records.add(new CourseworkProgress(
                    snap.getCourseworkId(), snap.getStudentId(), snap.getStatus(), snap.getUpdatedAt()));
        }
    }

    public void deleteEntry(String courseworkId, String studentId) {
        records.removeIf(p -> p.getCourseworkId().equals(courseworkId) && p.getStudentId().equals(studentId));
    }

    public void deleteForCoursework(String courseworkId) {
        records.removeIf(p -> p.getCourseworkId().equals(courseworkId));
    }

    public List<CourseworkProgress> getAll() {
        return Collections.unmodifiableList(records);
    }

    public void replaceAll(List<CourseworkProgress> loaded) {
        records.clear();
        if (loaded != null) {
            records.addAll(loaded);
        }
    }
}
