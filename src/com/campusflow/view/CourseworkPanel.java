package com.campusflow.view;

import com.campusflow.controller.AppContext;
import com.campusflow.model.Coursework;
import com.campusflow.service.SearchSortService;
import com.campusflow.util.DateUtils;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * The coursework list: a table plus an add/edit/delete toolbar.
 *
 * <p>Sorting is deliberately not enabled on the table (no auto row sorter) because
 * the assessed sort algorithms arrive in Milestone 2; letting Swing sort silently
 * would replace the marked feature with a library call.</p>
 */
public class CourseworkPanel extends JPanel implements Refreshable {

    private final AppContext context;
    private final CourseworkTableModel model;
    private final JTable table;
    private final JLabel countLabel = Theme.caption("");

    private final JTextField searchField = new JTextField(16);
    private final JComboBox<String> searchModeBox = new JComboBox<>(
            new String[]{"Linear (Partial)", "Binary Exact (Title)", "Binary Exact (Date)"});
    private final JComboBox<SearchSortService.SortField> sortFieldBox =
            new JComboBox<>(SearchSortService.SortField.values());
    private final JComboBox<String> sortOrderBox = new JComboBox<>(new String[]{"Ascending", "Descending"});
    private final JLabel filterStatusLabel = Theme.caption(" ");

    private enum FilterMode { NONE, SEARCH, SORT }
    private FilterMode activeFilterMode = FilterMode.NONE;

    public CourseworkPanel(AppContext context) {
        this.context = context;
        this.model = new CourseworkTableModel(context);
        this.table = new JTable(model);

        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new javax.swing.BoxLayout(titles, javax.swing.BoxLayout.Y_AXIS));
        JLabel title = Theme.heading("Coursework");
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel subtitle = Theme.subheading("Search, sort, and track coursework assignments.");
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        titles.add(title);
        titles.add(javax.swing.Box.createVerticalStrut(4));
        titles.add(subtitle);
        header.add(titles, BorderLayout.WEST);
        countLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        header.add(countLabel, BorderLayout.EAST);

        top.add(header, BorderLayout.NORTH);
        top.add(buildSearchSortBar(), BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        configureTable();
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        add(scroll, BorderLayout.CENTER);

        add(buildToolbar(), BorderLayout.SOUTH);
    }

    private void configureTable() {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setRowHeight(30);
        table.setAutoCreateRowSorter(false);
        table.setShowVerticalLines(false);
        table.getTableHeader().setReorderingAllowed(false);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.getColumnModel().getColumn(0).setPreferredWidth(230);
        table.getColumnModel().getColumn(5).setCellRenderer(new StatusRenderer());
        // Overdue is communicated by the red due date plus the status label, never by
        // colour alone (accessibility rule from the design system).
        table.getColumnModel().getColumn(2).setCellRenderer(new DueRenderer(model));
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2) {
                    if (context.getSessionContext().isAdmin()) {
                        editSelected();
                    } else {
                        viewSelected();
                    }
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> updateButtonStates());
    }

    private final JButton addButton = Theme.primaryButton("Add coursework");
    private final JButton viewButton = Theme.secondaryButton("View details");
    private final JButton editButton = Theme.secondaryButton("Edit");
    private final JButton deleteButton = Theme.dangerButton("Delete");
    private final JButton statusButton = Theme.secondaryButton("Advance status");

    private JPanel buildSearchSortBar() {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 6));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        controls.setOpaque(false);
        searchField.addActionListener(e -> runSearch());
        JButton searchBtn = Theme.primaryButton("Search");
        searchBtn.addActionListener(e -> runSearch());
        JButton sortBtn = Theme.secondaryButton("Sort");
        sortBtn.addActionListener(e -> runSort());
        JButton resetBtn = Theme.secondaryButton("Reset");
        resetBtn.addActionListener(e -> resetView());

        controls.add(new JLabel("Query:"));
        controls.add(searchField);
        controls.add(searchModeBox);
        controls.add(searchBtn);
        controls.add(new JLabel("Sort:"));
        controls.add(sortFieldBox);
        controls.add(sortOrderBox);
        controls.add(sortBtn);
        controls.add(resetBtn);

        card.add(controls, BorderLayout.CENTER);
        card.add(filterStatusLabel, BorderLayout.SOUTH);
        return card;
    }

    private void runSearch() {
        String query = searchField.getText().trim();
        int mode = searchModeBox.getSelectedIndex();
        List<Coursework> results;
        if (mode == 1) {
            results = context.getCourseworkController().binarySearchByTitle(query);
            filterStatusLabel.setText("Binary Search (exact title): " + results.size() + " match(es).");
        } else if (mode == 2) {
            try {
                LocalDate date = DateUtils.parse(query);
                results = context.getCourseworkController().binarySearchByDate(date);
                filterStatusLabel.setText("Binary Search (exact date " + query + "): " + results.size() + " match(es).");
            } catch (DateTimeParseException ex) {
                JOptionPane.showMessageDialog(this,
                        "Enter a valid date in yyyy-MM-dd format for Binary Search by date.",
                        "Invalid date", JOptionPane.WARNING_MESSAGE);
                return;
            }
        } else {
            results = context.getCourseworkController().linearSearch(query);
            filterStatusLabel.setText("Linear Search (partial title/description/date): " + results.size() + " match(es).");
        }
        activeFilterMode = FilterMode.SEARCH;
        model.setRows(results);
        countLabel.setText(model.getRowCount() + " record(s)");
        updateButtonStates();
    }

    private void runSort() {
        SearchSortService.SortField field = (SearchSortService.SortField) sortFieldBox.getSelectedItem();
        boolean asc = sortOrderBox.getSelectedIndex() == 0;
        List<Coursework> sorted = context.getCourseworkController().sort(field, asc);
        activeFilterMode = FilterMode.SORT;
        model.setRows(sorted);
        filterStatusLabel.setText("Merge Sort by " + field + " (" + (asc ? "Ascending" : "Descending") + ").");
        countLabel.setText(model.getRowCount() + " record(s)");
        updateButtonStates();
    }

    /** Triggers a Linear Search externally (for example from Dashboard or Top Header). */
    public void searchAndFilter(String query) {
        searchField.setText(query == null ? "" : query.trim());
        searchModeBox.setSelectedIndex(0);
        runSearch();
    }

    /** Clears active search/sort filters (used when signing out or switching accounts). */
    public void clearFilters() {
        searchField.setText("");
        activeFilterMode = FilterMode.NONE;
        filterStatusLabel.setText(" ");
    }

    private void resetView() {
        clearFilters();
        refresh();
    }

    private JPanel buildToolbar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.setOpaque(false);

        addButton.addActionListener(e -> openForm(null));
        viewButton.addActionListener(e -> viewSelected());
        editButton.addActionListener(e -> editSelected());
        deleteButton.addActionListener(e -> deleteSelected());
        statusButton.addActionListener(e -> advanceSelected());

        bar.add(addButton);
        bar.add(viewButton);
        bar.add(editButton);
        bar.add(deleteButton);
        bar.add(statusButton);
        return bar;
    }

    private void openForm(Coursework existing) {
        CourseworkFormDialog dialog = CourseworkFormDialog.open(
                javax.swing.SwingUtilities.getWindowAncestor(this), context, existing);
        if (dialog.isSaved()) {
            refresh();
        }
    }

    private void viewSelected() {
        Coursework selected = getSelected();
        if (selected == null) {
            return;
        }
        String status = context.getCourseworkController().effectiveStatus(selected).getLabel();
        String desc = (selected.getDescription() == null || selected.getDescription().isEmpty())
                ? "(No description provided)" : selected.getDescription();
        String details = "Title: " + selected.getTitle()
                + "\nModule: " + selected.getModuleCode()
                + "\nDue Date: " + DateUtils.format(selected.getDueDate())
                + "\nEstimated Hours: " + String.format("%.1f", selected.getEstimatedHours())
                + "\nPriority: " + selected.getPriority().getLabel()
                + "\nStatus: " + status
                + "\n\nDescription:\n" + desc;
        JOptionPane.showMessageDialog(this, details, "Coursework Details", JOptionPane.INFORMATION_MESSAGE);
    }

    private void editSelected() {
        if (!context.getSessionContext().isAdmin()) {
            return;
        }
        Coursework selected = getSelected();
        if (selected != null) {
            openForm(selected);
        }
    }

    private void deleteSelected() {
        Coursework selected = getSelected();
        if (selected == null) {
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this,
                "Delete \"" + selected.getTitle() + "\"?\nIts study tasks will also be removed.\n"
                        + "You can undo this from the status bar.",
                "Delete coursework", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            context.getCourseworkController().delete(selected.getId());
        }
    }

    private void advanceSelected() {
        Coursework selected = getSelected();
        if (selected != null) {
            context.getCourseworkController().advanceStatus(selected.getId());
        }
    }

    private Coursework getSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return null;
        }
        return model.get(row);
    }

    private void updateButtonStates() {
        boolean isAdmin = context.getSessionContext().isAdmin();
        boolean hasSelection = table.getSelectedRow() >= 0;
        addButton.setVisible(isAdmin);
        viewButton.setVisible(!isAdmin);
        editButton.setVisible(isAdmin);
        deleteButton.setVisible(isAdmin);
        statusButton.setText(isAdmin ? "Advance status" : "Update my progress");
        viewButton.setEnabled(!isAdmin && hasSelection);
        editButton.setEnabled(isAdmin && hasSelection);
        deleteButton.setEnabled(isAdmin && hasSelection);
        statusButton.setEnabled(hasSelection);
    }

    @Override
    public void refresh() {
        if (activeFilterMode == FilterMode.SEARCH) {
            runSearch();
            return;
        }
        if (activeFilterMode == FilterMode.SORT) {
            runSort();
            return;
        }
        model.setRows(context.getCourseworkRepository().getAll());
        countLabel.setText(model.getRowCount() + " record(s)");
        updateButtonStates();
    }

    /** Table model exposing the read-only columns of every coursework record. */
    private static final class CourseworkTableModel extends AbstractTableModel {
        private final AppContext context;
        private final String[] columns = {"Title", "Module", "Due", "Hours", "Priority", "Status"};
        private final List<Coursework> rows = new ArrayList<>();

        CourseworkTableModel(AppContext context) {
            this.context = context;
        }

        void setRows(List<Coursework> newRows) {
            rows.clear();
            rows.addAll(newRows);
            fireTableDataChanged();
        }

        Coursework get(int row) {
            return rows.get(row);
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public boolean isCellEditable(int rowIndex, int columnIndex) {
            return false;
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            Coursework c = rows.get(rowIndex);
            switch (columnIndex) {
                case 0:
                    return c.getTitle();
                case 1:
                    return c.getModuleCode();
                case 2:
                    return c.getDueDate() == null ? "" : c.getDueDate().toString();
                case 3:
                    return String.format("%.1f", c.getEstimatedHours());
                case 4:
                    return c.getPriority().getLabel();
                case 5:
                    return context.getCourseworkController().effectiveStatus(c).getLabel();
                default:
                    return "";
            }
        }
    }

    /** Renders the status column with its label plus a colour cue. */
    private static final class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(
                    table, value, isSelected, hasFocus, row, column);
            String text = String.valueOf(value);
            if (!isSelected) {
                if (text.startsWith("Submitted")) {
                    component.setForeground(Theme.SUCCESS);
                } else if (text.startsWith("In progress")) {
                    component.setForeground(Theme.PRIMARY);
                } else {
                    component.setForeground(Theme.SECONDARY);
                }
                component.setBackground(Color.WHITE);
            }
            setFont(Theme.body());
            return component;
        }
    }

    /** Renders the due date, flagging overdue and soon-due records in text and colour. */
    private static final class DueRenderer extends DefaultTableCellRenderer {
        private final CourseworkTableModel tableModel;

        DueRenderer(CourseworkTableModel tableModel) {
            this.tableModel = tableModel;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(
                    table, value, isSelected, hasFocus, row, column);
            String text = String.valueOf(value);
            if (!isSelected) {
                component.setForeground(Theme.SECONDARY);
                try {
                    java.time.LocalDate due = java.time.LocalDate.parse(text);
                    Object statusObj = tableModel.getValueAt(row, 5);
                    boolean submitted = "Submitted".equals(String.valueOf(statusObj));
                    boolean overdue = !submitted && due.isBefore(java.time.LocalDate.now());
                    component.setForeground(Theme.dueColour(overdue, false));
                } catch (RuntimeException ignored) {
                    // Non-date text keeps the neutral colour.
                }
            }
            setFont(Theme.body());
            return component;
        }
    }
}
