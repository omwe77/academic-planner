package com.campusflow.controller;

import com.campusflow.model.StudyTask;
import com.campusflow.model.UndoAction;
import com.campusflow.repository.CourseworkRepository;
import com.campusflow.repository.ModuleRepository;
import com.campusflow.repository.StudyTaskRepository;
import com.campusflow.repository.UndoManager;
import com.campusflow.service.PersistenceService;
import com.campusflow.service.ValidationException;
import com.campusflow.service.ValidationService;
import com.campusflow.util.IdGenerator;

import java.util.LinkedList;
import java.util.List;

/**
 * Manages the study-task checklist stored in a linked list.
 */
public class StudyTaskController {

    private final StudyTaskRepository tasks;
    private final CourseworkRepository courseworks;
    private final ModuleRepository modules;
    private final UndoManager undoManager;
    private final ValidationService validation;
    private final PersistenceService persistence;
    private final SessionContext session;
    private final Runnable saveAll;

    private AppListener listener;

    public StudyTaskController(StudyTaskRepository tasks,
                               CourseworkRepository courseworks,
                               ModuleRepository modules,
                               UndoManager undoManager,
                               ValidationService validation,
                               PersistenceService persistence,
                               SessionContext session,
                               Runnable saveAll) {
        this.tasks = tasks;
        this.courseworks = courseworks;
        this.modules = modules;
        this.undoManager = undoManager;
        this.validation = validation;
        this.persistence = persistence;
        this.session = session;
        this.saveAll = saveAll;
    }

    public void setListener(AppListener listener) {
        this.listener = listener;
    }

    /**
     * Adds a task to an existing piece of coursework.
     *
     * @throws ValidationException when the coursework reference is missing or the title is empty
     */
    public void add(String courseworkId, String title) throws ValidationException {
        session.requireAuthenticated();
        if (courseworkId == null || courseworkId.trim().isEmpty()) {
            throw new ValidationException("Please choose a coursework for this task.");
        }
        if (courseworks.findById(courseworkId) == null) {
            throw new ValidationException("That coursework record does not exist.");
        }
        validation.validateTask(title);
        StudyTask created = new StudyTask(nextUniqueId(), courseworkId, currentOwnerId(), title.trim(), false);
        tasks.add(created);

        undoManager.push(new UndoAction("Add task \"" + created.getTitle() + "\"",
                () -> {
                    tasks.delete(created.getId());
                    changed("Undid adding task");
                },
                () -> {
                    tasks.add(created);
                    changed("Redid adding task");
                }));

        changed("Added study task");
    }

    /**
     * Renames an existing study task owned by the current user.
     *
     * @throws ValidationException when the title is blank or exceeds 100 characters
     */
    public void update(String taskId, String newTitle) throws ValidationException {
        session.requireAuthenticated();
        StudyTask task = tasks.findById(taskId);
        if (task == null || !canModify(task)) {
            throw new ValidationException("That study task could not be found.");
        }
        validation.validateTask(newTitle);
        String before = task.getTitle();
        String after = newTitle.trim();
        task.setTitle(after);

        undoManager.push(new UndoAction("Edit task \"" + before + "\"",
                () -> {
                    StudyTask current = tasks.findById(taskId);
                    if (current != null) {
                        current.setTitle(before);
                    }
                    changed("Task edit reverted");
                },
                () -> {
                    StudyTask current = tasks.findById(taskId);
                    if (current != null) {
                        current.setTitle(after);
                    }
                    changed("Task edit reapplied");
                }));

        changed("Updated study task");
    }

    public void toggle(String taskId) {
        session.requireAuthenticated();
        StudyTask task = tasks.findById(taskId);
        if (task == null || !canModify(task)) {
            return;
        }
        boolean before = task.isDone();
        task.setDone(!before);

        undoManager.push(new UndoAction("Toggle task \"" + task.getTitle() + "\"",
                () -> {
                    StudyTask current = tasks.findById(taskId);
                    if (current != null) {
                        current.setDone(before);
                    }
                    changed("Task reverted");
                },
                () -> {
                    StudyTask current = tasks.findById(taskId);
                    if (current != null) {
                        current.setDone(!before);
                    }
                    changed("Task reapplied");
                }));

        changed(task.isDone() ? "Task completed" : "Task reopened");
    }

    public void delete(String taskId) {
        session.requireAuthenticated();
        StudyTask removed = tasks.findById(taskId);
        if (removed == null || !canModify(removed)) {
            return;
        }
        int position = tasks.indexOf(taskId);
        tasks.delete(taskId);

        undoManager.push(new UndoAction("Delete task \"" + removed.getTitle() + "\"",
                () -> {
                    tasks.add(position, removed);
                    changed("Restored task");
                },
                () -> {
                    tasks.delete(taskId);
                    changed("Deleted task again");
                }));

        changed("Deleted study task");
    }

    public List<StudyTask> listFor(String courseworkId) {
        List<StudyTask> all = tasks.listFor(courseworkId);
        if (!session.isStudent()) {
            return all;
        }
        String studentId = session.getCurrentUser().getId();
        List<StudyTask> owned = new LinkedList<>();
        for (StudyTask task : all) {
            if (studentId.equals(task.getStudentId())) {
                owned.add(task);
            }
        }
        return owned;
    }

    private String currentOwnerId() {
        return session.isAuthenticated() ? session.getCurrentUser().getId() : "local";
    }

    private boolean canModify(StudyTask task) {
        if (!session.isAuthenticated()) {
            return false;
        }
        if (!session.isStudent()) {
            return true;
        }
        return session.getCurrentUser().getId().equals(task.getStudentId());
    }

    public StudyTaskRepository getRepository() {
        return tasks;
    }

    /** Draws ids until one is unused, so a random collision cannot overwrite a task. */
    private String nextUniqueId() {
        String id = IdGenerator.nextId();
        while (tasks.findById(id) != null) {
            id = IdGenerator.nextId();
        }
        return id;
    }

    private void changed(String message) {
        try {
            saveAll.run();
        } catch (RuntimeException ex) {
            notifyError("Could not save your data: " + ex.getMessage());
        }
        if (listener != null) {
            listener.dataChanged(message);
        }
    }

    private void notifyError(String message) {
        if (listener != null) {
            listener.error(message);
        }
    }
}
