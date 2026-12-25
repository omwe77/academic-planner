package com.academicplanner.util;

import java.util.UUID;

/**
 * Generates short unique identifiers for records.
 */
public final class IdGenerator {

    private IdGenerator() {
        // utility class
    }

    /** Returns a new 8 character identifier, for example {@code 3f7a1c2b}. */
    public static String nextId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
