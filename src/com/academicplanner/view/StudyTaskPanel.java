package com.academicplanner.view;

import com.academicplanner.controller.AppContext;
import com.academicplanner.model.Coursework;
import com.academicplanner.model.StudyTask;
import com.academicplanner.service.ValidationException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;

/**
 * Study task checklist for one piece of coursework.
 *
 * <p>Demonstrates the linked-list structure: tasks are added, toggled and removed
 * rather than randomly indexed, which is the workload a LinkedList handles well.</p>
 */
public class StudyTaskPanel extends JPanel implements Refreshable {

    private final AppContext context;

    private final JComboBox<Coursework> courseworkBox = new JComboBox<>();
    private final DefaultListModel<StudyTask> listModel = new DefaultListModel<>();
    private final JList<StudyTask> taskList = new JList<>(listModel);
    private final JTextField newTaskField = new JTextField(26);
    private final JLabel messageLabel = new JLabel(" ");
    private final JLabel progressLabel = Theme.caption("");

    private boolean populatingCombo;

    public StudyTaskPanel(AppContext context) {
        this.context = context;

        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel title = Theme.heading("Study tasks");
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel subtitle = Theme.subheading("Break each assignment into small steps and tick them off.");
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        header.add(title);
        header.add(Box.createVerticalStrut(4));
        header.add(subtitle);
        add(header, BorderLayout.NORTH);

        JPanel selector = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        selector.setOpaque(false);
        JLabel label = new JLabel("Coursework");
        label.setFont(Theme.bodyBold());
        selector.add(label);
        selector.add(courseworkBox);
        selector.add(progressLabel);
        courseworkBox.addActionListener(e -> {
            if (!populatingCombo) {
                reloadTasks();
            }
        });

        taskList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        taskList.setFixedCellHeight(30);
        taskList.setCellRenderer(new TaskRenderer());
        JScrollPane scroll = new JScrollPane(taskList);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));

        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.setOpaque(false);
        center.add(selector, BorderLayout.NORTH);
        center.add(scroll, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        add(buildFooter(), BorderLayout.SOUTH);
    }

    private JPanel buildFooter() {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 8));

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.setOpaque(false);
        JLabel label = new JLabel("New task");
        label.setFont(Theme.bodyBold());
        row.add(label);
        row.add(newTaskField);

        JButton add = Theme.primaryButton("Add task");
        add.addActionListener(e -> addTask());
        newTaskField.addActionListener(e -> addTask());
        row.add(add);

        JButton edit = Theme.secondaryButton("Edit task");
        edit.addActionListener(e -> editTask());
        row.add(edit);

        JButton toggle = Theme.secondaryButton("Toggle done");
        toggle.addActionListener(e -> toggleTask());
        row.add(toggle);

        JButton delete = Theme.dangerButton("Delete task");
        delete.addActionListener(e -> deleteTask());
        row.add(delete);

        row.add(messageLabel);
        messageLabel.setFont(Theme.caption());
        messageLabel.setForeground(Theme.SECONDARY);

        card.add(row, BorderLayout.CENTER);
        return card;
    }

    private Coursework selectedCoursework() {
        return (Coursework) courseworkBox.getSelectedItem();
    }

    private void addTask() {
        Coursework coursework = selectedCoursework();
        if (coursework == null) {
            messageLabel.setForeground(Theme.ERROR);
            messageLabel.setText("Add coursework first.");
            return;
        }
        if (taskList.getSelectedIndex() < 0) {
            // Selection is not required to add; this branch only resets the message.
            messageLabel.setText(" ");
        }
        try {
            if (context.getStudyTaskController().add(coursework.getId(), newTaskField.getText())) {
                newTaskField.setText("");
                messageLabel.setForeground(Theme.SUCCESS);
                messageLabel.setText("Task added.");
            } else {
                messageLabel.setForeground(Theme.ERROR);
                messageLabel.setText("Save failed; changes were reverted.");
            }
            reloadTasks();
        } catch (ValidationException ex) {
            messageLabel.setForeground(Theme.ERROR);
            messageLabel.setText(ex.getMessage());
        }
    }

    private void editTask() {
        StudyTask selected = taskList.getSelectedValue();
        if (selected == null) {
            messageLabel.setForeground(Theme.ERROR);
            messageLabel.setText("Select a task first.");
            return;
        }
        Object input = javax.swing.JOptionPane.showInputDialog(this,
                "Edit task description:", "Edit study task",
                javax.swing.JOptionPane.PLAIN_MESSAGE, null, null, selected.getTitle());
        if (input == null) {
            return;
        }
        try {
            if (context.getStudyTaskController().update(selected.getId(), input.toString())) {
                messageLabel.setForeground(Theme.SUCCESS);
                messageLabel.setText("Task updated.");
            } else {
                messageLabel.setForeground(Theme.ERROR);
                messageLabel.setText("Save failed; changes were reverted.");
            }
            reloadTasks();
        } catch (ValidationException ex) {
            messageLabel.setForeground(Theme.ERROR);
            messageLabel.setText(ex.getMessage());
        }
    }

    private void toggleTask() {
        StudyTask selected = taskList.getSelectedValue();
        if (selected == null) {
            messageLabel.setForeground(Theme.ERROR);
            messageLabel.setText("Select a task first.");
            return;
        }
        context.getStudyTaskController().toggle(selected.getId());
        reloadTasks();
    }

    private void deleteTask() {
        StudyTask selected = taskList.getSelectedValue();
        if (selected == null) {
            messageLabel.setForeground(Theme.ERROR);
            messageLabel.setText("Select a task first.");
            return;
        }
        int choice = javax.swing.JOptionPane.showConfirmDialog(this,
                "Delete study task \"" + selected.getTitle() + "\"?",
                "Delete study task", javax.swing.JOptionPane.YES_NO_OPTION,
                javax.swing.JOptionPane.WARNING_MESSAGE);
        if (choice == javax.swing.JOptionPane.YES_OPTION) {
            context.getStudyTaskController().delete(selected.getId());
            reloadTasks();
        }
    }

    private void reloadTasks() {
        listModel.clear();
        Coursework coursework = selectedCoursework();
        if (coursework == null) {
            progressLabel.setText("");
            return;
        }
        int done = 0;
        int total = 0;
        for (StudyTask task : context.getStudyTaskController().listFor(coursework.getId())) {
            listModel.addElement(task);
            total++;
            if (task.isDone()) {
                done++;
            }
        }
        progressLabel.setText(done + " of " + total + " done");
    }

    @Override
    public void refresh() {
        Coursework previous = selectedCoursework();
        String previousId = previous == null ? null : previous.getId();

        populatingCombo = true;
        courseworkBox.removeAllItems();
        for (Coursework coursework : context.getCourseworkRepository().getAll()) {
            courseworkBox.addItem(coursework);
        }
        populatingCombo = false;

        if (previousId != null) {
            for (int i = 0; i < courseworkBox.getItemCount(); i++) {
                if (courseworkBox.getItemAt(i).getId().equals(previousId)) {
                    courseworkBox.setSelectedIndex(i);
                    break;
                }
            }
        }
        reloadTasks();
    }

    /** Renders a task with a tick indicator and completed styling. */
    private static final class TaskRenderer extends javax.swing.DefaultListCellRenderer {
        @Override
        public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                               boolean isSelected, boolean cellHasFocus) {
            JLabel label = (JLabel) super.getListCellRendererComponent(
                    list, value, index, isSelected, cellHasFocus);
            StudyTask task = (StudyTask) value;
            // ASCII markers are used instead of tick symbols because some Windows
            // fonts render U+2713 as a missing-glyph box.
            label.setText((task.isDone() ? "[x]  " : "[ ]  ") + task.getTitle());
            label.setFont(Theme.body());
            if (!isSelected) {
                label.setForeground(task.isDone() ? Theme.SECONDARY : Theme.TEXT);
                label.setBackground(java.awt.Color.WHITE);
            }
            label.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            return label;
        }
    }
}
