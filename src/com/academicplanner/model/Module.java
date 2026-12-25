package com.academicplanner.model;

import java.util.Objects;

/**
 * A study module, for example CS5003NI.
 * Modules act as the category a piece of coursework belongs to, which is how the
 * coursework's "no duplicate categories" rule is satisfied.
 */
public class Module {

    private String code;
    private String name;
    private int credits;

    public Module(String code, String name, int credits) {
        this.code = code;
        this.name = name;
        this.credits = credits;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getCredits() {
        return credits;
    }

    public void setCredits(int credits) {
        this.credits = credits;
    }

    /** Two modules are the same record when their codes match (codes are unique). */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Module)) {
            return false;
        }
        Module module = (Module) other;
        return code != null && code.equalsIgnoreCase(module.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code == null ? null : code.toUpperCase());
    }

    @Override
    public String toString() {
        return code + " - " + name;
    }
}
