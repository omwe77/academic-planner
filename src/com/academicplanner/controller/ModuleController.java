package com.academicplanner.controller;

import com.academicplanner.model.Coursework;
import com.academicplanner.model.ExamSchedule;
import com.academicplanner.model.Module;
import com.academicplanner.model.TeachingSchedule;
import com.academicplanner.model.UndoAction;
import com.academicplanner.repository.CourseworkRepository;
import com.academicplanner.repository.ExamScheduleRepository;
import com.academicplanner.repository.ModuleRepository;
import com.academicplanner.repository.StudyTaskRepository;
import com.academicplanner.repository.TeachingScheduleRepository;
import com.academicplanner.repository.UndoManager;
import com.academicplanner.service.PersistenceService;
import com.academicplanner.service.ValidationException;
import com.academicplanner.service.ValidationService;

// Module CRUD and duplicate module-code checks.
public class ModuleController {

    private final ModuleRepository modules;
    private final CourseworkRepository courseworks;
    private final StudyTaskRepository tasks;
    private final TeachingScheduleRepository schedules;
    private final ExamScheduleRepository exams;
    private final UndoManager undoManager;
    private final ValidationService validation;
    private final PersistenceService persistence;
    private final SessionContext session;
    private final Runnable saveAll;

    private AppListener listener;

    public ModuleController(ModuleRepository modules,
                            CourseworkRepository courseworks,
                            StudyTaskRepository tasks,
                            TeachingScheduleRepository schedules,
                            ExamScheduleRepository exams,
                            UndoManager undoManager,
                            ValidationService validation,
                            PersistenceService persistence,
                            SessionContext session,
                            Runnable saveAll) {
        this.modules = modules;
        this.courseworks = courseworks;
        this.tasks = tasks;
        this.schedules = schedules;
        this.exams = exams;
        this.undoManager = undoManager;
        this.validation = validation;
        this.persistence = persistence;
        this.session = session;
        this.saveAll = saveAll;
    }

    public void setListener(AppListener listener) {
        this.listener = listener;
    }

    /** @throws ValidationException when the code is blank, malformed or duplicated */
    public boolean add(String code, String name, String creditsText) throws ValidationException {
        session.requireAdmin();
        validation.validateModule(code, name, creditsText, modules, null);

        Module created = new Module(code.trim().toUpperCase(), name.trim(), Integer.parseInt(creditsText.trim()));
        modules.add(created);
        return persistWithRollback(() -> modules.delete(created.getCode()),
                new UndoAction("Add module " + created.getCode(),
                        () -> {
                            int pos = modules.indexOf(created.getCode());
                            modules.delete(created.getCode());
                            return persistWithRollback(() -> modules.add(pos, created),
                                    "Undid adding module " + created.getCode());
                        },
                        () -> {
                            modules.add(created);
                            return persistWithRollback(() -> modules.delete(created.getCode()),
                                    "Redid adding module " + created.getCode());
                        }),
                "Added module " + created.getCode());
    }

    /** @throws ValidationException when the edit is invalid or the code is already used */
    public boolean update(String originalCode, String code, String name, String creditsText)
            throws ValidationException {
        session.requireAdmin();
        Module existing = modules.findByCode(originalCode);
        if (existing == null) {
            throw new ValidationException("That module no longer exists.");
        }
        validation.validateModule(code, name, creditsText, modules, originalCode);

        Module before = copyModule(existing);
        String newCode = code.trim().toUpperCase();
        existing.setCode(newCode);
        existing.setName(name.trim());
        existing.setCredits(Integer.parseInt(creditsText.trim()));
        if (!before.getCode().equalsIgnoreCase(newCode)) {
            cascadeModuleCode(before.getCode(), newCode);
        }

        Module after = copyModule(existing);
        return persistWithRollback(() -> applyModuleState(after, before),
                new UndoAction("Edit module " + before.getCode(),
                        () -> applyModuleEditWithRollback(after, before, "Undid edit of module " + before.getCode()),
                        () -> applyModuleEditWithRollback(before, after, "Redid edit of module " + after.getCode())),
                "Updated module " + after.getCode());
    }

    private void cascadeModuleCode(String oldCode, String newCode) {
        for (Coursework c : courseworks.getAll()) {
            if (oldCode.equalsIgnoreCase(c.getModuleCode())) {
                c.setModuleCode(newCode);
            }
        }
        for (TeachingSchedule s : schedules.getAll()) {
            if (oldCode.equalsIgnoreCase(s.getModuleCode())) {
                s.setModuleCode(newCode);
            }
        }
        for (ExamSchedule e : exams.getAll()) {
            if (oldCode.equalsIgnoreCase(e.getModuleCode())) {
                e.setModuleCode(newCode);
            }
        }
    }

    /**
     * Deletes a module only when no coursework references it, otherwise the
     * coursework would point at a category that no longer exists.
     */
    public boolean delete(String code) {
        session.requireAdmin();
        for (Coursework coursework : courseworks.getAll()) {
            if (coursework.getModuleCode().equalsIgnoreCase(code)) {
                notifyError("Cannot delete module " + code
                        + " while " + countFor(code) + " coursework record(s) still use it.");
                return false;
            }
        }
        if (schedules.referencesModule(code)) {
            notifyError("Cannot delete module " + code + " while teaching timetable entries reference it.");
            return false;
        }
        if (exams.referencesModule(code)) {
            notifyError("Cannot delete module " + code + " while examination schedules reference it.");
            return false;
        }
        int position = modules.indexOf(code);
        Module removed = modules.delete(code);
        if (removed == null) {
            return false;
        }
        return persistWithRollback(() -> modules.add(position, removed),
                new UndoAction("Delete module " + removed.getCode(),
                        () -> {
                            modules.add(position, removed);
                            return persistWithRollback(() -> modules.delete(removed.getCode()),
                                    "Restored module " + removed.getCode());
                        },
                        () -> {
                            int posBeforeRedo = modules.indexOf(removed.getCode());
                            modules.delete(removed.getCode());
                            return persistWithRollback(() -> modules.add(posBeforeRedo, removed),
                                    "Deleted module " + removed.getCode() + " again");
                        }),
                "Deleted module " + removed.getCode());
    }

    private int countFor(String code) {
        int count = 0;
        for (Coursework coursework : courseworks.getAll()) {
            if (coursework.getModuleCode().equalsIgnoreCase(code)) {
                count++;
            }
        }
        return count;
    }

    public ModuleRepository getRepository() {
        return modules;
    }

    private static Module copyModule(Module m) {
        return new Module(m.getCode(), m.getName(), m.getCredits());
    }

    private void applyModuleState(Module from, Module to) {
        modules.update(from.getCode(), copyModule(to));
        if (!from.getCode().equalsIgnoreCase(to.getCode())) {
            cascadeModuleCode(from.getCode(), to.getCode());
        }
    }

    private boolean applyModuleEditWithRollback(Module from, Module to, String message) {
        applyModuleState(from, to);
        return persistWithRollback(() -> applyModuleState(to, from), message);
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
