package com.campusflow.repository;

import com.campusflow.model.StudyTask;

import java.util.LinkedList;
import java.util.List;

/**
 * Stores checklist items in a {@link LinkedList}, the assessed structure for this
 * record type: tasks are inserted and removed frequently at arbitrary positions and
 * are never accessed by index for the table, which is exactly the access pattern a
 * linked list handles cheaply.
 */
public class StudyTaskRepository {

    private final LinkedList<StudyTask> tasks = new LinkedList<>();

    public void add(StudyTask task) {
        tasks.add(task);
    }

    /** @return true when the task was found and removed */
    public boolean delete(String id) {
        return tasks.removeIf(task -> task.getId().equals(id));
    }

    public StudyTask findById(String id) {
        for (StudyTask task : tasks) {
            if (task.getId().equals(id)) {
                return task;
            }
        }
        return null;
    }

    /** Every task belonging to one piece of coursework, in insertion order. */
    public List<StudyTask> listFor(String courseworkId) {
        List<StudyTask> result = new LinkedList<>();
        for (StudyTask task : tasks) {
            if (task.getCourseworkId().equals(courseworkId)) {
                result.add(task);
            }
        }
        return result;
    }

    /** Removes every task that belongs to a deleted piece of coursework. */
    public int deleteFor(String courseworkId) {
        int before = tasks.size();
        tasks.removeIf(task -> task.getCourseworkId().equals(courseworkId));
        return before - tasks.size();
    }

    public List<StudyTask> getAll() {
        return tasks;
    }

    public void replaceAll(List<StudyTask> loaded) {
        tasks.clear();
        tasks.addAll(loaded);
    }

    public int size() {
        return tasks.size();
    }
}
