package com.academicplanner.view;

import com.academicplanner.controller.AppContext;
import com.academicplanner.model.ExamSchedule;
import com.academicplanner.model.Module;
import com.academicplanner.service.SearchSortService;
import com.academicplanner.service.ValidationException;
import com.academicplanner.util.DateUtils;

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
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Examination schedule screen: CRUD for Teacher/Admin, read-only with countdown
 * for Student.
 */
public class ExamPanel extends JPanel implements Refreshable {

    private final AppContext context;
    private final ExamTableModel model = new ExamTableModel();
    private final JTable table = new JTable(model);

    private final JComboBox<String> moduleBox = new JComboBox<>();
    private final JTextField classField = new JTextField(8);
    private final JTextField dateField = new JTextField(10);
    private final JTextField startField = new JTextField(6);
    private final JTextField endField = new JTextField(6);
    private final JTextField venueField = new JTextField(12);
    private final JTextField instructionsField = new JTextField(20);
    private final JLabel messageLabel = new JLabel(" ");
    private final JTextField filterField = new JTextField(16);
    private final JComboBox<String> sortBox = new JComboBox<>(
            new String[]{"Date (Earliest first)", "Date (Latest first)", "Module"});
    private final JPanel adminFormPanel;

    private String editingId;

    public ExamPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel title = Theme.heading("Examinations");
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel subtitle = Theme.subheading("Scheduled examination dates, times, venues, and instructions.");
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
        List<ExamSchedule> filtered = new ArrayList<>();
        for (ExamSchedule ex : context.getExamScheduleController().getAll()) {
            if (needle.isEmpty()
                    || ex.getModuleCode().toLowerCase().contains(needle)
                    || ex.getClassName().toLowerCase().contains(needle)
                    || ex.getVenue().toLowerCase().contains(needle)
                    || DateUtils.format(ex.getExamDate()).toLowerCase().contains(needle)) {
                filtered.add(ex);
            }
        }
        int sortIdx = sortBox.getSelectedIndex();
        List<ExamSchedule> sorted = SearchSortService.mergeSort(filtered, (a, b) -> {
            if (sortIdx == 1) {
                return b.getExamDate().compareTo(a.getExamDate());
            }
            if (sortIdx == 2) {
                return a.getModuleCode().compareToIgnoreCase(b.getModuleCode());
            }
            int dateCmp = a.getExamDate().compareTo(b.getExamDate());
            return dateCmp != 0 ? dateCmp : a.getStartTime().compareTo(b.getStartTime());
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
        addField(grid, gbc, 4, 0, "Date (yyyy-MM-dd)", dateField);
        addField(grid, gbc, 0, 1, "Start (HH:mm)", startField);
        addField(grid, gbc, 2, 1, "End (HH:mm)", endField);
        addField(grid, gbc, 4, 1, "Venue", venueField);
        addField(grid, gbc, 0, 2, "Instructions", instructionsField);

        card.add(grid, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        messageLabel.setFont(Theme.caption());
        messageLabel.setForeground(Theme.ERROR);
        bottom.add(messageLabel, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        buttons.setOpaque(false);
        JButton save = Theme.primaryButton("Save exam");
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
            boolean ok;
            if (editingId == null) {
                ok = context.getExamScheduleController().add(moduleCode, classField.getText(),
                        dateField.getText(), startField.getText(), endField.getText(),
                        venueField.getText(), instructionsField.getText()) != null;
            } else {
                ok = context.getExamScheduleController().update(editingId, moduleCode, classField.getText(),
                        dateField.getText(), startField.getText(), endField.getText(),
                        venueField.getText(), instructionsField.getText());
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
        ExamSchedule e = model.get(row);
        int choice = JOptionPane.showConfirmDialog(this,
                "Delete examination for " + e.getModuleCode() + " on " + DateUtils.format(e.getExamDate()) + "?",
                "Delete exam", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            if (context.getExamScheduleController().delete(e.getId())) {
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
        ExamSchedule e = model.get(row);
        editingId = e.getId();
        moduleBox.setSelectedItem(e.getModuleCode());
        classField.setText(e.getClassName());
        dateField.setText(DateUtils.format(e.getExamDate()));
        startField.setText(e.getStartTime().toString());
        endField.setText(e.getEndTime().toString());
        venueField.setText(e.getVenue());
        instructionsField.setText(e.getInstructions());
        messageLabel.setText(" ");
    }

    private void clearForm() {
        editingId = null;
        classField.setText("");
        dateField.setText("");
        startField.setText("");
        endField.setText("");
        venueField.setText("");
        instructionsField.setText("");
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

    private static final class ExamTableModel extends AbstractTableModel {
        private static final String[] COLS = {"Module", "Class", "Date", "Time", "Venue", "Status", "Instructions"};
        private List<ExamSchedule> rows = new ArrayList<>();

        void setRows(List<ExamSchedule> rows) {
            this.rows = new ArrayList<>(rows);
            fireTableDataChanged();
        }

        ExamSchedule get(int row) {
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
            ExamSchedule e = rows.get(rowIndex);
            switch (columnIndex) {
                case 0: return e.getModuleCode();
                case 1: return e.getClassName();
                case 2: return DateUtils.format(e.getExamDate());
                case 3: return e.getStartTime() + "-" + e.getEndTime();
                case 4: return e.getVenue();
                case 5: return countdownLabel(e.getExamDate());
                case 6: return e.getInstructions();
                default: return "";
            }
        }

        private static String countdownLabel(LocalDate date) {
            if (date == null) {
                return "";
            }
            long days = ChronoUnit.DAYS.between(LocalDate.now(), date);
            if (days < 0) {
                return "Completed";
            }
            if (days == 0) {
                return "Today";
            }
            return "In " + days + " day(s)";
        }
    }
}
