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

/**
 * Module CRUD. Module codes are the "categories" of Academic Planner, so this controller
 * is where the brief's no-duplicate-category rule is enforced.
 */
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
    public void add(String code, String name, String creditsText) throws ValidationException {
        session.requireAdmin();
        validation.validateModule(code, name, creditsText, modules, null);

        Module created = new Module(code.trim().toUpperCase(), name.trim(), Integer.parseInt(creditsText.trim()));
        modules.add(created);

        undoManager.push(new UndoAction("Add module " + created.getCode(),
                () -> {
                    modules.delete(created.getCode());
                    changed("Undid adding module " + created.getCode());
                },
                () -> {
                    modules.add(created);
                    changed("Redid adding module " + created.getCode());
                }));

        changed("Added module " + created.getCode());
    }

    /** @throws ValidationException when the edit is invalid or the code is already used */
    public void update(String originalCode, String code, String name, String creditsText)
            throws ValidationException {
        session.requireAdmin();
        Module existing = modules.findByCode(originalCode);
        if (existing == null) {
            throw new ValidationException("That module no longer exists.");
        }
        validation.validateModule(code, name, creditsText, modules, originalCode);

        Module before = new Module(existing.getCode(), existing.getName(), existing.getCredits());
        String newCode = code.trim().toUpperCase();
        existing.setCode(newCode);
        existing.setName(name.trim());
        existing.setCredits(Integer.parseInt(creditsText.trim()));
        if (!before.getCode().equalsIgnoreCase(newCode)) {
            cascadeModuleCode(before.getCode(), newCode);
        }

        Module after = new Module(existing.getCode(), existing.getName(), existing.getCredits());
        undoManager.push(new UndoAction("Edit module " + before.getCode(),
                () -> {
                    modules.update(after.getCode(), before);
                    if (!before.getCode().equalsIgnoreCase(after.getCode())) {
                        cascadeModuleCode(after.getCode(), before.getCode());
                    }
                    changed("Undid edit of module " + before.getCode());
                },
                () -> {
                    modules.update(before.getCode(), after);
                    if (!before.getCode().equalsIgnoreCase(after.getCode())) {
                        cascadeModuleCode(before.getCode(), after.getCode());
                    }
                    changed("Redid edit of module " + after.getCode());
                }));

        changed("Updated module " + after.getCode());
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
    public void delete(String code) {
        session.requireAdmin();
        for (Coursework coursework : courseworks.getAll()) {
            if (coursework.getModuleCode().equalsIgnoreCase(code)) {
                notifyError("Cannot delete module " + code
                        + " while " + countFor(code) + " coursework record(s) still use it.");
                return;
            }
        }
        if (schedules.referencesModule(code)) {
            notifyError("Cannot delete module " + code + " while teaching timetable entries reference it.");
            return;
        }
        if (exams.referencesModule(code)) {
            notifyError("Cannot delete module " + code + " while examination schedules reference it.");
            return;
        }
        Module removed = modules.delete(code);
        if (removed == null) {
            return;
        }

        undoManager.push(new UndoAction("Delete module " + removed.getCode(),
                () -> {
                    modules.add(removed);
                    changed("Restored module " + removed.getCode());
                },
                () -> {
                    modules.delete(removed.getCode());
                    changed("Deleted module " + removed.getCode() + " again");
                }));

        changed("Deleted module " + removed.getCode());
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
