package com.academicplanner.view;

import com.academicplanner.controller.AppContext;
import com.academicplanner.model.Module;
import com.academicplanner.model.TeachingSchedule;
import com.academicplanner.service.SearchSortService;
import com.academicplanner.service.ValidationException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;

/**
 * Teaching timetable screen: full CRUD for Teacher/Admin, read-only view for Student.
 */
public class TimetablePanel extends JPanel implements Refreshable {

    private final AppContext context;
    private final ScheduleTableModel model = new ScheduleTableModel();
    private final JTable table = new JTable(model);

    private final JComboBox<String> moduleBox = new JComboBox<>();
    private final JTextField classField = new JTextField(8);
    private final JComboBox<DayOfWeek> dayBox = new JComboBox<>(DayOfWeek.values());
    private final JTextField startField = new JTextField(6);
    private final JTextField endField = new JTextField(6);
    private final JTextField roomField = new JTextField(10);
    private final JTextField teacherField = new JTextField(14);
    private final JLabel messageLabel = new JLabel(" ");
    private final JTextField filterField = new JTextField(16);
    private final JComboBox<String> sortBox = new JComboBox<>(
            new String[]{"Day & Start Time", "Module", "Class"});
    private final JPanel adminFormPanel;

    private String editingId;

    public TimetablePanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel title = Theme.heading("Teaching timetable");
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel subtitle = Theme.subheading("Weekly class sessions, timings, rooms, and lecturers.");
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        header.add(title);
        header.add(Box.createVerticalStrut(4));
        header.add(subtitle);
        top.add(header, BorderLayout.NORTH);
        top.add(buildFilterBar(), BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setRowHeight(28);
        table.setShowVerticalLines(false);
        table.getTableHeader().setReorderingAllowed(false);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && context.getSessionContext().isAdmin()) {
                loadSelectedIntoForm();
            }
        });
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        add(scroll, BorderLayout.CENTER);

        adminFormPanel = buildForm();
        add(adminFormPanel, BorderLayout.SOUTH);
    }

    private JPanel buildFilterBar() {
        JPanel bar = Theme.card();
        bar.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 2));
        JButton applyBtn = Theme.primaryButton("Filter / Sort");
        applyBtn.addActionListener(e -> applyFilterAndSort());
        JButton resetBtn = Theme.secondaryButton("Reset");
        resetBtn.addActionListener(e -> {
            filterField.setText("");
            sortBox.setSelectedIndex(0);
            applyFilterAndSort();
        });
        bar.add(new JLabel("Filter:"));
        bar.add(filterField);
        bar.add(new JLabel("Sort by:"));
        bar.add(sortBox);
        bar.add(applyBtn);
        bar.add(resetBtn);
        return bar;
    }

    private void applyFilterAndSort() {
        String needle = filterField.getText() == null ? "" : filterField.getText().trim().toLowerCase();
        List<TeachingSchedule> filtered = new ArrayList<>();
        for (TeachingSchedule s : context.getTeachingScheduleController().getAll()) {
            if (needle.isEmpty()
                    || s.getModuleCode().toLowerCase().contains(needle)
                    || s.getClassName().toLowerCase().contains(needle)
                    || s.getRoom().toLowerCase().contains(needle)
                    || s.getTeacherName().toLowerCase().contains(needle)
                    || s.getDayOfWeek().name().toLowerCase().contains(needle)) {
                filtered.add(s);
            }
        }
        int sortIdx = sortBox.getSelectedIndex();
        List<TeachingSchedule> sorted = SearchSortService.mergeSort(filtered, (a, b) -> {
            if (sortIdx == 1) {
                return a.getModuleCode().compareToIgnoreCase(b.getModuleCode());
            }
            if (sortIdx == 2) {
                return a.getClassName().compareToIgnoreCase(b.getClassName());
            }
            int dayCmp = a.getDayOfWeek().compareTo(b.getDayOfWeek());
            return dayCmp != 0 ? dayCmp : a.getStartTime().compareTo(b.getStartTime());
        });
        model.setRows(sorted);
    }

    private JPanel buildForm() {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 8));

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 8, 8);
        gbc.anchor = GridBagConstraints.WEST;

        addField(grid, gbc, 0, 0, "Module", moduleBox);
        addField(grid, gbc, 2, 0, "Class", classField);
        addField(grid, gbc, 4, 0, "Day", dayBox);
        addField(grid, gbc, 0, 1, "Start (HH:mm)", startField);
        addField(grid, gbc, 2, 1, "End (HH:mm)", endField);
        addField(grid, gbc, 4, 1, "Room", roomField);
        addField(grid, gbc, 0, 2, "Teacher", teacherField);

        card.add(grid, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        messageLabel.setFont(Theme.caption());
        messageLabel.setForeground(Theme.ERROR);
        bottom.add(messageLabel, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        buttons.setOpaque(false);
        JButton save = Theme.primaryButton("Save session");
        save.addActionListener(e -> save());
        JButton clear = Theme.secondaryButton("Clear");
        clear.addActionListener(e -> clearForm());
        JButton delete = Theme.dangerButton("Delete");
        delete.addActionListener(e -> deleteSelected());
        buttons.add(save);
        buttons.add(clear);
        buttons.add(delete);
        bottom.add(buttons, BorderLayout.SOUTH);
        card.add(bottom, BorderLayout.SOUTH);
        return card;
    }

    private static void addField(JPanel panel, GridBagConstraints gbc, int x, int y,
                                 String label, javax.swing.JComponent comp) {
        gbc.gridx = x;
        gbc.gridy = y;
        JLabel l = new JLabel(label);
        l.setFont(Theme.bodyBold());
        panel.add(l, gbc);
        gbc.gridx = x + 1;
        panel.add(comp, gbc);
    }

    private void save() {
        try {
            String moduleCode = (String) moduleBox.getSelectedItem();
            DayOfWeek day = (DayOfWeek) dayBox.getSelectedItem();
            boolean ok;
            if (editingId == null) {
                ok = context.getTeachingScheduleController().add(moduleCode, classField.getText(), day,
                        startField.getText(), endField.getText(), roomField.getText(), teacherField.getText()) != null;
            } else {
                ok = context.getTeachingScheduleController().update(editingId, moduleCode, classField.getText(), day,
                        startField.getText(), endField.getText(), roomField.getText(), teacherField.getText());
            }
            if (ok) {
                clearForm();
            } else {
                messageLabel.setText("Save failed; changes were reverted.");
            }
        } catch (ValidationException | SecurityException ex) {
            messageLabel.setText(ex.getMessage());
        }
    }

    private void deleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return;
        }
        TeachingSchedule s = model.get(row);
        int choice = JOptionPane.showConfirmDialog(this,
                "Delete timetable session for " + s.getModuleCode() + " (" + s.getDayOfWeek() + ")?",
                "Delete session", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            if (context.getTeachingScheduleController().delete(s.getId())) {
                clearForm();
            } else {
                messageLabel.setText("Save failed; changes were reverted.");
            }
        }
    }

    private void loadSelectedIntoForm() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return;
        }
        TeachingSchedule s = model.get(row);
        editingId = s.getId();
        moduleBox.setSelectedItem(s.getModuleCode());
        classField.setText(s.getClassName());
        dayBox.setSelectedItem(s.getDayOfWeek());
        startField.setText(s.getStartTime().toString());
        endField.setText(s.getEndTime().toString());
        roomField.setText(s.getRoom());
        teacherField.setText(s.getTeacherName());
        messageLabel.setText(" ");
    }

    private void clearForm() {
        editingId = null;
        classField.setText("");
        startField.setText("");
        endField.setText("");
        roomField.setText("");
        teacherField.setText("");
        messageLabel.setText(" ");
        table.clearSelection();
    }

    @Override
    public void refresh() {
        boolean isAdmin = context.getSessionContext().isAdmin();
        adminFormPanel.setVisible(isAdmin);

        moduleBox.removeAllItems();
        for (Module m : context.getModuleRepository().getAll()) {
            moduleBox.addItem(m.getCode());
        }
        applyFilterAndSort();
    }

    private static final class ScheduleTableModel extends AbstractTableModel {
        private static final String[] COLS = {"Module", "Class", "Day", "Start", "End", "Room", "Teacher"};
        private List<TeachingSchedule> rows = new ArrayList<>();

        void setRows(List<TeachingSchedule> rows) {
            this.rows = new ArrayList<>(rows);
            fireTableDataChanged();
        }

        TeachingSchedule get(int row) {
            return rows.get(row);
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLS[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            TeachingSchedule s = rows.get(rowIndex);
            switch (columnIndex) {
                case 0: return s.getModuleCode();
                case 1: return s.getClassName();
                case 2: return s.getDayOfWeek();
                case 3: return s.getStartTime();
                case 4: return s.getEndTime();
                case 5: return s.getRoom();
                case 6: return s.getTeacherName();
                default: return "";
            }
        }
    }
}
