package com.academicplanner.view;

import com.academicplanner.controller.AppContext;
import com.academicplanner.model.Coursework;
import com.academicplanner.model.Module;
import com.academicplanner.model.Priority;
import com.academicplanner.model.Status;
import com.academicplanner.service.ValidationException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;

/**
 * Modal form for creating and editing coursework.
 *
 * <p>Validation runs in the controller, and any {@link ValidationException} message
 * is shown inline above the buttons instead of closing the dialog, so the user never
 * loses what they typed.</p>
 */
public class CourseworkFormDialog extends JDialog {

    private final AppContext context;
    private final Coursework existing;

    private final JTextField titleField = new JTextField(24);
    private final JTextArea descriptionArea = new JTextArea(4, 24);
    private final JComboBox<Module> moduleBox = new JComboBox<>();
    private final JTextField dueDateField = new JTextField(12);
    private final JTextField hoursField = new JTextField(8);
    private final JComboBox<Priority> priorityBox = new JComboBox<>(Priority.values());
    private final JComboBox<Status> statusBox = new JComboBox<>(Status.values());
    private final JLabel errorLabel = new JLabel(" ");

    private boolean saved;

    public CourseworkFormDialog(Window owner, AppContext context, Coursework existing) {
        super(owner, existing == null ? "Add coursework" : "Edit coursework",
                ModalityType.APPLICATION_MODAL);
        this.context = context;
        this.existing = existing;

        setLayout(new BorderLayout());
        getContentPane().setBackground(Theme.SURFACE);

        add(buildForm(), BorderLayout.CENTER);
        add(buildButtons(), BorderLayout.SOUTH);

        loadModules();
        if (existing != null) {
            prefill();
        }

        pack();
        setMinimumSize(new Dimension(520, 480));
        setLocationRelativeTo(owner);
        getRootPane().registerKeyboardAction(e -> dispose(),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private JPanel buildForm() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Theme.SURFACE);
        panel.setBorder(BorderFactory.createEmptyBorder(20, 22, 8, 22));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 10, 10);
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;

        addRow(panel, gbc, 0, "Title", titleField);
        addRow(panel, gbc, 1, "Module", moduleBox);

        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setFont(Theme.body());
        descriptionArea.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        JScrollPane descriptionScroll = new JScrollPane(descriptionArea);
        descriptionScroll.setPreferredSize(new Dimension(320, 90));
        addRow(panel, gbc, 2, "Description", descriptionScroll);

        JPanel dateRow = new JPanel(new BorderLayout(8, 0));
        dateRow.setOpaque(false);
        dateRow.add(dueDateField, BorderLayout.WEST);
        dateRow.add(Theme.caption("yyyy-MM-dd"), BorderLayout.CENTER);
        addRow(panel, gbc, 3, "Due date", dateRow);

        JPanel hoursRow = new JPanel(new BorderLayout(8, 0));
        hoursRow.setOpaque(false);
        hoursRow.add(hoursField, BorderLayout.WEST);
        hoursRow.add(Theme.caption("estimated study hours"), BorderLayout.CENTER);
        addRow(panel, gbc, 4, "Hours", hoursRow);

        addRow(panel, gbc, 5, "Priority", priorityBox);
        addRow(panel, gbc, 6, "Status", statusBox);

        errorLabel.setFont(Theme.caption());
        errorLabel.setForeground(Theme.ERROR);
        gbc.gridx = 0;
        gbc.gridy = 7;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(4, 0, 0, 0);
        panel.add(errorLabel, gbc);

        return panel;
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component field) {
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.gridwidth = 1;
        gbc.weightx = 0;
        JLabel caption = new JLabel(label);
        caption.setFont(Theme.bodyBold());
        panel.add(caption, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(field, gbc);
    }

    private JPanel buildButtons() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        bar.setBackground(Theme.SURFACE);
        bar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER));

        JButton cancel = Theme.secondaryButton("Cancel");
        cancel.addActionListener(e -> dispose());

        JButton save = Theme.primaryButton(existing == null ? "Add coursework" : "Save changes");
        save.addActionListener(e -> attemptSave());

        bar.add(cancel);
        bar.add(save);
        return bar;
    }

    private void loadModules() {
        moduleBox.removeAllItems();
        for (Module module : context.getModuleRepository().getAll()) {
            moduleBox.addItem(module);
        }
        if (moduleBox.getItemCount() == 0) {
            moduleBox.setEnabled(false);
            errorLabel.setText("Add a module first, then come back to add coursework.");
        }
    }

    private void prefill() {
        titleField.setText(existing.getTitle());
        descriptionArea.setText(existing.getDescription());
        dueDateField.setText(existing.getDueDate() == null ? "" : existing.getDueDate().toString());
        hoursField.setText(String.valueOf(existing.getEstimatedHours()));
        priorityBox.setSelectedItem(existing.getPriority());
        statusBox.setSelectedItem(existing.getStatus());
        for (int i = 0; i < moduleBox.getItemCount(); i++) {
            if (moduleBox.getItemAt(i).getCode().equalsIgnoreCase(existing.getModuleCode())) {
                moduleBox.setSelectedIndex(i);
                break;
            }
        }
    }

    private void attemptSave() {
        Module module = (Module) moduleBox.getSelectedItem();
        if (module == null) {
            errorLabel.setText("Please add a module before adding coursework.");
            return;
        }
        try {
            boolean ok;
            if (existing == null) {
                ok = context.getCourseworkController().add(
                        titleField.getText(),
                        descriptionArea.getText(),
                        module.getCode(),
                        dueDateField.getText(),
                        hoursField.getText(),
                        (Priority) priorityBox.getSelectedItem(),
                        (Status) statusBox.getSelectedItem()) != null;
            } else {
                ok = context.getCourseworkController().update(
                        existing.getId(),
                        titleField.getText(),
                        descriptionArea.getText(),
                        module.getCode(),
                        dueDateField.getText(),
                        hoursField.getText(),
                        (Priority) priorityBox.getSelectedItem(),
                        (Status) statusBox.getSelectedItem());
            }
            if (ok) {
                saved = true;
                dispose();
            } else {
                errorLabel.setText("Save failed; changes were reverted.");
            }
        } catch (ValidationException ex) {
            // Shown inline so the entered values stay visible.
            errorLabel.setText(ex.getMessage());
        }
    }

    /** @return true when the dialog closed after a successful save */
    public boolean isSaved() {
        return saved;
    }

    /** Convenience factory that returns the created dialog. */
    public static CourseworkFormDialog open(Window owner, AppContext context, Coursework existing) {
        CourseworkFormDialog dialog = new CourseworkFormDialog(owner, context, existing);
        dialog.setVisible(true);
        return dialog;
    }
}
