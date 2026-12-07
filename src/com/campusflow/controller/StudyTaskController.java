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

import java.io.IOException;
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

    private AppListener listener;

    public StudyTaskController(StudyTaskRepository tasks,
                               CourseworkRepository courseworks,
                               ModuleRepository modules,
                               UndoManager undoManager,
                               ValidationService validation,
                               PersistenceService persistence) {
        this.tasks = tasks;
        this.courseworks = courseworks;
        this.modules = modules;
        this.undoManager = undoManager;
        this.validation = validation;
        this.persistence = persistence;
    }

    public void setListener(AppListener listener) {
        this.listener = listener;
    }

    /** @throws ValidationException when the title is empty */
    public void add(String courseworkId, String title) throws ValidationException {
        validation.validateTask(title);
        StudyTask created = new StudyTask(IdGenerator.nextId(), courseworkId, title.trim(), false);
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

    public void toggle(String taskId) {
        StudyTask task = tasks.findById(taskId);
        if (task == null) {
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
        StudyTask removed = tasks.findById(taskId);
        if (removed == null) {
            return;
        }
        tasks.delete(taskId);

        undoManager.push(new UndoAction("Delete task \"" + removed.getTitle() + "\"",
                () -> {
                    tasks.add(removed);
                    changed("Restored task");
                },
                () -> {
                    tasks.delete(taskId);
                    changed("Deleted task again");
                }));

        changed("Deleted study task");
    }

    public List<StudyTask> listFor(String courseworkId) {
        return tasks.listFor(courseworkId);
    }

    public StudyTaskRepository getRepository() {
        return tasks;
    }

    private void changed(String message) {
        try {
            persistence.save(modules, courseworks, tasks);
        } catch (IOException ex) {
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
