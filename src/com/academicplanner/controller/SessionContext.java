package com.academicplanner.controller;

import com.academicplanner.model.Role;
import com.academicplanner.model.User;

/**
 * Holds the currently authenticated user and enforces role-based access in
 * controllers and services.
 */
public class SessionContext {

    private User currentUser;

    public User getCurrentUser() {
        return currentUser;
    }

    public void setCurrentUser(User user) {
        this.currentUser = user;
    }

    public boolean isAuthenticated() {
        return currentUser != null && currentUser.isActive();
    }

    public boolean isAdmin() {
        return isAuthenticated() && currentUser.getRole() == Role.ADMIN;
    }

    public boolean isStudent() {
        return isAuthenticated() && currentUser.getRole() == Role.STUDENT;
    }

    public void requireAuthenticated() {
        if (!isAuthenticated()) {
            throw new SecurityException("You must sign in before performing this action.");
        }
    }

    public void requireAdmin() {
        requireAuthenticated();
        if (currentUser.getRole() != Role.ADMIN) {
            throw new SecurityException("Teacher / Admin permission is required for this action.");
        }
    }

    public void logout() {
        this.currentUser = null;
    }
}
