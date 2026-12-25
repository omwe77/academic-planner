package com.academicplanner.controller;

import com.academicplanner.model.Coursework;
import com.academicplanner.model.ExamSchedule;
import com.academicplanner.model.Status;
import com.academicplanner.model.StudyTask;
import com.academicplanner.repository.CourseworkProgressRepository;
import com.academicplanner.repository.CourseworkRepository;
import com.academicplanner.repository.ExamScheduleRepository;
import com.academicplanner.repository.ModuleRepository;
import com.academicplanner.repository.StudyTaskRepository;
import com.academicplanner.repository.TeachingScheduleRepository;
import com.academicplanner.service.SearchSortService;

import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Derives dashboard figures from live repository data on every call,
 * reflecting personal student progress when signed in as a Student.
 */
public class DashboardController {

    private final CourseworkRepository courseworks;
    private final CourseworkProgressRepository progress;
    private final ExamScheduleRepository exams;
    private final ModuleRepository modules;
    private final TeachingScheduleRepository schedules;
    private final StudyTaskRepository tasks;
    private final SessionContext session;

    public DashboardController(CourseworkRepository courseworks) {
        this(courseworks, null, null, null, null, null, null);
    }

    public DashboardController(CourseworkRepository courseworks,
                               CourseworkProgressRepository progress,
                               ExamScheduleRepository exams,
                               SessionContext session) {
        this(courseworks, progress, exams, null, null, null, session);
    }

    public DashboardController(CourseworkRepository courseworks,
                               CourseworkProgressRepository progress,
                               ExamScheduleRepository exams,
                               ModuleRepository modules,
                               TeachingScheduleRepository schedules,
                               StudyTaskRepository tasks,
                               SessionContext session) {
        this.courseworks = courseworks;
        this.progress = progress;
        this.exams = exams;
        this.modules = modules;
        this.schedules = schedules;
        this.tasks = tasks;
        this.session = session;
    }

    private Status effectiveStatus(Coursework coursework) {
        if (session != null && session.isStudent() && progress != null) {
            return progress.getStatus(coursework.getId(),
                    session.getCurrentUser().getId(), Status.NOT_STARTED);
        }
        return coursework.getStatus();
    }

    private boolean isOverdue(Coursework coursework) {
        return coursework.getDueDate() != null
                && coursework.getDueDate().isBefore(LocalDate.now())
                && effectiveStatus(coursework) != Status.SUBMITTED;
    }

    public int totalRecords() {
        return courseworks.size();
    }

    public int submittedCount() {
        int count = 0;
        for (Coursework c : courseworks.getAll()) {
            if (effectiveStatus(c) == Status.SUBMITTED) {
                count++;
            }
        }
        return count;
    }

    public int overdueCount() {
        int count = 0;
        for (Coursework c : courseworks.getAll()) {
            if (isOverdue(c)) {
                count++;
            }
        }
        return count;
    }

    public int upcomingExamCount() {
        if (exams == null) {
            return 0;
        }
        LocalDate today = LocalDate.now();
        int count = 0;
        for (ExamSchedule e : exams.getAll()) {
            if (e.getExamDate() != null && !e.getExamDate().isBefore(today)) {
                count++;
            }
        }
        return count;
    }

    /** Records due within the next {@code days} days that are not submitted. */
    public List<Coursework> upcoming(int days) {
        LocalDate today = LocalDate.now();
        LocalDate limit = today.plusDays(days);
        List<Coursework> result = new ArrayList<>();
        for (Coursework coursework : courseworks.getAll()) {
            LocalDate due = coursework.getDueDate();
            if (due != null && !due.isBefore(today) && !due.isAfter(limit)
                    && effectiveStatus(coursework) != Status.SUBMITTED) {
                result.add(coursework);
            }
        }
        return SearchSortService.mergeSort(result, SearchSortService.BY_DUE_DATE_ASC);
    }

    public List<ExamSchedule> upcomingExams(int days) {
        if (exams == null) {
            return new ArrayList<>();
        }
        LocalDate today = LocalDate.now();
        LocalDate limit = today.plusDays(days);
        List<ExamSchedule> result = new ArrayList<>();
        for (ExamSchedule e : exams.getAll()) {
            LocalDate d = e.getExamDate();
            if (d != null && !d.isBefore(today) && !d.isAfter(limit)) {
                result.add(e);
            }
        }
        return SearchSortService.mergeSort(result, (a, b) -> a.getExamDate().compareTo(b.getExamDate()));
    }

    public int moduleCount() {
        return modules == null ? 0 : modules.size();
    }

    public int timetableCount() {
        return schedules == null ? 0 : schedules.size();
    }

    /** Completed and total personal study tasks for the current student (or all tasks if none). */
    public String studyTaskCompletionSummary() {
        if (tasks == null) {
            return "0 / 0";
        }
        boolean filterStudent = session != null && session.isStudent();
        String studentId = filterStudent ? session.getCurrentUser().getId() : null;
        int done = 0;
        int total = 0;
        for (StudyTask t : tasks.getAll()) {
            if (filterStudent && !studentId.equals(t.getStudentId())) {
                continue;
            }
            total++;
            if (t.isDone()) {
                done++;
            }
        }
        return done + " / " + total;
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
            if (due == null || effectiveStatus(coursework) == Status.SUBMITTED) {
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
            if (due == null || effectiveStatus(coursework) == Status.SUBMITTED) {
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
