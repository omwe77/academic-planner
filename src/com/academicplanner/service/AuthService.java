package com.academicplanner.service;

import com.academicplanner.controller.SessionContext;
import com.academicplanner.model.Role;
import com.academicplanner.model.User;
import com.academicplanner.repository.UserRepository;
import com.academicplanner.util.IdGenerator;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.Base64;

/**
 * Handles PBKDF2 password hashing, student registration, controlled first-run
 * administrator setup, and role-verified login.
 */
public class AuthService {

    private static final int SALT_BYTES = 16;
    private static final int ITERATIONS = 65536;
    private static final int KEY_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final SessionContext session;

    public AuthService(UserRepository users, SessionContext session) {
        this.users = users;
        this.session = session;
    }

    public boolean hasAdminAccount() {
        return users.hasAdmin();
    }

    /**
     * One-time local administrator setup when no ADMIN account exists yet.
     * Public admin registration is never allowed once an admin is provisioned.
     */
    public User setupInitialAdmin(String username,
                                  String displayName,
                                  char[] password,
                                  char[] confirmPassword) throws ValidationException {
        return setupInitialAdmin(username, displayName, password, confirmPassword, null);
    }

    public User setupInitialAdmin(String username,
                                  String displayName,
                                  char[] password,
                                  char[] confirmPassword,
                                  Runnable saveAction) throws ValidationException {
        if (users.hasAdmin()) {
            throw new ValidationException("An administrator account is already configured.");
        }
        return createUser(username, displayName, password, confirmPassword, Role.ADMIN, saveAction);
    }

    /**
     * Registers a new ADMIN account. Role is fixed to {@link Role#ADMIN}.
     */
    public User registerAdmin(String username,
                              String displayName,
                              char[] password,
                              char[] confirmPassword) throws ValidationException {
        return registerAdmin(username, displayName, password, confirmPassword, null);
    }

    public User registerAdmin(String username,
                              String displayName,
                              char[] password,
                              char[] confirmPassword,
                              Runnable saveAction) throws ValidationException {
        return createUser(username, displayName, password, confirmPassword, Role.ADMIN, saveAction);
    }

    /**
     * Registers a new STUDENT account. Role is fixed to {@link Role#STUDENT}.
     */
    public User registerStudent(String username,
                                String displayName,
                                char[] password,
                                char[] confirmPassword) throws ValidationException {
        return registerStudent(username, displayName, password, confirmPassword, null);
    }

    public User registerStudent(String username,
                                String displayName,
                                char[] password,
                                char[] confirmPassword,
                                Runnable saveAction) throws ValidationException {
        return createUser(username, displayName, password, confirmPassword, Role.STUDENT, saveAction);
    }

    private User createUser(String username,
                            String displayName,
                            char[] password,
                            char[] confirmPassword,
                            Role role,
                            Runnable saveAction) throws ValidationException {
        if (username == null || username.trim().isEmpty()) {
            throw new ValidationException("Username or Student ID is required.");
        }
        String cleanUsername = username.trim();
        if (cleanUsername.length() < 3 || cleanUsername.length() > 32) {
            throw new ValidationException("Username or Student ID must be between 3 and 32 characters.");
        }
        if (cleanUsername.contains(",")) {
            throw new ValidationException("Username must not contain commas.");
        }
        if (displayName == null || displayName.trim().isEmpty()) {
            throw new ValidationException("Full name is required.");
        }
        if (users.findByUsername(cleanUsername) != null) {
            throw new ValidationException("An account with that username or Student ID already exists.");
        }
        if (password == null || password.length < 6) {
            throw new ValidationException("Password must be at least 6 characters.");
        }
        if (confirmPassword == null || !Arrays.equals(password, confirmPassword)) {
            throw new ValidationException("Password and confirmation do not match.");
        }

        byte[] saltBytes = new byte[SALT_BYTES];
        RANDOM.nextBytes(saltBytes);
        String salt = Base64.getEncoder().encodeToString(saltBytes);
        String hash = hashPassword(password, saltBytes);

        User created = new User(IdGenerator.nextId(), cleanUsername, displayName.trim(),
                hash, salt, role, true);
        users.add(created);
        if (saveAction != null) {
            try {
                saveAction.run();
            } catch (RuntimeException ex) {
                users.delete(created.getId());
                session.logout();
                Throwable cause = ex.getCause() instanceof java.io.IOException ? ex.getCause() : ex;
                String detail = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
                throw new ValidationException("Could not save account to disk: " + detail);
            }
            session.setCurrentUser(created);
        }
        return created;
    }

    /**
     * Authenticates a user for the expected role. Returns a uniform error message
     * on failure so neither username existence nor role mismatch is leaked.
     */
    public User login(String username, char[] password, Role expectedRole) throws ValidationException {
        if (username == null || username.trim().isEmpty() || password == null || password.length == 0) {
            throw new ValidationException("Username and password are required.");
        }
        User user = users.findByUsername(username.trim());
        if (user == null || !user.isActive() || user.getRole() != expectedRole) {
            throw new ValidationException("Invalid credentials.");
        }
        if (!verifyPassword(password, user.getPasswordHash(), user.getSalt())) {
            throw new ValidationException("Invalid credentials.");
        }
        session.setCurrentUser(user);
        return user;
    }

    public void logout() {
        session.logout();
    }

    public static String hashPassword(char[] password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] encoded = factory.generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(encoded);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException ex) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 unavailable", ex);
        } finally {
            spec.clearPassword();
        }
    }

    public static boolean verifyPassword(char[] password, String expectedHashBase64, String saltBase64) {
        if (expectedHashBase64 == null || saltBase64 == null) {
            return false;
        }
        byte[] salt = Base64.getDecoder().decode(saltBase64);
        byte[] actual = Base64.getDecoder().decode(hashPassword(password, salt));
        byte[] expected = Base64.getDecoder().decode(expectedHashBase64);
        return MessageDigest.isEqual(actual, expected);
    }
}
