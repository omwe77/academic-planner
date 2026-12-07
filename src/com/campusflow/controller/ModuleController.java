package com.campusflow.controller;

import com.campusflow.model.Coursework;
import com.campusflow.model.Module;
import com.campusflow.model.UndoAction;
import com.campusflow.repository.CourseworkRepository;
import com.campusflow.repository.ModuleRepository;
import com.campusflow.repository.StudyTaskRepository;
import com.campusflow.repository.UndoManager;
import com.campusflow.service.PersistenceService;
import com.campusflow.service.ValidationException;
import com.campusflow.service.ValidationService;

import java.io.IOException;

/**
 * Module CRUD. Module codes are the "categories" of CampusFlow, so this controller
 * is where the brief's no-duplicate-category rule is enforced.
 */
public class ModuleController {

    private final ModuleRepository modules;
    private final CourseworkRepository courseworks;
    private final StudyTaskRepository tasks;
    private final UndoManager undoManager;
    private final ValidationService validation;
    private final PersistenceService persistence;

    private AppListener listener;

    public ModuleController(ModuleRepository modules,
                            CourseworkRepository courseworks,
                            StudyTaskRepository tasks,
                            UndoManager undoManager,
                            ValidationService validation,
                            PersistenceService persistence) {
        this.modules = modules;
        this.courseworks = courseworks;
        this.tasks = tasks;
        this.undoManager = undoManager;
        this.validation = validation;
        this.persistence = persistence;
    }

    public void setListener(AppListener listener) {
        this.listener = listener;
    }

    /** @throws ValidationException when the code is blank, malformed or duplicated */
    public void add(String code, String name, String creditsText) throws ValidationException {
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
        Module existing = modules.findByCode(originalCode);
        if (existing == null) {
            throw new ValidationException("That module no longer exists.");
        }
        validation.validateModule(code, name, creditsText, modules, originalCode);

        Module before = new Module(existing.getCode(), existing.getName(), existing.getCredits());
        existing.setCode(code.trim().toUpperCase());
        existing.setName(name.trim());
        existing.setCredits(Integer.parseInt(creditsText.trim()));

        Module after = new Module(existing.getCode(), existing.getName(), existing.getCredits());
        undoManager.push(new UndoAction("Edit module " + before.getCode(),
                () -> {
                    modules.update(after.getCode(), before);
                    changed("Undid edit of module " + before.getCode());
                },
                () -> {
                    modules.update(before.getCode(), after);
                    changed("Redid edit of module " + after.getCode());
                }));

        changed("Updated module " + after.getCode());
    }

    /**
     * Deletes a module only when no coursework references it, otherwise the
     * coursework would point at a category that no longer exists.
     */
    public void delete(String code) {
        for (Coursework coursework : courseworks.getAll()) {
            if (coursework.getModuleCode().equalsIgnoreCase(code)) {
                notifyError("Cannot delete module " + code
                        + " while " + countFor(code) + " coursework record(s) still use it.");
                return;
            }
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
