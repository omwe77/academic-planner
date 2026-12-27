package com.academicplanner.view;

import com.academicplanner.controller.AppContext;
import com.academicplanner.model.Coursework;
import com.academicplanner.model.Module;
import com.academicplanner.service.ValidationException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Module screen: the categories coursework belongs to.
 *
 * <p>Provides create, update and delete with the no-duplicate-code rule enforced by
 * the controller, and refuses to delete a module that still has coursework.</p>
 */
public class ModulePanel extends JPanel implements Refreshable {

    private final AppContext context;
    private final ModuleTableModel model = new ModuleTableModel();
    private final JTable table = new JTable(model);

    private final JTextField codeField = new JTextField(10);
    private final JTextField nameField = new JTextField(24);
    private final JTextField creditsField = new JTextField(6);
    private final JLabel messageLabel = new JLabel(" ");

    private String editingCode;

    public ModulePanel(AppContext context) {
        this.context = context;

        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel title = Theme.heading("Modules");
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel subtitle = Theme.subheading("Your modules, which act as coursework categories. Codes must be unique.");
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        header.add(title);
        header.add(Box.createVerticalStrut(4));
        header.add(subtitle);
        add(header, BorderLayout.NORTH);

        configureTable();
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        add(scroll, BorderLayout.CENTER);

        add(buildForm(), BorderLayout.SOUTH);
    }

    private void configureTable() {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setRowHeight(30);
        table.setShowVerticalLines(false);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(0).setPreferredWidth(120);
        table.getColumnModel().getColumn(1).setPreferredWidth(420);
        table.getColumnModel().getColumn(2).setPreferredWidth(80);
        table.getColumnModel().getColumn(3).setPreferredWidth(100);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectionIntoForm();
            }
        });
    }

    private JPanel buildForm() {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 10));

        JLabel caption = new JLabel("Module details");
        caption.setFont(Theme.h2());
        card.add(caption, BorderLayout.NORTH);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 0, 8);
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0;
        gbc.gridy = 0;
        JLabel codeLabel = new JLabel("Code");
        codeLabel.setFont(Theme.bodyBold());
        fields.add(codeLabel, gbc);
        gbc.gridx = 1;
        fields.add(codeField, gbc);
        gbc.gridx = 2;
        JLabel nameLabel = new JLabel("Name");
        nameLabel.setFont(Theme.bodyBold());
        fields.add(nameLabel, gbc);
        gbc.gridx = 3;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        fields.add(nameField, gbc);
        gbc.gridx = 4;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        JLabel creditsLabel = new JLabel("Credits");
        creditsLabel.setFont(Theme.bodyBold());
        fields.add(creditsLabel, gbc);
        gbc.gridx = 5;
        fields.add(creditsField, gbc);

        card.add(fields, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);

        JButton save = Theme.primaryButton("Add module");
        save.addActionListener(e -> saveModule(false));

        JButton update = Theme.secondaryButton("Save changes");
        update.addActionListener(e -> saveModule(true));

        JButton clear = Theme.secondaryButton("Clear");
        clear.addActionListener(e -> clearForm());

        JButton delete = Theme.dangerButton("Delete");
        delete.addActionListener(e -> deleteSelected());

        actions.add(save);
        actions.add(update);
        actions.add(clear);
        actions.add(delete);
        actions.add(messageLabel);

        messageLabel.setFont(Theme.caption());
        messageLabel.setForeground(Theme.SECONDARY);

        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private void saveModule(boolean update) {
        try {
            boolean ok;
            if (update) {
                if (editingCode == null) {
                    messageLabel.setForeground(Theme.ERROR);
                    messageLabel.setText("Select a module in the table first.");
                    return;
                }
                ok = context.getModuleController().update(editingCode,
                        codeField.getText(), nameField.getText(), creditsField.getText());
            } else {
                ok = context.getModuleController().add(
                        codeField.getText(), nameField.getText(), creditsField.getText());
            }
            if (ok) {
                messageLabel.setForeground(Theme.SUCCESS);
                messageLabel.setText(update ? "Module updated." : "Module added.");
                clearForm();
            } else {
                messageLabel.setForeground(Theme.ERROR);
                messageLabel.setText("Save failed; changes were reverted.");
            }
        } catch (ValidationException ex) {
            messageLabel.setForeground(Theme.ERROR);
            messageLabel.setText(ex.getMessage());
        }
    }

    private void deleteSelected() {
        Module selected = getSelected();
        if (selected == null) {
            messageLabel.setForeground(Theme.ERROR);
            messageLabel.setText("Select a module in the table first.");
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this,
                "Delete module " + selected.getCode() + "?",
                "Delete module", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            context.getModuleController().delete(selected.getCode());
        }
    }

    private Module getSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return null;
        }
        return model.get(row);
    }

    private void loadSelectionIntoForm() {
        Module selected = getSelected();
        if (selected == null) {
            return;
        }
        editingCode = selected.getCode();
        codeField.setText(selected.getCode());
        nameField.setText(selected.getName());
        creditsField.setText(String.valueOf(selected.getCredits()));
    }

    private void clearForm() {
        editingCode = null;
        codeField.setText("");
        nameField.setText("");
        creditsField.setText("");
        table.clearSelection();
    }

    @Override
    public void refresh() {
        model.setRows(context.getModuleRepository().getAll(), context.getCourseworkRepository().getAll());
        if (editingCode != null && context.getModuleRepository().findByCode(editingCode) == null) {
            clearForm();
        }
    }

    /** Table model that also shows how many coursework records use each module. */
    private static final class ModuleTableModel extends AbstractTableModel {
        private final String[] columns = {"Code", "Name", "Credits", "Coursework"};
        private final List<Module> rows = new ArrayList<>();
        private List<Coursework> courseworks = new ArrayList<>();

        void setRows(List<Module> newRows, List<Coursework> newCourseworks) {
            rows.clear();
            rows.addAll(newRows);
            courseworks = new ArrayList<>(newCourseworks);
            fireTableDataChanged();
        }

        Module get(int row) {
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
            Module module = rows.get(rowIndex);
            switch (columnIndex) {
                case 0:
                    return module.getCode();
                case 1:
                    return module.getName();
                case 2:
                    return module.getCredits();
                case 3:
                    return countFor(module.getCode());
                default:
                    return "";
            }
        }

        private int countFor(String code) {
            int count = 0;
            for (Coursework coursework : courseworks) {
                if (coursework.getModuleCode().equalsIgnoreCase(code)) {
                    count++;
                }
            }
            return count;
        }
    }
}
