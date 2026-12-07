package com.campusflow.controller;

import com.campusflow.model.Coursework;
import com.campusflow.model.Status;
import com.campusflow.repository.CourseworkRepository;

import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Derives the dashboard figures from live repository data on every call, so the
 * numbers cannot go stale after a CRUD operation.
 */
public class DashboardController {

    private final CourseworkRepository courseworks;

    public DashboardController(CourseworkRepository courseworks) {
        this.courseworks = courseworks;
    }

    public int totalRecords() {
        return courseworks.size();
    }

    public int submittedCount() {
        return (int) courseworks.getAll().stream()
                .filter(c -> c.getStatus() == Status.SUBMITTED)
                .count();
    }

    public int overdueCount() {
        return (int) courseworks.getAll().stream()
                .filter(Coursework::isOverdue)
                .count();
    }

    /** Records due within the next {@code days} days that are not submitted. */
    public List<Coursework> upcoming(int days) {
        LocalDate today = LocalDate.now();
        LocalDate limit = today.plusDays(days);
        List<Coursework> result = new ArrayList<>();
        for (Coursework coursework : courseworks.getAll()) {
            LocalDate due = coursework.getDueDate();
            if (due != null && !due.isBefore(today) && !due.isAfter(limit)
                    && coursework.getStatus() != Status.SUBMITTED) {
                result.add(coursework);
            }
        }
        result.sort((a, b) -> a.getDueDate().compareTo(b.getDueDate()));
        return result;
    }

    /** Estimated hours for work due in the current ISO week, excluding submitted work. */
    public double hoursThisWeek() {
        LocalDate today = LocalDate.now();
        WeekFields fields = WeekFields.ISO;
        int week = today.get(fields.weekOfWeekBasedYear());
        int year = today.get(fields.weekBasedYear());

        double total = 0;
        for (Coursework coursework : courseworks.getAll()) {
            LocalDate due = coursework.getDueDate();
            if (due == null || coursework.getStatus() == Status.SUBMITTED) {
                continue;
            }
            if (due.getYear() == year && due.get(fields.weekOfWeekBasedYear()) == week) {
                total += coursework.getEstimatedHours();
            }
        }
        return total;
    }

    /** Estimated hours for work due in the current calendar month, excluding submitted work. */
    public double hoursThisMonth() {
        LocalDate today = LocalDate.now();
        double total = 0;
        for (Coursework coursework : courseworks.getAll()) {
            LocalDate due = coursework.getDueDate();
            if (due == null || coursework.getStatus() == Status.SUBMITTED) {
                continue;
            }
            if (due.getYear() == today.getYear() && due.getMonth() == today.getMonth()) {
                total += coursework.getEstimatedHours();
            }
        }
        return total;
    }

    /** Percentage of records that are submitted, rounded to a whole number. */
    public int completionPercent() {
        if (courseworks.isEmpty()) {
            return 0;
        }
        return (int) Math.round(submittedCount() * 100.0 / courseworks.size());
    }

    /** Recently added records, newest first, from the bounded queue. */
    public List<Coursework> recentlyAdded() {
        return courseworks.getRecentNewestFirst();
    }

    /** One-line summary for the home screen. */
    public String homeSummary() {
        if (courseworks.isEmpty()) {
            return "Add your first assignment to get started.";
        }
        return courseworks.size() + " assignments tracked \u00b7 "
                + upcoming(7).size() + " due this week \u00b7 "
                + overdueCount() + " overdue";
    }

    /** Locale-safe week label used by the dashboard caption. */
    public String weekLabel() {
        LocalDate today = LocalDate.now();
        WeekFields fields = WeekFields.of(Locale.getDefault());
        return "Week " + today.get(fields.weekOfWeekBasedYear());
    }
}
