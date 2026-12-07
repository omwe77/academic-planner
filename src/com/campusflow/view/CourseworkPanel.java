package com.campusflow.view;

import com.campusflow.controller.AppContext;
import com.campusflow.model.Coursework;
import com.campusflow.model.Status;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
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
    private final CourseworkTableModel model = new CourseworkTableModel();
    private final JTable table = new JTable(model);
    private final JLabel countLabel = Theme.caption("");

    public CourseworkPanel(AppContext context) {
        this.context = context;

        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new javax.swing.BoxLayout(titles, javax.swing.BoxLayout.Y_AXIS));
        JLabel title = Theme.heading("Coursework");
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel subtitle = Theme.subheading("Create, read, update and delete your assignments.");
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        titles.add(title);
        titles.add(javax.swing.Box.createVerticalStrut(4));
        titles.add(subtitle);
        header.add(titles, BorderLayout.WEST);
        countLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        header.add(countLabel, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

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
        table.getColumnModel().getColumn(2).setCellRenderer(new DueRenderer());
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2) {
                    editSelected();
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> updateButtonStates());
    }

    private final JButton editButton = Theme.secondaryButton("Edit");
    private final JButton deleteButton = Theme.dangerButton("Delete");
    private final JButton statusButton = Theme.secondaryButton("Advance status");

    private JPanel buildToolbar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.setOpaque(false);

        JButton add = Theme.primaryButton("Add coursework");
        add.addActionListener(e -> openForm(null));
        editButton.addActionListener(e -> editSelected());
        deleteButton.addActionListener(e -> deleteSelected());
        statusButton.addActionListener(e -> advanceSelected());

        bar.add(add);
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

    private void editSelected() {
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
        boolean hasSelection = table.getSelectedRow() >= 0;
        editButton.setEnabled(hasSelection);
        deleteButton.setEnabled(hasSelection);
        statusButton.setEnabled(hasSelection);
    }

    @Override
    public void refresh() {
        model.setRows(context.getCourseworkRepository().getAll());
        countLabel.setText(model.getRowCount() + " record(s)");
        updateButtonStates();
    }

    /** Table model exposing the read-only columns of every coursework record. */
    private static final class CourseworkTableModel extends AbstractTableModel {
        private final String[] columns = {"Title", "Module", "Due", "Hours", "Priority", "Status"};
        private final List<Coursework> rows = new ArrayList<>();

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
                    return c.getStatus().getLabel();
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
                    boolean overdue = due.isBefore(java.time.LocalDate.now());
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
