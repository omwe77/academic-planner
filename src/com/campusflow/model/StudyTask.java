package com.campusflow.model;

/**
 * A small checklist item belonging to one piece of coursework.
 * Study tasks are stored in a {@link java.util.LinkedList} because items are
 * frequently inserted and removed at arbitrary positions.
 */
public class StudyTask {

    private String id;
    private String courseworkId;
    private String title;
    private boolean done;

    public StudyTask(String id, String courseworkId, String title, boolean done) {
        this.id = id;
        this.courseworkId = courseworkId;
        this.title = title;
        this.done = done;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCourseworkId() {
        return courseworkId;
    }

    public void setCourseworkId(String courseworkId) {
        this.courseworkId = courseworkId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public boolean isDone() {
        return done;
    }

    public void setDone(boolean done) {
        this.done = done;
    }

    @Override
    public String toString() {
        return (done ? "[x] " : "[ ] ") + title;
    }
}
