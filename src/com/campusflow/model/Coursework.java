package com.campusflow.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A single piece of coursework (the CampusFlow equivalent of the brief's "Expense").
 * This is the main record the application creates, reads, updates and deletes.
 */
public class Coursework {

    private String id;
    private String title;
    private String description;
    private String moduleCode;
    private LocalDate dueDate;
    private double estimatedHours;
    private Priority priority;
    private Status status;
    private LocalDateTime createdAt;

    public Coursework(String id,
                      String title,
                      String description,
                      String moduleCode,
                      LocalDate dueDate,
                      double estimatedHours,
                      Priority priority,
                      Status status,
                      LocalDateTime createdAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.moduleCode = moduleCode;
        this.dueDate = dueDate;
        this.estimatedHours = estimatedHours;
        this.priority = priority;
        this.status = status;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getModuleCode() {
        return moduleCode;
    }

    public void setModuleCode(String moduleCode) {
        this.moduleCode = moduleCode;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /** True when the due date is before today and the work is not yet submitted. */
    public boolean isOverdue() {
        return dueDate != null
                && dueDate.isBefore(LocalDate.now())
                && status != Status.SUBMITTED;
    }

    /** Copy used by the undo history so an edit can be reversed exactly. */
    public Coursework copy() {
        return new Coursework(id, title, description, moduleCode, dueDate,
                estimatedHours, priority, status, createdAt);
    }

    @Override
    public String toString() {
        return title + " (" + moduleCode + ")";
    }
}
