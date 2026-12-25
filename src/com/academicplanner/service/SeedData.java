package com.academicplanner.service;

import com.academicplanner.model.Coursework;
import com.academicplanner.model.ExamSchedule;
import com.academicplanner.model.Priority;
import com.academicplanner.model.Status;
import com.academicplanner.model.TeachingSchedule;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Creates the demonstration records loaded on first run.
 *
 * <p>The coursework brief requires at least five records to be present when the
 * dashboard opens (page 5). Seeding only happens when no data file exists, so a
 * student's own records are never overwritten.</p>
 */
public final class SeedData {

    private SeedData() {
        // utility class
    }

    /** @return a realistic first-run coursework list (at least five records) */
    public static List<Coursework> coursework() {
        LocalDate today = LocalDate.now();
        List<Coursework> courseworks = new java.util.ArrayList<>();

        courseworks.add(build("Systems report",
                "Write the 12,000 word course report",
                "CS5003NI", today.plusDays(9), 14.0, Priority.HIGH, Status.IN_PROGRESS));

        courseworks.add(build("Sort algorithm sheet",
                "Hand-trace insertion and merge sort on the sample data",
                "CS5003NI", today.minusDays(2), 4.0, Priority.MEDIUM, Status.NOT_STARTED));

        courseworks.add(build("Database normalisation",
                "Third normal form exercises, questions 1 to 6",
                "CS5002NI", today.plusDays(3), 6.5, Priority.MEDIUM, Status.NOT_STARTED));

        courseworks.add(build("Network design lab",
                "Subnet the given address plan and document the topology",
                "CS5001NI", today.plusDays(16), 8.0, Priority.LOW, Status.NOT_STARTED));

        courseworks.add(build("Agile reflection",
                "Reflect on the sprint review and update the risk log",
                "CS5004NI", today.minusDays(6), 2.5, Priority.LOW, Status.SUBMITTED));

        courseworks.add(build("Usability test plan",
                "Prepare five tasks and a consent form for the pilot study",
                "CS5002NI", today.plusDays(6), 5.0, Priority.HIGH, Status.IN_PROGRESS));

        return courseworks;
    }

    /** @return realistic first-run teaching timetable entries */
    public static List<TeachingSchedule> schedules() {
        List<TeachingSchedule> list = new java.util.ArrayList<>();
        list.add(new TeachingSchedule(com.academicplanner.util.IdGenerator.nextId(),
                "CS5003NI", "L5C1", DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(11, 0), "LT-201", "Mr. Sudip Dahal"));
        list.add(new TeachingSchedule(com.academicplanner.util.IdGenerator.nextId(),
                "CS5002NI", "L5C1", DayOfWeek.TUESDAY,
                LocalTime.of(11, 30), LocalTime.of(13, 30), "Lab-3B", "Ms. Priya Sharma"));
        list.add(new TeachingSchedule(com.academicplanner.util.IdGenerator.nextId(),
                "CS5001NI", "L5C1", DayOfWeek.WEDNESDAY,
                LocalTime.of(14, 0), LocalTime.of(16, 0), "NetLab-1", "Mr. Bikash Thapa"));
        list.add(new TeachingSchedule(com.academicplanner.util.IdGenerator.nextId(),
                "CS5004NI", "L5C1", DayOfWeek.THURSDAY,
                LocalTime.of(10, 0), LocalTime.of(12, 0), "Room-402", "Dr. Anita Gurung"));
        return list;
    }

    /** @return realistic first-run examination schedule entries */
    public static List<ExamSchedule> exams() {
        LocalDate today = LocalDate.now();
        List<ExamSchedule> list = new java.util.ArrayList<>();
        list.add(new ExamSchedule(com.academicplanner.util.IdGenerator.nextId(),
                "CS5003NI", "L5C1", today.plusDays(21),
                LocalTime.of(9, 30), LocalTime.of(11, 30), "Main Hall A",
                "Bring student ID; no programmable calculators."));
        list.add(new ExamSchedule(com.academicplanner.util.IdGenerator.nextId(),
                "CS5002NI", "L5C1", today.plusDays(25),
                LocalTime.of(13, 30), LocalTime.of(15, 30), "Exam Room 204",
                "Closed-book SQL and normalisation paper."));
        return list;
    }

    private static Coursework build(String title,
                                    String description,
                                    String moduleCode,
                                    LocalDate dueDate,
                                    double hours,
                                    Priority priority,
                                    Status status) {
        return new Coursework(com.academicplanner.util.IdGenerator.nextId(),
                title,
                description,
                moduleCode,
                dueDate,
                hours,
                priority,
                status,
                LocalDateTime.now());
    }
}
