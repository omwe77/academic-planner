package com.academicplanner.repository;

import com.academicplanner.model.Coursework;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;

// Stores coursework in an ArrayList and tracks the 5 newest entries in a FIFO Queue.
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
     * Replaces the stored record that has the same id in both the primary list
     * and the bounded recent queue, preserving exact positions.
     *
     * @return true when a record was found and replaced
     */
    public boolean update(Coursework coursework) {
        if (coursework == null) {
            return false;
        }
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(coursework.getId())) {
                items.set(i, coursework);
                replaceInRecentIfPresent(coursework);
                return true;
            }
        }
        return false;
    }

    public int indexOf(String id) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    /** Captures the current bounded FIFO queue in oldest-to-newest order. */
    public List<Coursework> snapshotRecentQueue() {
        return new ArrayList<>(recent);
    }

    /** Restores a snapshot of the bounded recent queue without duplicate IDs. */
    public void restoreQueue(List<Coursework> snapshot) {
        recent.clear();
        if (snapshot == null) {
            return;
        }
        for (Coursework c : snapshot) {
            if (c == null) {
                continue;
            }
            Coursework canonical = findById(c.getId());
            if (canonical != null && !containsRecentId(canonical.getId())) {
                recent.offer(canonical);
                while (recent.size() > RECENT_CAPACITY) {
                    recent.poll();
                }
            }
        }
    }

    /**
     * Restores a previously deleted coursework at its original index and reinstates
     * the pre-deletion FIFO recent queue ordering.
     */
    public void restore(Coursework coursework, int index, List<Coursework> recentSnapshot) {
        if (coursework == null) {
            return;
        }
        if (findById(coursework.getId()) == null) {
            int pos = Math.max(0, Math.min(index, items.size()));
            items.add(pos, coursework);
        }
        restoreQueue(recentSnapshot);
    }

    /** Removes a record by id from both the list and recent queue regardless of instance. */
    public Coursework delete(String id) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(id)) {
                Coursework removed = items.remove(i);
                recent.removeIf(c -> c.getId().equals(id));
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
        recent.removeIf(c -> c.getId().equals(coursework.getId()));
        recent.add(coursework);
        while (recent.size() > RECENT_CAPACITY) {
            recent.poll();
        }
    }

    private void replaceInRecentIfPresent(Coursework replacement) {
        if (recent.isEmpty()) {
            return;
        }
        List<Coursework> buffer = new ArrayList<>(recent.size());
        boolean modified = false;
        for (Coursework c : recent) {
            if (c.getId().equals(replacement.getId())) {
                buffer.add(replacement);
                modified = true;
            } else {
                buffer.add(c);
            }
        }
        if (modified) {
            recent.clear();
            recent.addAll(buffer);
        }
    }

    private boolean containsRecentId(String id) {
        for (Coursework c : recent) {
            if (c.getId().equals(id)) {
                return true;
            }
        }
        return false;
    }
}
