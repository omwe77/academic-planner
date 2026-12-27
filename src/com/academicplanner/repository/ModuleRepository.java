package com.academicplanner.repository;

import com.academicplanner.model.Module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stores study modules. A {@link List} interface is used on purpose so the
 * controller depends on the abstraction rather than a concrete class.
 */
public class ModuleRepository {

    private final List<Module> modules = new ArrayList<>();

    /** @return true when a module with this code already exists */
    public boolean containsCode(String code) {
        if (code == null) {
            return false;
        }
        for (Module module : modules) {
            if (module.getCode().equalsIgnoreCase(code.trim())) {
                return true;
            }
        }
        return false;
    }

    /** Adds a module; the caller is responsible for duplicate checking. */
    public void add(Module module) {
        modules.add(module);
    }

    public void add(int index, Module module) {
        int pos = Math.max(0, Math.min(index, modules.size()));
        modules.add(pos, module);
    }

    public int indexOf(String code) {
        if (code == null) {
            return -1;
        }
        for (int i = 0; i < modules.size(); i++) {
            if (modules.get(i).getCode().equalsIgnoreCase(code.trim())) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Updates the module that currently holds {@code originalCode}.
     *
     * @return true when found
     */
    public boolean update(String originalCode, Module updated) {
        for (int i = 0; i < modules.size(); i++) {
            if (modules.get(i).getCode().equalsIgnoreCase(originalCode)) {
                modules.set(i, updated);
                return true;
            }
        }
        return false;
    }

    /**
     * Removes a module by code.
     *
     * @return the removed module, or null
     */
    public Module delete(String code) {
        for (int i = 0; i < modules.size(); i++) {
            if (modules.get(i).getCode().equalsIgnoreCase(code)) {
                return modules.remove(i);
            }
        }
        return null;
    }

    public Module findByCode(String code) {
        if (code == null) {
            return null;
        }
        for (Module module : modules) {
            if (module.getCode().equalsIgnoreCase(code.trim())) {
                return module;
            }
        }
        return null;
    }

    public List<Module> getAll() {
        return Collections.unmodifiableList(modules);
    }

    public void replaceAll(List<Module> loaded) {
        modules.clear();
        modules.addAll(loaded);
    }

    public int size() {
        return modules.size();
    }
}
