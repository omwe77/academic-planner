package com.academicplanner.repository;

import com.academicplanner.model.StudyTask;

import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

/**
 * Stores checklist items in a {@link LinkedList}, the assessed structure for this
 * record type: tasks are inserted and removed frequently at arbitrary positions and
 * are never accessed by index for the table, which is exactly the access pattern a
 * linked list handles cheaply.
 */
public class StudyTaskRepository {

    private final LinkedList<StudyTask> tasks = new LinkedList<>();

    /**
     * Appends a task.
     *
     * @throws IllegalArgumentException when a task with the same id already exists
     */
    public void add(StudyTask task) {
        requireUniqueId(task);
        tasks.add(task);
    }

    /** Inserts a task at a specific position, used to restore a deletion in place. */
    public void add(int index, StudyTask task) {
        requireUniqueId(task);
        int position = Math.max(0, Math.min(index, tasks.size()));
        tasks.add(position, task);
    }

    /** @return the position of the task, or -1 when it is not stored */
    public int indexOf(String id) {
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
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

    /**
     * A defensive copy: callers cannot mutate the stored list or the stored tasks
     * through the returned objects.
     */
    public List<StudyTask> getAll() {
        List<StudyTask> copy = new LinkedList<>();
        for (StudyTask task : tasks) {
            copy.add(task.copy());
        }
        return copy;
    }

    /**
     * Replaces the whole list, rejecting duplicate ids before the existing data is
     * touched so a failed load cannot leave the repository partially emptied.
     */
    public void replaceAll(List<StudyTask> loaded) {
        Set<String> incomingIds = new HashSet<>();
        for (StudyTask task : loaded) {
            String id = task.getId();
            if (!incomingIds.add(id) || findById(id) != null) {
                throw new IllegalArgumentException(
                        "A study task with id \"" + id + "\" already exists.");
            }
        }

        tasks.clear();
        for (StudyTask task : loaded) {
            add(task);
        }
    }

    public int size() {
        return tasks.size();
    }

    private void requireUniqueId(StudyTask task) {
        if (findById(task.getId()) != null) {
            throw new IllegalArgumentException(
                    "A study task with id \"" + task.getId() + "\" already exists.");
        }
    }
}
