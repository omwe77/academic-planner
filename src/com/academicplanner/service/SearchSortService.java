package com.academicplanner.service;

import com.academicplanner.model.Coursework;
import com.academicplanner.util.DateUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Hand-implemented sorting and searching algorithms for Academic Planner.
 *
 * <p>Algorithms implemented without library sort/search shortcuts:</p>
 * <ul>
 *   <li><strong>Merge Sort</strong>: stable, {@code O(n log n)} worst-case time,
 *       {@code O(n)} auxiliary space.</li>
 *   <li><strong>Binary Search</strong>: {@code O(log n)} exact lookup on a list
 *       that is already sorted by the matching comparator, with duplicate-key
 *       expansion so every matching record is returned.</li>
 *   <li><strong>Linear Search</strong>: {@code O(n)} case-insensitive partial
 *       match across title, description, and due date.</li>
 * </ul>
 */
public final class SearchSortService {

    public enum SortField {
        DUE_DATE("Due date"),
        ESTIMATED_HOURS("Estimated hours"),
        TITLE("Title");

        private final String label;

        SortField(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public static final Comparator<Coursework> BY_TITLE_ASC = (a, b) -> {
        String ta = a.getTitle() == null ? "" : a.getTitle();
        String tb = b.getTitle() == null ? "" : b.getTitle();
        return ta.compareToIgnoreCase(tb);
    };

    public static final Comparator<Coursework> BY_DUE_DATE_ASC = (a, b) -> {
        LocalDate da = a.getDueDate();
        LocalDate db = b.getDueDate();
        if (da == null && db == null) {
            return 0;
        }
        if (da == null) {
            return 1;
        }
        if (db == null) {
            return -1;
        }
        return da.compareTo(db);
    };

    public static final Comparator<Coursework> BY_HOURS_ASC =
            (a, b) -> Double.compare(a.getEstimatedHours(), b.getEstimatedHours());

    private SearchSortService() {
        // utility class
    }

    /** Returns the comparator for the requested coursework field and direction. */
    public static Comparator<Coursework> comparatorFor(SortField field, boolean ascending) {
        Comparator<Coursework> base;
        switch (field) {
            case ESTIMATED_HOURS:
                base = BY_HOURS_ASC;
                break;
            case TITLE:
                base = BY_TITLE_ASC;
                break;
            case DUE_DATE:
            default:
                base = BY_DUE_DATE_ASC;
                break;
        }
        return ascending ? base : base.reversed();
    }

    /**
     * Hand-implemented top-down Merge Sort.
     *
     * <p>Returns a new sorted {@link ArrayList} without mutating {@code items}.
     * Preserves relative order of equal elements (stable).</p>
     */
    public static <T> List<T> mergeSort(List<T> items, Comparator<T> comparator) {
        if (items == null || items.isEmpty()) {
            return new ArrayList<>();
        }
        List<T> result = new ArrayList<>(items);
        if (result.size() <= 1) {
            return result;
        }
        List<T> scratch = new ArrayList<>(result);
        mergeSortRange(result, scratch, 0, result.size() - 1, comparator);
        return result;
    }

    private static <T> void mergeSortRange(List<T> items,
                                           List<T> scratch,
                                           int left,
                                           int right,
                                           Comparator<T> comparator) {
        if (left >= right) {
            return;
        }
        int mid = left + (right - left) / 2;
        mergeSortRange(items, scratch, left, mid, comparator);
        mergeSortRange(items, scratch, mid + 1, right, comparator);
        merge(items, scratch, left, mid, right, comparator);
    }

    private static <T> void merge(List<T> items,
                                  List<T> scratch,
                                  int left,
                                  int mid,
                                  int right,
                                  Comparator<T> comparator) {
        for (int i = left; i <= right; i++) {
            scratch.set(i, items.get(i));
        }
        int i = left;
        int j = mid + 1;
        int k = left;
        while (i <= mid && j <= right) {
            // <= 0 preserves stability when keys compare equal
            if (comparator.compare(scratch.get(i), scratch.get(j)) <= 0) {
                items.set(k++, scratch.get(i++));
            } else {
                items.set(k++, scratch.get(j++));
            }
        }
        while (i <= mid) {
            items.set(k++, scratch.get(i++));
        }
        while (j <= right) {
            items.set(k++, scratch.get(j++));
        }
    }

    /** Convenience method that sorts coursework using Merge Sort. */
    public static List<Coursework> sortCoursework(List<Coursework> items, SortField field, boolean ascending) {
        return mergeSort(items, comparatorFor(field, ascending));
    }

    /** Checks whether {@code items} is non-decreasing under {@code comparator}. */
    public static <T> boolean isSorted(List<T> items, Comparator<T> comparator) {
        if (items == null || items.size() <= 1) {
            return true;
        }
        for (int i = 1; i < items.size(); i++) {
            if (comparator.compare(items.get(i - 1), items.get(i)) > 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * Exact Binary Search by title (case-insensitive) on an already-sorted list.
     *
     * <p><strong>Precondition:</strong> {@code sortedByTitle} must be sorted in
     * ascending order by {@link #BY_TITLE_ASC}.</p>
     *
     * @throws IllegalStateException when the list is not sorted by title
     */
    public static List<Coursework> binarySearchByTitle(List<Coursework> sortedByTitle, String exactTitle) {
        if (!isSorted(sortedByTitle, BY_TITLE_ASC)) {
            throw new IllegalStateException("Binary search precondition failed: list must be sorted by title.");
        }
        if (sortedByTitle == null || sortedByTitle.isEmpty() || exactTitle == null || exactTitle.trim().isEmpty()) {
            return new ArrayList<>();
        }
        String target = exactTitle.trim();
        int low = 0;
        int high = sortedByTitle.size() - 1;
        int found = -1;

        while (low <= high) {
            int mid = low + (high - low) / 2;
            String midTitle = sortedByTitle.get(mid).getTitle();
            int cmp = (midTitle == null ? "" : midTitle).compareToIgnoreCase(target);
            if (cmp == 0) {
                found = mid;
                break;
            } else if (cmp < 0) {
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }

        return collectDuplicateMatches(sortedByTitle, found,
                cw -> cw.getTitle() != null && cw.getTitle().equalsIgnoreCase(target));
    }

    /**
     * Exact Binary Search by due date on an already-sorted list.
     *
     * <p><strong>Precondition:</strong> {@code sortedByDate} must be sorted in
     * ascending order by {@link #BY_DUE_DATE_ASC}.</p>
     *
     * @throws IllegalStateException when the list is not sorted by due date
     */
    public static List<Coursework> binarySearchByDate(List<Coursework> sortedByDate, LocalDate exactDate) {
        if (!isSorted(sortedByDate, BY_DUE_DATE_ASC)) {
            throw new IllegalStateException("Binary search precondition failed: list must be sorted by due date.");
        }
        if (sortedByDate == null || sortedByDate.isEmpty() || exactDate == null) {
            return new ArrayList<>();
        }
        int low = 0;
        int high = sortedByDate.size() - 1;
        int found = -1;

        while (low <= high) {
            int mid = low + (high - low) / 2;
            LocalDate midDate = sortedByDate.get(mid).getDueDate();
            int cmp = midDate == null ? 1 : midDate.compareTo(exactDate);
            if (cmp == 0) {
                found = mid;
                break;
            } else if (cmp < 0) {
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }

        return collectDuplicateMatches(sortedByDate, found,
                cw -> exactDate.equals(cw.getDueDate()));
    }

    /**
     * Convenience wrapper that sorts a copy by title with Merge Sort and runs
     * {@link #binarySearchByTitle(List, String)}.
     */
    public static List<Coursework> sortAndBinarySearchByTitle(List<Coursework> items, String exactTitle) {
        return binarySearchByTitle(mergeSort(items, BY_TITLE_ASC), exactTitle);
    }

    /**
     * Convenience wrapper that sorts a copy by due date with Merge Sort and runs
     * {@link #binarySearchByDate(List, LocalDate)}.
     */
    public static List<Coursework> sortAndBinarySearchByDate(List<Coursework> items, LocalDate exactDate) {
        return binarySearchByDate(mergeSort(items, BY_DUE_DATE_ASC), exactDate);
    }

    private interface MatchPredicate {
        boolean matches(Coursework coursework);
    }

    private static List<Coursework> collectDuplicateMatches(List<Coursework> sorted,
                                                            int foundIndex,
                                                            MatchPredicate predicate) {
        List<Coursework> matches = new ArrayList<>();
        if (foundIndex < 0) {
            return matches;
        }
        int start = foundIndex;
        while (start > 0 && predicate.matches(sorted.get(start - 1))) {
            start--;
        }
        int end = foundIndex;
        while (end + 1 < sorted.size() && predicate.matches(sorted.get(end + 1))) {
            end++;
        }
        for (int i = start; i <= end; i++) {
            matches.add(sorted.get(i));
        }
        return matches;
    }

    /**
     * Hand-implemented Linear Search for partial, case-insensitive matches across
     * title, description, and due date ({@code yyyy-MM-dd}).
     */
    public static List<Coursework> linearSearchCoursework(List<Coursework> items, String query) {
        if (items == null || items.isEmpty()) {
            return new ArrayList<>();
        }
        if (query == null || query.trim().isEmpty()) {
            return new ArrayList<>(items);
        }
        String needle = query.trim().toLowerCase();
        List<Coursework> matches = new ArrayList<>();
        for (Coursework cw : items) {
            String title = cw.getTitle() == null ? "" : cw.getTitle().toLowerCase();
            String desc = cw.getDescription() == null ? "" : cw.getDescription().toLowerCase();
            String due = DateUtils.format(cw.getDueDate()).toLowerCase();
            if (title.contains(needle) || desc.contains(needle) || due.contains(needle)) {
                matches.add(cw);
            }
        }
        return matches;
    }
}
