package com.campusflow.view;

import com.campusflow.controller.AppContext;
import com.campusflow.controller.DashboardController;
import com.campusflow.model.Coursework;
import com.campusflow.repository.CourseworkRepository;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.List;

/**
 * Home screen: a welcome message plus a summary of the student's workload.
 * This satisfies the brief's Home Screen requirement (page 6).
 */
public class HomePanel extends JPanel implements Refreshable {

    private final AppContext context;
    private final DashboardController dashboard;
    private final CourseworkRepository courseworks;
    private final Runnable openDashboard;

    private final JLabel titleLabel = Theme.heading("Welcome to Academic Planner Buddy");
    private final JLabel summary = new JLabel();
    private final JLabel weekValue = new JLabel();
    private final JLabel monthValue = new JLabel();
    private final JLabel overdueValue = new JLabel();
    private final JPanel focusList = new JPanel();

    public HomePanel(AppContext context, Runnable openDashboard) {
        this(context, context.getDashboardController(), context.getCourseworkRepository(), openDashboard);
    }

    public HomePanel(DashboardController dashboard, CourseworkRepository courseworks, Runnable openDashboard) {
        this(null, dashboard, courseworks, openDashboard);
    }

    private HomePanel(AppContext context,
                      DashboardController dashboard,
                      CourseworkRepository courseworks,
                      Runnable openDashboard) {
        this.context = context;
        this.dashboard = dashboard;
        this.courseworks = courseworks;
        this.openDashboard = openDashboard;

        setLayout(new BorderLayout());
        setBackground(Theme.BACKGROUND);
        setBorder(javax.swing.BorderFactory.createEmptyBorder(28, 28, 28, 28));

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel titleRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(LEFT_ALIGNMENT);
        titleRow.add(titleLabel);
        body.add(fullWidth(titleRow));

        summary.setFont(Theme.body());
        summary.setForeground(Theme.SECONDARY);
        JPanel summaryRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        summaryRow.setOpaque(false);
        summaryRow.setAlignmentX(LEFT_ALIGNMENT);
        summaryRow.add(summary);
        body.add(Box.createVerticalStrut(6));
        body.add(fullWidth(summaryRow));
        body.add(Box.createVerticalStrut(24));

        JPanel metrics = MainFrame.metricRow(metric("This week (hours)", weekValue, Theme.PRIMARY),
                metric("This month (hours)", monthValue, Theme.SECONDARY),
                metric("Overdue", overdueValue, Theme.ERROR));
        body.add(fullWidth(metrics));
        body.add(Box.createVerticalStrut(20));

        JPanel focus = Theme.card();
        focus.setLayout(new BorderLayout(0, 10));
        JLabel focusTitle = new JLabel("Up next");
        focusTitle.setFont(Theme.h2());
        focus.add(focusTitle, BorderLayout.NORTH);
        focusList.setOpaque(false);
        focusList.setLayout(new GridLayout(0, 1, 0, 6));
        focus.add(focusList, BorderLayout.CENTER);

        JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        actions.setOpaque(false);
        javax.swing.JButton open = Theme.primaryButton("Open dashboard");
        open.addActionListener(e -> openDashboard.run());
        actions.add(open);
        focus.add(actions, BorderLayout.SOUTH);

        body.add(fullWidth(focus));

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(body, BorderLayout.NORTH);
        add(MainFrame.scroll(wrapper), BorderLayout.CENTER);
    }

    /**
     * Forces a child to occupy the full width of the vertical BoxLayout.
     * Without this, BoxLayout keeps the child at its preferred width and centres
     * it, which is why a maximum width is set explicitly.
     */
    private static <T extends javax.swing.JComponent> T fullWidth(T component) {
        component.setAlignmentX(LEFT_ALIGNMENT);
        component.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        return component;
    }

    /** Builds one metric card whose value label is updated on refresh. */
    private JPanel metric(String caption, JLabel valueLabel, java.awt.Color accent) {
        JPanel card = Theme.card();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        valueLabel.setFont(Theme.metric());
        valueLabel.setForeground(accent);
        JLabel label = new JLabel(caption);
        label.setFont(Theme.caption());
        label.setForeground(Theme.SECONDARY);
        card.add(valueLabel);
        card.add(Box.createVerticalStrut(2));
        card.add(label);
        return card;
    }

    @Override
    public void refresh() {
        if (context != null && context.getSessionContext().isAuthenticated()) {
            titleLabel.setText("Welcome back, " + context.getSessionContext().getCurrentUser().getDisplayName());
        } else {
            titleLabel.setText("Welcome to Academic Planner Buddy");
        }
        summary.setText(dashboard.homeSummary());
        weekValue.setText(String.format("%.1f", dashboard.hoursThisWeek()));
        monthValue.setText(String.format("%.1f", dashboard.hoursThisMonth()));
        overdueValue.setText(String.valueOf(dashboard.overdueCount()));

        focusList.removeAll();
        List<Coursework> upcoming = dashboard.upcoming(7);
        if (upcoming.isEmpty()) {
            JLabel empty = new JLabel("Nothing due in the next seven days.");
            empty.setFont(Theme.body());
            empty.setForeground(Theme.SECONDARY);
            focusList.add(empty);
        } else {
            int shown = 0;
            for (Coursework coursework : upcoming) {
                if (shown++ >= 4) {
                    break;
                }
                JPanel row = new JPanel(new BorderLayout());
                row.setOpaque(false);
                JLabel name = new JLabel(coursework.getTitle() + "  \u00b7  " + coursework.getModuleCode());
                name.setFont(Theme.bodyBold());
                JLabel due = new JLabel(coursework.getDueDate().toString());
                due.setFont(Theme.caption());
                due.setForeground(Theme.WARNING);
                row.add(name, BorderLayout.WEST);
                row.add(due, BorderLayout.EAST);
                focusList.add(row);
            }
        }
        focusList.revalidate();
        focusList.repaint();
    }
}
