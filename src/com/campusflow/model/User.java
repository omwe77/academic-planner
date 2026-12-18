package com.campusflow.model;

/**
 * Persisted user account for role-based authentication.
 * Passwords are stored exclusively as PBKDF2 salted hashes, never plaintext.
 */
public class User {

    private final String id;
    private final String username;
    private String displayName;
    private String passwordHash;
    private String salt;
    private final Role role;
    private boolean active;

    public User(String id,
                String username,
                String displayName,
                String passwordHash,
                String salt,
                Role role,
                boolean active) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.salt = salt;
        this.role = role;
        this.active = active;
    }

    public String getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getSalt() {
        return salt;
    }

    public void setSalt(String salt) {
        this.salt = salt;
    }

    public Role getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public User copy() {
        return new User(id, username, displayName, passwordHash, salt, role, active);
    }
}
