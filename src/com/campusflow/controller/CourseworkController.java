package com.campusflow.controller;

import com.campusflow.model.Coursework;
import com.campusflow.model.Status;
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
import java.time.LocalDateTime;

/**
 * Coordinates coursework CRUD: validate, mutate the model, record an undo action,
 * persist, then tell the view to refresh.
 */
public class CourseworkController {

    private final CourseworkRepository courseworks;
    private final ModuleRepository modules;
    private final StudyTaskRepository tasks;
    private final UndoManager undoManager;
    private final ValidationService validation;
    private final PersistenceService persistence;

    private AppListener listener;

    public CourseworkController(CourseworkRepository courseworks,
                                ModuleRepository modules,
                                StudyTaskRepository tasks,
                                UndoManager undoManager,
                                ValidationService validation,
                                PersistenceService persistence) {
        this.courseworks = courseworks;
        this.modules = modules;
        this.tasks = tasks;
        this.undoManager = undoManager;
        this.validation = validation;
        this.persistence = persistence;
    }

    public void setListener(AppListener listener) {
        this.listener = listener;
    }

    /**
     * Creates a record after validating the raw form input.
     *
     * @throws ValidationException when a field is invalid
     */
    public Coursework add(String title,
                          String description,
                          String moduleCode,
                          String dueDateText,
                          String hoursText) throws ValidationException {
        ValidationService.CourseworkInput input =
                validation.validateCoursework(title, description, moduleCode, dueDateText, hoursText, modules);

        Coursework created = new Coursework(IdGenerator.nextId(),
                input.getTitle(),
                input.getDescription(),
                input.getModuleCode(),
                input.getDueDate(),
                input.getEstimatedHours(),
                com.campusflow.model.Priority.MEDIUM,
                Status.NOT_STARTED,
                LocalDateTime.now());

        courseworks.add(created);
        undoManager.push(new UndoAction("Add \"" + created.getTitle() + "\"",
                () -> {
                    courseworks.delete(created.getId());
                    changed("Undid adding \"" + created.getTitle() + "\"");
                },
                () -> {
                    courseworks.add(created);
                    changed("Redid adding \"" + created.getTitle() + "\"");
                }));

        changed("Added \"" + created.getTitle() + "\"");
        return created;
    }

    /**
     * Replaces the editable fields of an existing record.
     *
     * @throws ValidationException when a field is invalid
     */
    public void update(String id,
                       String title,
                       String description,
                       String moduleCode,
                       String dueDateText,
                       String hoursText,
                       com.campusflow.model.Priority priority,
                       Status status) throws ValidationException {
        Coursework existing = courseworks.findById(id);
        if (existing == null) {
            throw new ValidationException("That coursework record no longer exists.");
        }

        ValidationService.CourseworkInput input =
                validation.validateCoursework(title, description, moduleCode, dueDateText, hoursText, modules);

        Coursework before = existing.copy();

        existing.setTitle(input.getTitle());
        existing.setDescription(input.getDescription());
        existing.setModuleCode(input.getModuleCode());
        existing.setDueDate(input.getDueDate());
        existing.setEstimatedHours(input.getEstimatedHours());
        existing.setPriority(priority);
        existing.setStatus(status);

        Coursework after = existing.copy();
        undoManager.push(new UndoAction("Edit \"" + before.getTitle() + "\"",
                () -> restore(before, "Undid edit of \"" + before.getTitle() + "\""),
                () -> restore(after, "Redid edit of \"" + after.getTitle() + "\"")));

        changed("Updated \"" + after.getTitle() + "\"");
    }

    /** Deletes a record and every study task that belongs to it. */
    public void delete(String id) {
        Coursework removed = courseworks.delete(id);
        if (removed == null) {
            return;
        }
        int removedTasks = tasks.deleteFor(id);

        undoManager.push(new UndoAction("Delete \"" + removed.getTitle() + "\"",
                () -> {
                    courseworks.add(removed);
                    changed("Restored \"" + removed.getTitle() + "\"");
                },
                () -> {
                    courseworks.delete(id);
                    tasks.deleteFor(id);
                    changed("Deleted \"" + removed.getTitle() + "\" again");
                }));

        String suffix = removedTasks > 0 ? " and " + removedTasks + " study task(s)" : "";
        changed("Deleted \"" + removed.getTitle() + "\"" + suffix);
    }

    /** Cycles a record forward through the status values. */
    public void advanceStatus(String id) {
        Coursework existing = courseworks.findById(id);
        if (existing == null) {
            return;
        }
        Status before = existing.getStatus();
        Status next = before == Status.NOT_STARTED ? Status.IN_PROGRESS
                : before == Status.IN_PROGRESS ? Status.SUBMITTED
                : Status.NOT_STARTED;
        existing.setStatus(next);

        undoManager.push(new UndoAction("Status of \"" + existing.getTitle() + "\"",
                () -> {
                    Coursework current = courseworks.findById(id);
                    if (current != null) {
                        current.setStatus(before);
                    }
                    changed("Status reverted");
                },
                () -> {
                    Coursework current = courseworks.findById(id);
                    if (current != null) {
                        current.setStatus(next);
                    }
                    changed("Status reapplied");
                }));

        changed("\"" + existing.getTitle() + "\" is now " + next.getLabel().toLowerCase());
    }

    public CourseworkRepository getRepository() {
        return courseworks;
    }

    /** Undoes the last action recorded anywhere in the application. */
    public void undo() {
        if (!undoManager.undo()) {
            notifyError("Nothing to undo.");
            return;
        }
        notifyChanged("Undone");
    }

    /** Redoes the last undone action. */
    public void redo() {
        if (!undoManager.redo()) {
            notifyError("Nothing to redo.");
            return;
        }
        notifyChanged("Redone");
    }

    private void restore(Coursework snapshot, String message) {
        courseworks.update(snapshot.copy());
        changed(message);
    }

    /** Saves, then notifies. A save failure is reported but the in-memory change stands. */
    private void changed(String message) {
        persist();
        notifyChanged(message);
    }

    private void persist() {
        try {
            persistence.save(modules, courseworks, tasks);
        } catch (IOException ex) {
            notifyError("Could not save your data: " + ex.getMessage());
        }
    }

    private void notifyChanged(String message) {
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
