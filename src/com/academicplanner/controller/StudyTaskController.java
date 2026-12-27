package com.academicplanner.controller;

import com.academicplanner.model.StudyTask;
import com.academicplanner.model.UndoAction;
import com.academicplanner.repository.CourseworkRepository;
import com.academicplanner.repository.StudyTaskRepository;
import com.academicplanner.repository.UndoManager;
import com.academicplanner.service.ValidationException;
import com.academicplanner.service.ValidationService;
import com.academicplanner.util.IdGenerator;
import java.util.LinkedList;
import java.util.List;

/**
 * Manages the study-task checklist stored in a linked list.
 */
public class StudyTaskController {

    private final StudyTaskRepository tasks;
    private final CourseworkRepository courseworks;
    private final UndoManager undoManager;
    private final ValidationService validation;
    private final SessionContext session;
    private final Runnable saveAll;

    private AppListener listener;

    public StudyTaskController(StudyTaskRepository tasks,
            CourseworkRepository courseworks,
            UndoManager undoManager,
            ValidationService validation,
            SessionContext session,
            Runnable saveAll) {
        this.tasks = tasks;
        this.courseworks = courseworks;
        this.undoManager = undoManager;
        this.validation = validation;
        this.session = session;
        this.saveAll = saveAll;
    }

    public void setListener(AppListener listener) {
        this.listener = listener;
    }

    /**
     * Adds a task to an existing piece of coursework.
     *
     * @throws ValidationException when the coursework reference is missing or
     * the title is empty
     */
    public boolean add(String courseworkId, String title) throws ValidationException {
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
        return persistWithRollback(() -> tasks.delete(created.getId()),
                new UndoAction("Add task \"" + created.getTitle() + "\"",
                        () -> {
                            int pos = tasks.indexOf(created.getId());
                            tasks.delete(created.getId());
                            return persistWithRollback(() -> tasks.add(pos, created), "Undid adding task");
                        },
                        () -> {
                            tasks.add(created);
                            return persistWithRollback(() -> tasks.delete(created.getId()), "Redid adding task");
                        }),
                "Added study task");
    }

    /**
     * Renames an existing study task owned by the current user.
     *
     * @throws ValidationException when the title is blank or exceeds 100
     * characters
     */
    public boolean update(String taskId, String newTitle) throws ValidationException {
        session.requireAuthenticated();
        StudyTask task = tasks.findById(taskId);
        if (task == null || !canModify(task)) {
            throw new ValidationException("That study task could not be found.");
        }
        validation.validateTask(newTitle);
        String before = task.getTitle();
        String after = newTitle.trim();
        task.setTitle(after);
        return persistWithRollback(() -> task.setTitle(before),
                new UndoAction("Edit task \"" + before + "\"",
                        () -> applyTaskTitleWithRollback(taskId, before, after, "Task edit reverted"),
                        () -> applyTaskTitleWithRollback(taskId, after, before, "Task edit reapplied")),
                "Updated study task");
    }

    public boolean toggle(String taskId) {
        session.requireAuthenticated();
        StudyTask task = tasks.findById(taskId);
        if (task == null || !canModify(task)) {
            return false;
        }
        boolean before = task.isDone();
        task.setDone(!before);
        return persistWithRollback(() -> task.setDone(before),
                new UndoAction("Toggle task \"" + task.getTitle() + "\"",
                        () -> applyTaskDoneWithRollback(taskId, before, !before, "Task reverted"),
                        () -> applyTaskDoneWithRollback(taskId, !before, before, "Task reapplied")),
                task.isDone() ? "Task completed" : "Task reopened");
    }

    public boolean delete(String taskId) {
        session.requireAuthenticated();
        StudyTask removed = tasks.findById(taskId);
        if (removed == null || !canModify(removed)) {
            return false;
        }
        int position = tasks.indexOf(taskId);
        tasks.delete(taskId);
        return persistWithRollback(() -> tasks.add(position, removed),
                new UndoAction("Delete task \"" + removed.getTitle() + "\"",
                        () -> {
                            tasks.add(position, removed);
                            return persistWithRollback(() -> tasks.delete(taskId), "Restored task");
                        },
                        () -> {
                            int posBeforeRedo = tasks.indexOf(taskId);
                            tasks.delete(taskId);
                            return persistWithRollback(() -> tasks.add(posBeforeRedo, removed), "Deleted task again");
                        }),
                "Deleted study task");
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

    /**
     * Draws ids until one is unused, so a random collision cannot overwrite a
     * task.
     */
    private String nextUniqueId() {
        String id = IdGenerator.nextId();
        while (tasks.findById(id) != null) {
            id = IdGenerator.nextId();
        }
        return id;
    }

    private boolean applyTaskTitleWithRollback(String taskId, String target, String fallback, String message) {
        StudyTask current = tasks.findById(taskId);
        if (current != null) {
            current.setTitle(target);
        }
        return persistWithRollback(() -> {
            StudyTask revert = tasks.findById(taskId);
            if (revert != null) {
                revert.setTitle(fallback);
            }
        }, message);
    }

    private boolean applyTaskDoneWithRollback(String taskId, boolean target, boolean fallback, String message) {
        StudyTask current = tasks.findById(taskId);
        if (current != null) {
            current.setDone(target);
        }
        return persistWithRollback(() -> {
            StudyTask revert = tasks.findById(taskId);
            if (revert != null) {
                revert.setDone(fallback);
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
}
