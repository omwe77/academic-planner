package com.campusflow.view;

import com.campusflow.controller.AppContext;
import com.campusflow.controller.DashboardController;
import com.campusflow.model.Coursework;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * Dashboard: live totals, overdue count, weekly and monthly workload, the recently
 * added feed from the bounded queue, and the upcoming-work table.
 *
 * <p>All values are recalculated from the repository on every refresh, which is the
 * brief's "real time data" requirement (page 5).</p>
 */
public class DashboardPanel extends JPanel implements Refreshable {

    private final DashboardController dashboard;
    private final AppContext context;
    private final Runnable openCoursework;

    private final JLabel totalValue = new JLabel();
    private final JLabel submittedValue = new JLabel();
    private final JLabel overdueValue = new JLabel();
    private final JLabel weekValue = new JLabel();
    private final JLabel monthValue = new JLabel();
    private final JLabel completionValue = new JLabel();

    private final JPanel recentList = new JPanel();
    private final UpcomingModel upcomingModel = new UpcomingModel();
    private final JTable upcomingTable = new JTable(upcomingModel);

    public DashboardPanel(AppContext context, Runnable openCoursework) {
        this.context = context;
        this.dashboard = context.getDashboardController();
        this.openCoursework = openCoursework;

        setLayout(new BorderLayout());
        setBackground(Theme.BACKGROUND);
        setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(Theme.heading("Dashboard"), BorderLayout.WEST);
        JLabel live = Theme.caption(dashboard.weekLabel() + " \u00b7 live data");
        live.setHorizontalAlignment(SwingConstants.RIGHT);
        header.add(live, BorderLayout.EAST);
        body.add(header);
        body.add(Box.createVerticalStrut(4));
        body.add(Theme.subheading("Everything on one screen: totals, workload and what is due next."));
        body.add(Box.createVerticalStrut(18));

        JPanel metrics = new JPanel(new GridLayout(2, 3, 12, 12));
        metrics.setOpaque(false);
        metrics.add(metric("Total coursework", totalValue, Theme.TEXT));
        metrics.add(metric("Submitted", submittedValue, Theme.SUCCESS));
        metrics.add(metric("Overdue", overdueValue, Theme.ERROR));
        metrics.add(metric("Hours due this week", weekValue, Theme.PRIMARY));
        metrics.add(metric("Hours due this month", monthValue, Theme.PRIMARY_DARK));
        metrics.add(metric("Completion", completionValue, Theme.SUCCESS));
        body.add(metrics);
        body.add(Box.createVerticalStrut(18));

        JPanel lower = new JPanel();
        lower.setOpaque(false);
        lower.setLayout(new BoxLayout(lower, BoxLayout.Y_AXIS));
        lower.setAlignmentX(LEFT_ALIGNMENT);
        lower.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        JPanel recentCard = Theme.card();
        recentCard.setLayout(new BorderLayout(0, 8));
        JLabel recentTitle = new JLabel("Recently added");
        recentTitle.setFont(Theme.h2());
        recentCard.add(recentTitle, BorderLayout.NORTH);
        recentList.setOpaque(false);
        recentList.setLayout(new BoxLayout(recentList, BoxLayout.Y_AXIS));
        recentCard.add(recentList, BorderLayout.CENTER);
        JLabel queueNote = Theme.caption("Newest first \u00b7 queue keeps the last 5");
        recentCard.add(queueNote, BorderLayout.SOUTH);
        recentCard.setAlignmentX(LEFT_ALIGNMENT);
        recentCard.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        lower.add(recentCard);
        lower.add(Box.createVerticalStrut(14));

        JPanel upcomingCard = Theme.card();
        upcomingCard.setLayout(new BorderLayout(0, 8));
        JLabel upcomingTitle = new JLabel("Due next 14 days");
        upcomingTitle.setFont(Theme.h2());
        upcomingCard.add(upcomingTitle, BorderLayout.NORTH);

        upcomingTable.setRowSelectionAllowed(true);
        upcomingTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        upcomingTable.setFillsViewportHeight(true);
        upcomingTable.setAutoCreateRowSorter(false);
        upcomingTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        upcomingTable.getTableHeader().setReorderingAllowed(false);
        upcomingTable.getColumnModel().getColumn(0).setPreferredWidth(140);
        upcomingTable.getColumnModel().getColumn(1).setPreferredWidth(82);
        upcomingTable.getColumnModel().getColumn(2).setPreferredWidth(92);
        JScrollPane scroll = new JScrollPane(upcomingTable);
        scroll.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(javax.swing.BorderFactory.createLineBorder(Theme.BORDER));
        upcomingCard.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        actions.setOpaque(false);
        JButton manage = Theme.secondaryButton("Manage coursework");
        manage.addActionListener(e -> this.openCoursework.run());
        actions.add(manage);
        upcomingCard.add(actions, BorderLayout.SOUTH);
        upcomingCard.setAlignmentX(LEFT_ALIGNMENT);
        upcomingCard.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        lower.add(upcomingCard);

        body.add(lower);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(body, BorderLayout.NORTH);
        add(MainFrame.scroll(wrapper), BorderLayout.CENTER);
    }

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
        totalValue.setText(String.valueOf(dashboard.totalRecords()));
        submittedValue.setText(String.valueOf(dashboard.submittedCount()));
        overdueValue.setText(String.valueOf(dashboard.overdueCount()));
        weekValue.setText(String.format("%.1f", dashboard.hoursThisWeek()));
        monthValue.setText(String.format("%.1f", dashboard.hoursThisMonth()));
        completionValue.setText(dashboard.completionPercent() + "%");

        recentList.removeAll();
        List<Coursework> recent = dashboard.recentlyAdded();
        if (recent.isEmpty()) {
            recentList.add(Theme.caption("No records yet."));
        } else {
            for (Coursework coursework : recent) {
                JPanel row = new JPanel(new BorderLayout());
                row.setOpaque(false);
                row.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 26));
                row.setAlignmentX(LEFT_ALIGNMENT);
                JLabel name = new JLabel(coursework.getTitle());
                name.setFont(Theme.bodyBold());
                JLabel module = new JLabel(coursework.getModuleCode());
                module.setFont(Theme.caption());
                module.setForeground(Theme.SECONDARY);
                row.add(name, BorderLayout.WEST);
                row.add(module, BorderLayout.EAST);
                recentList.add(row);
            }
            recentList.add(Box.createVerticalGlue());
        }
        recentList.revalidate();
        recentList.repaint();

        upcomingModel.setRows(dashboard.upcoming(14));
    }

    /** Table model for the upcoming-work table. */
    private static final class UpcomingModel extends AbstractTableModel {
        private final String[] columns = {"Title", "Module", "Due"};
        private final List<Coursework> rows = new ArrayList<>();

        void setRows(List<Coursework> newRows) {
            rows.clear();
            rows.addAll(newRows);
            fireTableDataChanged();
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
        public Object getValueAt(int rowIndex, int columnIndex) {
            Coursework c = rows.get(rowIndex);
            switch (columnIndex) {
                case 0:
                    return c.getTitle();
                case 1:
                    return c.getModuleCode();
                case 2:
                    return c.getDueDate() == null ? "" : c.getDueDate().toString();
                default:
                    return "";
            }
        }
    }
}
