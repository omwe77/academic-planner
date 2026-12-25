package com.academicplanner.model;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * An examination schedule entry managed by Teacher/Admin.
 */
public class ExamSchedule {

    private String id;
    private String moduleCode;
    private String className;
    private LocalDate examDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String venue;
    private String instructions;

    public ExamSchedule(String id,
                        String moduleCode,
                        String className,
                        LocalDate examDate,
                        LocalTime startTime,
                        LocalTime endTime,
                        String venue,
                        String instructions) {
        this.id = id;
        this.moduleCode = moduleCode;
        this.className = className;
        this.examDate = examDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.venue = venue;
        this.instructions = instructions;
    }

    public String getId() {
        return id;
    }

    public String getModuleCode() {
        return moduleCode;
    }

    public void setModuleCode(String moduleCode) {
        this.moduleCode = moduleCode;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public LocalDate getExamDate() {
        return examDate;
    }

    public void setExamDate(LocalDate examDate) {
        this.examDate = examDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public String getInstructions() {
        return instructions;
    }

    public void setInstructions(String instructions) {
        this.instructions = instructions;
    }

    public ExamSchedule copy() {
        return new ExamSchedule(id, moduleCode, className, examDate,
                startTime, endTime, venue, instructions);
    }
}
