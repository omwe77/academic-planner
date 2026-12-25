package com.academicplanner.repository;

import com.academicplanner.model.Coursework;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;

/**
 * Owns every coursework record in the running application.
 *
 * <p>Two assessed data structures live here:</p>
 * <ul>
 *   <li>an {@link ArrayList} as the primary indexed collection used by tables and
 *       by the M2 sorting/searching algorithms;</li>
 *   <li>a bounded {@link Queue} (FIFO) holding the most recently added records for
 *       the dashboard's "Recently added" feed.</li>
 * </ul>
 */
public class CourseworkRepository {

    /** How many recently added records the dashboard feed keeps. */
    public static final int RECENT_CAPACITY = 5;

    private final List<Coursework> items = new ArrayList<>();
    private final Queue<Coursework> recent = new ArrayDeque<>();

    /** Adds a record to the primary list and to the bounded recent queue. */
    public void add(Coursework coursework) {
        if (coursework == null) {
            throw new IllegalArgumentException("Coursework must not be null.");
        }
        items.add(coursework);
        pushRecent(coursework);
    }

    /**
     * Replaces the stored record that has the same id.
     *
     * @return true when a record was found and replaced
     */
    public boolean update(Coursework coursework) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(coursework.getId())) {
                items.set(i, coursework);
                return true;
            }
        }
        return false;
    }

    /**
     * Removes a record by id.
     *
     * @return the removed record, or null when the id was unknown
     */
    public Coursework delete(String id) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(id)) {
                Coursework removed = items.remove(i);
                recent.remove(removed);
                return removed;
            }
        }
        return null;
    }

    /** Finds one record by id, or null. */
    public Coursework findById(String id) {
        for (Coursework coursework : items) {
            if (coursework.getId().equals(id)) {
                return coursework;
            }
        }
        return null;
    }

    /** Read-only view of every record in insertion order. */
    public List<Coursework> getAll() {
        return Collections.unmodifiableList(items);
    }

    /**
     * The recent feed in display order (newest first).
     * The queue itself stays FIFO; the reversed copy is only for rendering.
     */
    public List<Coursework> getRecentNewestFirst() {
        List<Coursework> snapshot = new ArrayList<>(recent);
        Collections.reverse(snapshot);
        return snapshot;
    }

    /** Replaces all records, for example after loading from disk. */
    public void replaceAll(List<Coursework> loaded) {
        items.clear();
        recent.clear();
        for (Coursework coursework : loaded) {
            add(coursework);
        }
    }

    public int size() {
        return items.size();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    /** Keeps at most {@link #RECENT_CAPACITY} entries, dropping the oldest. */
    private void pushRecent(Coursework coursework) {
        recent.remove(coursework);
        recent.add(coursework);
        while (recent.size() > RECENT_CAPACITY) {
            recent.poll();
        }
    }
}
