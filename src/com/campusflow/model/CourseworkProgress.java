package com.campusflow.model;

import java.time.LocalDateTime;

/**
 * Tracks an individual student's personal completion status for a shared coursework
 * definition, so updating one student's progress never alters shared definitions or
 * another student's status.
 */
public class CourseworkProgress {

    private final String courseworkId;
    private final String studentId;
    private Status status;
    private LocalDateTime updatedAt;

    public CourseworkProgress(String courseworkId,
                              String studentId,
                              Status status,
                              LocalDateTime updatedAt) {
        this.courseworkId = courseworkId;
        this.studentId = studentId;
        this.status = status;
        this.updatedAt = updatedAt;
    }

    public String getCourseworkId() {
        return courseworkId;
    }

    public String getStudentId() {
        return studentId;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
