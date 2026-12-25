package com.academicplanner.model;

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * A recurring weekly teaching session managed by Teacher/Admin.
 */
public class TeachingSchedule {

    private String id;
    private String moduleCode;
    private String className;
    private DayOfWeek dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
    private String room;
    private String teacherName;

    public TeachingSchedule(String id,
                            String moduleCode,
                            String className,
                            DayOfWeek dayOfWeek,
                            LocalTime startTime,
                            LocalTime endTime,
                            String room,
                            String teacherName) {
        this.id = id;
        this.moduleCode = moduleCode;
        this.className = className;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.room = room;
        this.teacherName = teacherName;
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

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public void setDayOfWeek(DayOfWeek dayOfWeek) {
        this.dayOfWeek = dayOfWeek;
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

    public String getRoom() {
        return room;
    }

    public void setRoom(String room) {
        this.room = room;
    }

    public String getTeacherName() {
        return teacherName;
    }

    public void setTeacherName(String teacherName) {
        this.teacherName = teacherName;
    }

    public TeachingSchedule copy() {
        return new TeachingSchedule(id, moduleCode, className, dayOfWeek,
                startTime, endTime, room, teacherName);
    }
}
