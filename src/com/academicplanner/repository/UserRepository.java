package com.academicplanner.repository;

import com.academicplanner.model.Role;
import com.academicplanner.model.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stores user accounts in an indexed {@link ArrayList}.
 */
public class UserRepository {

    private final List<User> users = new ArrayList<>();

    public void add(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must not be null.");
        }
        if (findByUsername(user.getUsername()) != null) {
            throw new IllegalArgumentException("Username \"" + user.getUsername() + "\" already exists.");
        }
        users.add(user);
    }

    public User delete(String id) {
        for (int i = 0; i < users.size(); i++) {
            if (users.get(i).getId().equals(id)) {
                return users.remove(i);
            }
        }
        return null;
    }

    public User findByUsername(String username) {
        if (username == null) {
            return null;
        }
        String needle = username.trim();
        for (User user : users) {
            if (user.getUsername().equalsIgnoreCase(needle)) {
                return user;
            }
        }
        return null;
    }

    public User findById(String id) {
        if (id == null) {
            return null;
        }
        for (User user : users) {
            if (user.getId().equals(id)) {
                return user;
            }
        }
        return null;
    }

    public boolean hasAdmin() {
        for (User user : users) {
            if (user.getRole() == Role.ADMIN && user.isActive()) {
                return true;
            }
        }
        return false;
    }

    public List<User> getAll() {
        return Collections.unmodifiableList(users);
    }

    public void replaceAll(List<User> loaded) {
        users.clear();
        if (loaded != null) {
            users.addAll(loaded);
        }
    }

    public int size() {
        return users.size();
    }
}
