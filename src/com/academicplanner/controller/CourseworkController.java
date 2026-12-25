package com.academicplanner.controller;

import com.academicplanner.model.Coursework;
import com.academicplanner.model.Status;
import com.academicplanner.model.StudyTask;
import com.academicplanner.model.UndoAction;
import com.academicplanner.repository.CourseworkProgressRepository;
import com.academicplanner.repository.CourseworkRepository;
import com.academicplanner.repository.ModuleRepository;
import com.academicplanner.repository.StudyTaskRepository;
import com.academicplanner.repository.UndoManager;
import com.academicplanner.service.PersistenceService;
import com.academicplanner.service.SearchSortService;
import com.academicplanner.service.ValidationException;
import com.academicplanner.service.ValidationService;
import com.academicplanner.util.IdGenerator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Coordinates coursework CRUD: validate, mutate the model, record an undo action,
 * persist, then tell the view to refresh.
 */
public class CourseworkController {

    private final CourseworkRepository courseworks;
    private final ModuleRepository modules;
    private final StudyTaskRepository tasks;
    private final CourseworkProgressRepository progressRepository;
    private final UndoManager undoManager;
    private final ValidationService validation;
    private final PersistenceService persistence;
    private final SessionContext session;
    private final Runnable saveAll;

    private AppListener listener;

    public CourseworkController(CourseworkRepository courseworks,
                                ModuleRepository modules,
                                StudyTaskRepository tasks,
                                CourseworkProgressRepository progressRepository,
                                UndoManager undoManager,
                                ValidationService validation,
                                PersistenceService persistence,
                                SessionContext session,
                                Runnable saveAll) {
        this.courseworks = courseworks;
        this.modules = modules;
        this.tasks = tasks;
        this.progressRepository = progressRepository;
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
     * Creates a record after validating the raw form input.
     *
     * @throws ValidationException when a field is invalid
     */
    public Coursework add(String title,
                          String description,
                          String moduleCode,
                          String dueDateText,
                          String hoursText) throws ValidationException {
        return add(title, description, moduleCode, dueDateText, hoursText,
                com.academicplanner.model.Priority.MEDIUM, Status.NOT_STARTED);
    }

    /**
     * Creates a record with explicit priority and initial status.
     *
     * @throws ValidationException when a field is invalid
     */
    public Coursework add(String title,
                          String description,
                          String moduleCode,
                          String dueDateText,
                          String hoursText,
                          com.academicplanner.model.Priority priority,
                          Status status) throws ValidationException {
        session.requireAdmin();
        ValidationService.CourseworkInput input =
                validation.validateCoursework(title, description, moduleCode, dueDateText, hoursText, modules);

        com.academicplanner.model.Priority chosenPriority =
                priority == null ? com.academicplanner.model.Priority.MEDIUM : priority;
        Status chosenStatus = status == null ? Status.NOT_STARTED : status;

        Coursework created = new Coursework(IdGenerator.nextId(),
                input.getTitle(),
                input.getDescription(),
                input.getModuleCode(),
                input.getDueDate(),
                input.getEstimatedHours(),
                chosenPriority,
                chosenStatus,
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
                       com.academicplanner.model.Priority priority,
                       Status status) throws ValidationException {
        session.requireAdmin();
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
        session.requireAdmin();
        Coursework removed = courseworks.delete(id);
        if (removed == null) {
            return;
        }
        progressRepository.deleteForCoursework(id);

        // Snapshot the tasks that cascade with this record, together with their list
        // positions, so undo can put each one back exactly where it was.
        List<StudyTask> cascade = new ArrayList<>();
        List<Integer> positions = new ArrayList<>();
        List<StudyTask> ordered = tasks.getAll();
        for (int i = 0; i < ordered.size(); i++) {
            if (id.equals(ordered.get(i).getCourseworkId())) {
                cascade.add(ordered.get(i).copy());
                positions.add(i);
            }
        }
        tasks.deleteFor(id);

        undoManager.push(new UndoAction("Delete \"" + removed.getTitle() + "\"",
                () -> {
                    courseworks.add(removed);
                    for (int i = 0; i < cascade.size(); i++) {
                        tasks.add(positions.get(i), cascade.get(i).copy());
                    }
                    changed("Restored \"" + removed.getTitle() + "\"");
                },
                () -> {
                    courseworks.delete(id);
                    tasks.deleteFor(id);
                    changed("Deleted \"" + removed.getTitle() + "\" again");
                }));

        String suffix = cascade.isEmpty() ? "" : " and " + cascade.size() + " study task(s)";
        changed("Deleted \"" + removed.getTitle() + "\"" + suffix);
    }

    /** Returns the status visible to the current user (student-personal or shared). */
    public Status effectiveStatus(Coursework coursework) {
        if (coursework == null) {
            return Status.NOT_STARTED;
        }
        if (session.isStudent()) {
            return progressRepository.getStatus(coursework.getId(),
                    session.getCurrentUser().getId(), Status.NOT_STARTED);
        }
        return coursework.getStatus();
    }

    /** Cycles status forward: personal progress for Student, shared status for Admin. */
    public void advanceStatus(String id) {
        session.requireAuthenticated();
        Coursework existing = courseworks.findById(id);
        if (existing == null) {
            return;
        }
        Status before = effectiveStatus(existing);
        Status next = before == Status.NOT_STARTED ? Status.IN_PROGRESS
                : before == Status.IN_PROGRESS ? Status.SUBMITTED
                : Status.NOT_STARTED;

        if (session.isStudent()) {
            String studentId = session.getCurrentUser().getId();
            progressRepository.setStatus(id, studentId, next);
            undoManager.push(new UndoAction("Progress of \"" + existing.getTitle() + "\"",
                    () -> {
                        progressRepository.setStatus(id, studentId, before);
                        changed("Progress reverted");
                    },
                    () -> {
                        progressRepository.setStatus(id, studentId, next);
                        changed("Progress reapplied");
                    }));
        } else {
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
        }

        changed("\"" + existing.getTitle() + "\" is now " + next.getLabel().toLowerCase());
    }

    public List<Coursework> sort(SearchSortService.SortField field, boolean ascending) {
        return SearchSortService.sortCoursework(courseworks.getAll(), field, ascending);
    }

    public List<Coursework> binarySearchByTitle(String exactTitle) {
        return SearchSortService.sortAndBinarySearchByTitle(courseworks.getAll(), exactTitle);
    }

    public List<Coursework> binarySearchByDate(LocalDate exactDate) {
        return SearchSortService.sortAndBinarySearchByDate(courseworks.getAll(), exactDate);
    }

    public List<Coursework> linearSearch(String query) {
        return SearchSortService.linearSearchCoursework(courseworks.getAll(), query);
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
            saveAll.run();
        } catch (RuntimeException ex) {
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
