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
 * Coordinates coursework CRUD: validate, mutate the model, record an undo
 * action, persist, then tell the view to refresh.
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
        ValidationService.CourseworkInput input
                = validation.validateCoursework(title, description, moduleCode, dueDateText, hoursText, modules);

        com.academicplanner.model.Priority chosenPriority
                = priority == null ? com.academicplanner.model.Priority.MEDIUM : priority;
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

        List<Coursework> recentBefore = courseworks.snapshotRecentQueue();
        courseworks.add(created);
        boolean saved = persistWithRollback(() -> {
                    courseworks.delete(created.getId());
                    courseworks.restoreQueue(recentBefore);
                },
                new UndoAction("Add \"" + created.getTitle() + "\"",
                        () -> {
                            int posBeforeUndo = courseworks.indexOf(created.getId());
                            List<Coursework> recentAfter = courseworks.snapshotRecentQueue();
                            courseworks.delete(created.getId());
                            courseworks.restoreQueue(recentBefore);
                            return persistWithRollback(
                                    () -> courseworks.restore(created, posBeforeUndo, recentAfter),
                                    "Undid adding \"" + created.getTitle() + "\"");
                        },
                        () -> {
                            List<Coursework> recentBeforeRedo = courseworks.snapshotRecentQueue();
                            courseworks.add(created);
                            return persistWithRollback(() -> {
                                courseworks.delete(created.getId());
                                courseworks.restoreQueue(recentBeforeRedo);
                            }, "Redid adding \"" + created.getTitle() + "\"");
                        }),
                "Added \"" + created.getTitle() + "\"");

        return saved ? created : null;
    }

    /**
     * Replaces the editable fields of an existing record.
     *
     * @throws ValidationException when a field is invalid
     */
    public boolean update(String id,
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

        ValidationService.CourseworkInput input
                = validation.validateCoursework(title, description, moduleCode, dueDateText, hoursText, modules);

        Coursework before = existing.copy();

        existing.setTitle(input.getTitle());
        existing.setDescription(input.getDescription());
        existing.setModuleCode(input.getModuleCode());
        existing.setDueDate(input.getDueDate());
        existing.setEstimatedHours(input.getEstimatedHours());
        existing.setPriority(priority);
        existing.setStatus(status);

        Coursework after = existing.copy();
        return persistWithRollback(() -> courseworks.update(before.copy()),
                new UndoAction("Edit \"" + before.getTitle() + "\"",
                        () -> applySnapshotWithRollback(before, after, "Undid edit of \"" + before.getTitle() + "\""),
                        () -> applySnapshotWithRollback(after, before, "Redid edit of \"" + after.getTitle() + "\"")),
                "Updated \"" + after.getTitle() + "\"");
    }

    /**
     * Deletes a record and every study task and progress entry that belongs to
     * it.
     */
    public void delete(String id) {
        session.requireAdmin();
        int originalIndex = courseworks.indexOf(id);
        List<Coursework> recentBefore = courseworks.snapshotRecentQueue();
        Coursework removed = courseworks.delete(id);
        if (removed == null) {
            return;
        }
        // Snapshot student progress records before deleting so undo/rollback restores them exactly.
        List<com.academicplanner.model.CourseworkProgress> progressSnapshot
                = progressRepository.listForCoursework(id);
        progressRepository.deleteForCoursework(id);

        // Snapshot the tasks that cascade with this record, together with their list
        // positions, so undo/rollback can put each one back exactly where it was.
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

        Runnable restoreDeleted = () -> {
            courseworks.restore(removed, originalIndex, recentBefore);
            for (int i = 0; i < cascade.size(); i++) {
                tasks.add(positions.get(i), cascade.get(i).copy());
            }
            progressRepository.restoreAll(progressSnapshot);
        };
        String suffix = cascade.isEmpty() ? "" : " and " + cascade.size() + " study task(s)";
        Runnable applyCascadeDelete = () -> {
            courseworks.delete(id);
            tasks.deleteFor(id);
            progressRepository.deleteForCoursework(id);
        };
        persistWithRollback(restoreDeleted,
                new UndoAction("Delete \"" + removed.getTitle() + "\"",
                        () -> {
                            restoreDeleted.run();
                            return persistWithRollback(applyCascadeDelete,
                                    "Restored \"" + removed.getTitle() + "\"");
                        },
                        () -> {
                            int posBeforeRedo = courseworks.indexOf(id);
                            List<Coursework> recentBeforeRedo = courseworks.snapshotRecentQueue();
                            applyCascadeDelete.run();
                            return persistWithRollback(() -> {
                                courseworks.restore(removed, posBeforeRedo, recentBeforeRedo);
                                for (int i = 0; i < cascade.size(); i++) {
                                    tasks.add(positions.get(i), cascade.get(i).copy());
                                }
                                progressRepository.restoreAll(progressSnapshot);
                            }, "Deleted \"" + removed.getTitle() + "\" again");
                        }),
                "Deleted \"" + removed.getTitle() + "\"" + suffix);
    }

    /**
     * Returns the status visible to the current user (student-personal or
     * shared).
     */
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

    /**
     * Cycles status forward: personal progress for Student, shared status for
     * Admin.
     */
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

        String statusMsg = "\"" + existing.getTitle() + "\" is now " + next.getLabel().toLowerCase();
        if (session.isStudent()) {
            String studentId = session.getCurrentUser().getId();
            com.academicplanner.model.CourseworkProgress existingProg = progressRepository.find(id, studentId);
            com.academicplanner.model.CourseworkProgress snap = existingProg == null ? null
                    : new com.academicplanner.model.CourseworkProgress(
                            existingProg.getCourseworkId(), existingProg.getStudentId(),
                            existingProg.getStatus(), existingProg.getUpdatedAt());
            progressRepository.setStatus(id, studentId, next);
            Runnable revertProg = () -> {
                if (snap == null) {
                    progressRepository.deleteEntry(id, studentId);
                } else {
                    progressRepository.restoreAll(java.util.Collections.singletonList(snap));
                }
            };
            persistWithRollback(revertProg,
                    new UndoAction("Progress of \"" + existing.getTitle() + "\"",
                            () -> {
                                com.academicplanner.model.CourseworkProgress cur = progressRepository.find(id, studentId);
                                com.academicplanner.model.CourseworkProgress snapBeforeUndo = cur == null ? null
                                        : new com.academicplanner.model.CourseworkProgress(
                                                cur.getCourseworkId(), cur.getStudentId(), cur.getStatus(), cur.getUpdatedAt());
                                revertProg.run();
                                return persistWithRollback(() -> {
                                    if (snapBeforeUndo == null) {
                                        progressRepository.deleteEntry(id, studentId);
                                    } else {
                                        progressRepository.restoreAll(java.util.Collections.singletonList(snapBeforeUndo));
                                    }
                                }, "Progress reverted");
                            },
                            () -> {
                                com.academicplanner.model.CourseworkProgress cur = progressRepository.find(id, studentId);
                                com.academicplanner.model.CourseworkProgress snapBeforeRedo = cur == null ? null
                                        : new com.academicplanner.model.CourseworkProgress(
                                                cur.getCourseworkId(), cur.getStudentId(), cur.getStatus(), cur.getUpdatedAt());
                                progressRepository.setStatus(id, studentId, next);
                                return persistWithRollback(() -> {
                                    if (snapBeforeRedo == null) {
                                        progressRepository.deleteEntry(id, studentId);
                                    } else {
                                        progressRepository.restoreAll(java.util.Collections.singletonList(snapBeforeRedo));
                                    }
                                }, "Progress reapplied");
                            }),
                    statusMsg);
        } else {
            existing.setStatus(next);
            persistWithRollback(() -> existing.setStatus(before),
                    new UndoAction("Status of \"" + existing.getTitle() + "\"",
                            () -> applyStatusWithRollback(id, before, next, "Status reverted"),
                            () -> applyStatusWithRollback(id, next, before, "Status reapplied")),
                    statusMsg);
        }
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

    /**
     * Undoes the last action recorded anywhere in the application.
     */
    public void undo() {
        if (!undoManager.canUndo()) {
            notifyError("Nothing to undo.");
            return;
        }
        undoManager.undo();
    }

    /**
     * Redoes the last undone action.
     */
    public void redo() {
        if (!undoManager.canRedo()) {
            notifyError("Nothing to redo.");
            return;
        }
        undoManager.redo();
    }

    private boolean applySnapshotWithRollback(Coursework targetState, Coursework fallbackState, String message) {
        courseworks.update(targetState.copy());
        return persistWithRollback(() -> courseworks.update(fallbackState.copy()), message);
    }

    private boolean applyStatusWithRollback(String id, Status target, Status fallback, String message) {
        Coursework current = courseworks.findById(id);
        if (current != null) {
            current.setStatus(target);
        }
        return persistWithRollback(() -> {
            Coursework revertTarget = courseworks.findById(id);
            if (revertTarget != null) {
                revertTarget.setStatus(fallback);
            }
        }, message);
    }

    private boolean persistWithRollback(Runnable rollback, String message) {
        return ControllerSupport.persistAndNotify(saveAll, rollback, listener, message);
    }

    private boolean persistWithRollback(Runnable rollback, UndoAction action, String message) {
        return ControllerSupport.persistAndNotify(
                saveAll, rollback, () -> undoManager.push(action), listener, message);
    }

    private void notifyError(String message) {
        if (listener != null) {
            listener.error(message);
        }
    }
}
