package com.academicplanner.view;

import com.academicplanner.controller.AppContext;
import com.academicplanner.controller.DashboardController;
import com.academicplanner.model.Coursework;
import com.academicplanner.model.ExamSchedule;
import com.academicplanner.model.Module;
import com.academicplanner.model.Status;
import com.academicplanner.view.charts.BarChartPanel;
import com.academicplanner.view.charts.DoughnutChartPanel;
import com.academicplanner.view.charts.StackedBarChartPanel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;

/**
 * Interactive role-aware Dashboard with clickable KPI cards, Graphics2D 2D charts,
 * bounded recent-item queue feed, and filterable upcoming deadlines.
 */
public class DashboardPanel extends JPanel implements Refreshable {

    private final DashboardController dashboard;
    private final AppContext context;
    private final Consumer<String> navigateScreen;
    private final Consumer<String> navigateCourseworkSearch;

    private final JLabel headingLabel = Theme.heading("Dashboard");
    private final JLabel subtitleLabel = Theme.subheading("Live overview across modules, coursework, and exams.");
    private final JLabel totalValue = new JLabel();
    private final JLabel submittedValue = new JLabel();
    private final JLabel overdueValue = new JLabel();
    private final JLabel extraValue = new JLabel();
    private final JLabel weekValue = new JLabel();
    private final JLabel monthValue = new JLabel();
    private final JLabel completionValue = new JLabel();
    private final JLabel roleStatCaption = new JLabel("Modules / Sessions");
    private final JLabel roleStatValue = new JLabel();

    private final CardLayout leftChartCards = new CardLayout();
    private final JPanel leftChartBody = new JPanel(leftChartCards);
    private final JLabel leftChartTitle = new JLabel("Coursework Progress by Module");
    private final JLabel leftChartSubtitle = Theme.caption("Click a module bar to filter upcoming deadlines");
    private final StackedBarChartPanel stackedChart = new StackedBarChartPanel();
    private final DoughnutChartPanel doughnutChart = new DoughnutChartPanel();

    private final JLabel rightChartTitle = new JLabel("Upcoming Assessments");
    private final JLabel rightChartSubtitle = Theme.caption("Coursework deadlines vs. scheduled examinations");
    private final JComboBox<String> periodBox = new JComboBox<>(new String[]{"Next 4 Weeks", "Next 8 Weeks"});
    private final BarChartPanel barChart = new BarChartPanel();

    private final JPanel recentList = new JPanel();
    private final JButton prevRecentButton = Theme.secondaryButton("< Prev");
    private final JButton nextRecentButton = Theme.secondaryButton("Next >");
    private final JLabel recentPositionLabel = Theme.caption("0 / 0");
    private List<Coursework> recentItems = new ArrayList<>();
    private int recentIndex;
    private final UpcomingModel upcomingModel = new UpcomingModel();
    private final JTable upcomingTable = new JTable(upcomingModel);
    private final JLabel upcomingFilterLabel = Theme.caption("Showing next 14 days");
    private final JButton clearFilterButton = Theme.secondaryButton("Clear filter");

    private String activeModuleFilter;
    private String activeStatusFilter;

    public DashboardPanel(AppContext context,
                          Consumer<String> navigateScreen,
                          Consumer<String> navigateCourseworkSearch) {
        this.context = context;
        this.dashboard = context.getDashboardController();
        this.navigateScreen = navigateScreen;
        this.navigateCourseworkSearch = navigateCourseworkSearch;

        setLayout(new BorderLayout());
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setAlignmentX(LEFT_ALIGNMENT);
        header.add(headingLabel, BorderLayout.WEST);
        JLabel live = Theme.caption(dashboard.weekLabel());
        live.setHorizontalAlignment(SwingConstants.RIGHT);
        header.add(live, BorderLayout.EAST);
        body.add(header);
        body.add(Box.createVerticalStrut(2));
        subtitleLabel.setAlignmentX(LEFT_ALIGNMENT);
        body.add(subtitleLabel);
        body.add(Box.createVerticalStrut(8));

        JPanel metrics = new JPanel(new GridLayout(2, 4, 10, 6));
        metrics.setOpaque(false);
        metrics.setAlignmentX(LEFT_ALIGNMENT);
        metrics.add(clickableMetric(new JLabel("Total coursework"), totalValue, Theme.TEXT,
                () -> navigateScreen.accept(MainFrame.COURSEWORK)));
        metrics.add(clickableMetric(new JLabel("Submitted"), submittedValue, Theme.SUCCESS,
                () -> navigateScreen.accept(MainFrame.COURSEWORK)));
        metrics.add(clickableMetric(new JLabel("Overdue"), overdueValue, Theme.ERROR,
                () -> navigateScreen.accept(MainFrame.COURSEWORK)));
        metrics.add(clickableMetric(new JLabel("Upcoming exams"), extraValue, Theme.PURPLE,
                () -> navigateScreen.accept(MainFrame.EXAMS)));
        metrics.add(clickableMetric(new JLabel("Hours due this week"), weekValue, Theme.PRIMARY,
                () -> navigateScreen.accept(MainFrame.COURSEWORK)));
        metrics.add(clickableMetric(new JLabel("Hours due this month"), monthValue, Theme.PRIMARY_DARK,
                () -> navigateScreen.accept(MainFrame.COURSEWORK)));
        metrics.add(clickableMetric(new JLabel("Completion"), completionValue, Theme.SUCCESS,
                () -> navigateScreen.accept(MainFrame.REPORTS)));
        metrics.add(clickableMetric(roleStatCaption, roleStatValue, Theme.SECONDARY, () -> {
            if (context.getSessionContext().isStudent()) {
                navigateScreen.accept(MainFrame.STUDY_TASKS);
            } else {
                navigateScreen.accept(MainFrame.MODULES);
            }
        }));
        body.add(metrics);
        body.add(Box.createVerticalStrut(8));

        body.add(buildChartsRow());
        body.add(Box.createVerticalStrut(8));
        body.add(buildLowerRow());

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(body, BorderLayout.NORTH);
        add(MainFrame.scroll(wrapper), BorderLayout.CENTER);
    }

    private JPanel buildChartsRow() {
        JPanel row = new JPanel(new GridLayout(1, 2, 14, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);

        // Left chart card (Stacked bar for Admin, Doughnut for Student)
        JPanel leftCard = Theme.card();
        leftCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        leftCard.setLayout(new BorderLayout(0, 6));
        JPanel leftHead = new JPanel();
        leftHead.setOpaque(false);
        leftHead.setLayout(new BoxLayout(leftHead, BoxLayout.Y_AXIS));
        leftChartTitle.setFont(Theme.h2());
        leftHead.add(leftChartTitle);
        leftHead.add(leftChartSubtitle);
        leftCard.add(leftHead, BorderLayout.NORTH);

        stackedChart.setOnRowClick(moduleCode -> {
            activeStatusFilter = null;
            activeModuleFilter = moduleCode.equals(activeModuleFilter) ? null : moduleCode;
            refreshUpcomingTable();
        });
        doughnutChart.setOnSliceClick(statusLabel -> {
            activeModuleFilter = null;
            activeStatusFilter = statusLabel.equals(activeStatusFilter) ? null : statusLabel;
            refreshUpcomingTable();
        });
        stackedChart.setPreferredSize(new Dimension(380, 138));
        doughnutChart.setPreferredSize(new Dimension(340, 138));
        leftChartBody.setOpaque(false);
        leftChartBody.add(stackedChart, "ADMIN");
        leftChartBody.add(doughnutChart, "STUDENT");
        leftCard.add(leftChartBody, BorderLayout.CENTER);

        // Right chart card (Grouped assessments timeline / Module workload bar chart)
        JPanel rightCard = Theme.card();
        rightCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        rightCard.setLayout(new BorderLayout(0, 6));
        JPanel rightHead = new JPanel(new BorderLayout(8, 0));
        rightHead.setOpaque(false);
        JPanel rightTitles = new JPanel();
        rightTitles.setOpaque(false);
        rightTitles.setLayout(new BoxLayout(rightTitles, BoxLayout.Y_AXIS));
        rightChartTitle.setFont(Theme.h2());
        rightTitles.add(rightChartTitle);
        rightTitles.add(rightChartSubtitle);
        rightHead.add(rightTitles, BorderLayout.WEST);

        periodBox.addActionListener(e -> refreshCharts());
        rightHead.add(periodBox, BorderLayout.EAST);
        rightCard.add(rightHead, BorderLayout.NORTH);

        barChart.setPreferredSize(new Dimension(380, 138));
        barChart.setOnBarClick(key -> {
            if (context.getSessionContext().isStudent() && key != null) {
                navigateCourseworkSearch.accept(key);
            }
        });
        rightCard.add(barChart, BorderLayout.CENTER);

        row.add(leftCard);
        row.add(rightCard);
        return row;
    }

    private JPanel buildLowerRow() {
        JPanel lower = new JPanel(new GridLayout(1, 2, 14, 0));
        lower.setOpaque(false);
        lower.setAlignmentX(LEFT_ALIGNMENT);

        JPanel recentCard = Theme.card();
        recentCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        recentCard.setLayout(new BorderLayout(0, 6));
        JPanel recentHead = new JPanel(new BorderLayout(8, 0));
        recentHead.setOpaque(false);
        JLabel recentTitle = new JLabel("Recently added");
        recentTitle.setFont(Theme.h2());
        recentHead.add(recentTitle, BorderLayout.WEST);
        recentHead.add(recentPositionLabel, BorderLayout.EAST);
        recentCard.add(recentHead, BorderLayout.NORTH);

        recentList.setOpaque(false);
        recentList.setLayout(new BorderLayout());
        recentCard.add(recentList, BorderLayout.CENTER);

        JPanel recentFooter = new JPanel(new BorderLayout(8, 0));
        recentFooter.setOpaque(false);
        JLabel queueNote = Theme.caption("Newest first · FIFO queue (capacity 5)");
        recentFooter.add(queueNote, BorderLayout.WEST);
        JPanel navControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        navControls.setOpaque(false);
        prevRecentButton.addActionListener(e -> {
            if (recentIndex > 0) {
                recentIndex--;
                renderRecentCarousel();
            }
        });
        nextRecentButton.addActionListener(e -> {
            if (recentIndex < recentItems.size() - 1) {
                recentIndex++;
                renderRecentCarousel();
            }
        });
        navControls.add(prevRecentButton);
        navControls.add(nextRecentButton);
        recentFooter.add(navControls, BorderLayout.EAST);
        recentCard.add(recentFooter, BorderLayout.SOUTH);

        JPanel upcomingCard = Theme.card();
        upcomingCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        upcomingCard.setLayout(new BorderLayout(0, 6));
        JPanel upHead = new JPanel(new BorderLayout(8, 0));
        upHead.setOpaque(false);
        JLabel upcomingTitle = new JLabel("Due next 14 days");
        upcomingTitle.setFont(Theme.h2());
        upHead.add(upcomingTitle, BorderLayout.WEST);
        upHead.add(upcomingFilterLabel, BorderLayout.EAST);
        upcomingCard.add(upHead, BorderLayout.NORTH);

        upcomingTable.setRowSelectionAllowed(true);
        upcomingTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        upcomingTable.setFillsViewportHeight(true);
        upcomingTable.setAutoCreateRowSorter(false);
        upcomingTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        upcomingTable.getTableHeader().setReorderingAllowed(false);
        upcomingTable.setPreferredScrollableViewportSize(new Dimension(380, 82));
        JScrollPane scroll = new JScrollPane(upcomingTable);
        scroll.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        upcomingCard.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        JButton manage = Theme.secondaryButton("Manage coursework");
        manage.addActionListener(e -> navigateScreen.accept(MainFrame.COURSEWORK));
        clearFilterButton.setVisible(false);
        clearFilterButton.addActionListener(e -> {
            activeModuleFilter = null;
            activeStatusFilter = null;
            refreshUpcomingTable();
        });
        actions.add(manage);
        actions.add(clearFilterButton);
        upcomingCard.add(actions, BorderLayout.SOUTH);

        lower.add(recentCard);
        lower.add(upcomingCard);
        return lower;
    }

    private JPanel clickableMetric(JLabel captionLabel, JLabel valueLabel, Color accent, Runnable onClick) {
        JPanel card = Theme.card();
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(7, 14, 7, 14)));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        valueLabel.setFont(Theme.metric());
        valueLabel.setForeground(accent);
        captionLabel.setFont(Theme.caption());
        captionLabel.setForeground(Theme.SECONDARY);
        card.add(valueLabel);
        card.add(Box.createVerticalStrut(2));
        card.add(captionLabel);

        card.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                card.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Theme.PRIMARY),
                        BorderFactory.createEmptyBorder(7, 14, 7, 14)));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                card.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Theme.BORDER),
                        BorderFactory.createEmptyBorder(7, 14, 7, 14)));
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                onClick.run();
            }
        });
        return card;
    }

    /** Resets chart filters when switching user sessions. */
    public void clearFilters() {
        activeModuleFilter = null;
        activeStatusFilter = null;
        recentIndex = 0;
    }

    @Override
    public void refresh() {
        boolean isStudent = context.getSessionContext().isStudent();
        if (context.getSessionContext().isAuthenticated()) {
            String name = context.getSessionContext().getCurrentUser().getDisplayName();
            headingLabel.setText(isStudent ? "Student Dashboard" : "Teacher / Admin Dashboard");
            subtitleLabel.setText(isStudent
                    ? "Personal academic overview for " + name + ". Click any card or chart slice to explore."
                    : "Academic overview across modules, schedules, coursework, and exams.");
        }
        totalValue.setText(String.valueOf(dashboard.totalRecords()));
        submittedValue.setText(String.valueOf(dashboard.submittedCount()));
        overdueValue.setText(String.valueOf(dashboard.overdueCount()));
        extraValue.setText(String.valueOf(dashboard.upcomingExamCount()));
        weekValue.setText(String.format("%.1f", dashboard.hoursThisWeek()));
        monthValue.setText(String.format("%.1f", dashboard.hoursThisMonth()));
        completionValue.setText(dashboard.completionPercent() + "%");
        if (isStudent) {
            roleStatCaption.setText("Study tasks done");
            roleStatValue.setText(dashboard.studyTaskCompletionSummary());
        } else {
            roleStatCaption.setText("Modules / Sessions");
            roleStatValue.setText(dashboard.moduleCount() + " / " + dashboard.timetableCount());
        }

        refreshCharts();
        refreshRecentFeed();
        refreshUpcomingTable();
    }

    private void refreshCharts() {
        boolean isStudent = context.getSessionContext().isStudent();
        leftChartCards.show(leftChartBody, isStudent ? "STUDENT" : "ADMIN");
        periodBox.setVisible(!isStudent);

        if (isStudent) {
            leftChartTitle.setText("My Coursework Status");
            leftChartSubtitle.setText("Click a slice to filter deadlines below");
            int submitted = 0;
            int inProg = 0;
            int notStarted = 0;
            int overdue = 0;
            LocalDate today = LocalDate.now();
            for (Coursework c : context.getCourseworkRepository().getAll()) {
                Status st = context.getCourseworkController().effectiveStatus(c);
                if (st == Status.SUBMITTED) {
                    submitted++;
                } else if (c.getDueDate() != null && c.getDueDate().isBefore(today)) {
                    overdue++;
                } else if (st == Status.IN_PROGRESS) {
                    inProg++;
                } else {
                    notStarted++;
                }
            }
            List<DoughnutChartPanel.Slice> slices = new ArrayList<>();
            slices.add(new DoughnutChartPanel.Slice("Submitted", submitted, Theme.SUCCESS));
            slices.add(new DoughnutChartPanel.Slice("In Progress", inProg, Theme.PRIMARY));
            slices.add(new DoughnutChartPanel.Slice("Not Started", notStarted, Theme.WARNING));
            slices.add(new DoughnutChartPanel.Slice("Overdue", overdue, Theme.ERROR));
            doughnutChart.setData(slices, "Assignments");

            rightChartTitle.setText("Remaining Hours by Module");
            rightChartSubtitle.setText("Click a module bar to search its coursework");
            List<BarChartPanel.Category> moduleHours = new ArrayList<>();
            for (Module m : context.getModuleRepository().getAll()) {
                double hrs = 0;
                for (Coursework c : context.getCourseworkRepository().getAll()) {
                    if (m.getCode().equalsIgnoreCase(c.getModuleCode())
                            && context.getCourseworkController().effectiveStatus(c) != Status.SUBMITTED) {
                        hrs += c.getEstimatedHours();
                    }
                }
                moduleHours.add(new BarChartPanel.Category(m.getCode(), hrs, 0, "hrs"));
            }
            barChart.setSingleSeriesData("Remaining hours", Theme.PRIMARY, moduleHours);
        } else {
            leftChartTitle.setText("Coursework Progress by Module");
            leftChartSubtitle.setText("Click a module bar to filter upcoming deadlines");
            List<StackedBarChartPanel.Row> rows = new ArrayList<>();
            for (Module m : context.getModuleRepository().getAll()) {
                int sub = 0;
                int prog = 0;
                int not = 0;
                for (Coursework c : context.getCourseworkRepository().getAll()) {
                    if (m.getCode().equalsIgnoreCase(c.getModuleCode())) {
                        if (c.getStatus() == Status.SUBMITTED) {
                            sub++;
                        } else if (c.getStatus() == Status.IN_PROGRESS) {
                            prog++;
                        } else {
                            not++;
                        }
                    }
                }
                if (sub + prog + not > 0) {
                    rows.add(new StackedBarChartPanel.Row(m.getCode(), sub, prog, not));
                }
            }
            stackedChart.setRows(rows);

            rightChartTitle.setText("Upcoming Assessments");
            rightChartSubtitle.setText("Coursework deadlines vs. scheduled examinations");
            int weeks = periodBox.getSelectedIndex() == 1 ? 8 : 4;
            LocalDate today = LocalDate.now();
            List<BarChartPanel.Category> timeline = new ArrayList<>();
            for (int w = 0; w < weeks; w++) {
                LocalDate start = today.plusDays(w * 7L);
                LocalDate end = start.plusDays(6);
                int cwCount = 0;
                for (Coursework c : context.getCourseworkRepository().getAll()) {
                    if (c.getDueDate() != null && !c.getDueDate().isBefore(start)
                            && !c.getDueDate().isAfter(end) && c.getStatus() != Status.SUBMITTED) {
                        cwCount++;
                    }
                }
                int exCount = 0;
                for (ExamSchedule e : context.getExamScheduleRepository().getAll()) {
                    if (e.getExamDate() != null && !e.getExamDate().isBefore(start)
                            && !e.getExamDate().isAfter(end)) {
                        exCount++;
                    }
                }
                timeline.add(new BarChartPanel.Category("Wk " + (w + 1), cwCount, exCount, "items"));
            }
            barChart.setGroupedData("Coursework", Theme.PRIMARY, "Exams", Theme.PURPLE, timeline);
        }
    }

    private void refreshRecentFeed() {
        recentItems = new ArrayList<>(dashboard.recentlyAdded());
        if (recentItems.isEmpty()) {
            recentIndex = 0;
        } else if (recentIndex >= recentItems.size()) {
            recentIndex = recentItems.size() - 1;
        } else if (recentIndex < 0) {
            recentIndex = 0;
        }
        renderRecentCarousel();
    }

    private void renderRecentCarousel() {
        recentList.removeAll();
        if (recentItems.isEmpty()) {
            recentPositionLabel.setText("0 / 0");
            prevRecentButton.setEnabled(false);
            nextRecentButton.setEnabled(false);
            JLabel empty = Theme.caption("No records yet.");
            empty.setBorder(BorderFactory.createEmptyBorder(18, 0, 18, 0));
            recentList.add(empty, BorderLayout.CENTER);
        } else {
            Coursework cw = recentItems.get(recentIndex);
            recentPositionLabel.setText((recentIndex + 1) + " / " + recentItems.size());
            prevRecentButton.setEnabled(recentIndex > 0);
            nextRecentButton.setEnabled(recentIndex < recentItems.size() - 1);

            JPanel slide = new JPanel();
            slide.setBackground(Theme.SURFACE_SUBTLE);
            slide.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Theme.BORDER),
                    BorderFactory.createEmptyBorder(8, 12, 8, 12)));
            slide.setLayout(new BoxLayout(slide, BoxLayout.Y_AXIS));

            JPanel topRow = new JPanel(new BorderLayout(8, 0));
            topRow.setOpaque(false);
            topRow.setAlignmentX(LEFT_ALIGNMENT);
            JLabel titleLbl = new JLabel(cw.getTitle());
            titleLbl.setFont(Theme.bodyBold());
            titleLbl.setForeground(Theme.TEXT);
            JLabel modBadge = Theme.badge(cw.getModuleCode(), Theme.PRIMARY_CONTAINER,
                    Theme.PRIMARY_DARK, Theme.BORDER);
            topRow.add(titleLbl, BorderLayout.CENTER);
            topRow.add(modBadge, BorderLayout.EAST);
            slide.add(topRow);
            slide.add(Box.createVerticalStrut(6));

            String dueText = cw.getDueDate() == null ? "No due date"
                    : com.academicplanner.util.DateUtils.format(cw.getDueDate());
            JLabel metaLbl = Theme.caption("Due: " + dueText + "  ·  Priority: " + cw.getPriority().getLabel());
            metaLbl.setAlignmentX(LEFT_ALIGNMENT);
            slide.add(metaLbl);
            slide.add(Box.createVerticalStrut(4));

            Status st = context.getCourseworkController().effectiveStatus(cw);
            JLabel statusLbl = Theme.caption("Status: " + st.getLabel()
                    + "  ·  Est. " + String.format("%.1f hrs", cw.getEstimatedHours()));
            statusLbl.setAlignmentX(LEFT_ALIGNMENT);
            slide.add(statusLbl);

            recentList.add(slide, BorderLayout.CENTER);
        }
        recentList.revalidate();
        recentList.repaint();
    }

    private void refreshUpcomingTable() {
        List<Coursework> rows;
        if (activeStatusFilter != null) {
            rows = new ArrayList<>();
            LocalDate today = LocalDate.now();
            for (Coursework c : context.getCourseworkRepository().getAll()) {
                Status st = context.getCourseworkController().effectiveStatus(c);
                boolean overdue = st != Status.SUBMITTED && c.getDueDate() != null && c.getDueDate().isBefore(today);
                if (("Submitted".equals(activeStatusFilter) && st == Status.SUBMITTED)
                        || ("Overdue".equals(activeStatusFilter) && overdue)
                        || ("In Progress".equals(activeStatusFilter) && !overdue && st == Status.IN_PROGRESS)
                        || ("Not Started".equals(activeStatusFilter) && !overdue && st == Status.NOT_STARTED)) {
                    rows.add(c);
                }
            }
            upcomingFilterLabel.setText("Filtered: " + activeStatusFilter);
            clearFilterButton.setVisible(true);
        } else if (activeModuleFilter != null) {
            rows = new ArrayList<>();
            for (Coursework c : dashboard.upcoming(30)) {
                if (activeModuleFilter.equalsIgnoreCase(c.getModuleCode())) {
                    rows.add(c);
                }
            }
            upcomingFilterLabel.setText("Filtered: " + activeModuleFilter + " (30d)");
            clearFilterButton.setVisible(true);
        } else {
            rows = dashboard.upcoming(14);
            upcomingFilterLabel.setText("Next 14 days");
            clearFilterButton.setVisible(false);
        }
        upcomingModel.setRows(rows);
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
