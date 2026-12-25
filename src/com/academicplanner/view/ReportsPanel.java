package com.academicplanner.view;

import com.academicplanner.controller.AppContext;
import com.academicplanner.controller.DashboardController;
import com.academicplanner.model.Coursework;
import com.academicplanner.model.Module;
import com.academicplanner.model.Status;
import com.academicplanner.util.CsvUtils;
import com.academicplanner.util.DateUtils;
import com.academicplanner.view.charts.BarChartPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Academic progress and module summary screen with CSV report export.
 */
public class ReportsPanel extends JPanel implements Refreshable {

    private final AppContext context;
    private final ModuleSummaryModel model = new ModuleSummaryModel();
    private final JTable table = new JTable(model);
    private final JLabel titleLabel = Theme.heading("Reports");
    private final JLabel subtitleLabel = Theme.subheading("Module workload, completion breakdown, and CSV export.");
    private final JLabel summaryLabel = new JLabel();
    private final BarChartPanel hoursChart = new BarChartPanel();
    private final BarChartPanel completionChart = new BarChartPanel();

    public ReportsPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        titleLabel.setAlignmentX(LEFT_ALIGNMENT);
        subtitleLabel.setAlignmentX(LEFT_ALIGNMENT);
        header.add(titleLabel);
        header.add(Box.createVerticalStrut(4));
        header.add(subtitleLabel);
        add(header, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setRowHeight(28);
        table.setShowVerticalLines(false);
        table.getTableHeader().setReorderingAllowed(false);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));

        JPanel chartsRow = new JPanel(new GridLayout(1, 2, 14, 0));
        chartsRow.setOpaque(false);
        chartsRow.setPreferredSize(new Dimension(0, 230));

        JPanel hoursCard = Theme.card();
        hoursCard.setLayout(new BorderLayout(0, 6));
        JLabel hoursTitle = new JLabel("Remaining Workload Hours by Module");
        hoursTitle.setFont(Theme.h2());
        hoursCard.add(hoursTitle, BorderLayout.NORTH);
        hoursCard.add(hoursChart, BorderLayout.CENTER);

        JPanel compCard = Theme.card();
        compCard.setLayout(new BorderLayout(0, 6));
        JLabel compTitle = new JLabel("Coursework Completion by Module");
        compTitle.setFont(Theme.h2());
        compCard.add(compTitle, BorderLayout.NORTH);
        compCard.add(completionChart, BorderLayout.CENTER);

        chartsRow.add(hoursCard);
        chartsRow.add(compCard);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(chartsRow, BorderLayout.NORTH);
        center.add(scroll, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        JPanel footer = Theme.card();
        footer.setLayout(new BorderLayout(12, 0));
        summaryLabel.setFont(Theme.bodyBold());
        footer.add(summaryLabel, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton exportBtn = Theme.primaryButton("Export CSV report");
        exportBtn.addActionListener(e -> exportCsv());
        actions.add(exportBtn);
        footer.add(actions, BorderLayout.EAST);

        add(footer, BorderLayout.SOUTH);
    }

    private void exportCsv() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Academic Planner Summary");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files (*.csv)", "csv"));
        chooser.setSelectedFile(new File("academic-planner-report.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path target = chooser.getSelectedFile().toPath();
        if (!target.getFileName().toString().toLowerCase().endsWith(".csv")) {
            target = target.resolveSibling(target.getFileName() + ".csv");
        }
        try {
            writeReportCsv(target);
            JOptionPane.showMessageDialog(this,
                    "Report exported to:\n" + target.toAbsolutePath(),
                    "Academic Planner", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "Could not export report: " + ex.getMessage(),
                    "Export failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Writes the current coursework summary to a CSV file. */
    public void writeReportCsv(Path target) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            writer.write(CsvUtils.join("Title", "Module", "DueDate", "EstimatedHours", "Priority", "Status"));
            writer.newLine();
            for (Coursework c : context.getCourseworkRepository().getAll()) {
                Status status = context.getCourseworkController().effectiveStatus(c);
                writer.write(CsvUtils.join(
                        c.getTitle(),
                        c.getModuleCode(),
                        DateUtils.format(c.getDueDate()),
                        String.valueOf(c.getEstimatedHours()),
                        c.getPriority().getLabel(),
                        status.getLabel()));
                writer.newLine();
            }
        }
    }

    @Override
    public void refresh() {
        boolean isStudent = context.getSessionContext().isStudent();
        titleLabel.setText(isStudent ? "My Progress" : "Reports");
        subtitleLabel.setText(isStudent
                ? "Personal module completion, remaining study hours, and CSV export."
                : "Module workload summary, completion rates, and CSV export.");

        DashboardController dash = context.getDashboardController();
        List<SummaryRow> rows = new ArrayList<>();
        for (Module m : context.getModuleRepository().getAll()) {
            int total = 0;
            int submitted = 0;
            double remainingHours = 0;
            for (Coursework c : context.getCourseworkRepository().getAll()) {
                if (m.getCode().equalsIgnoreCase(c.getModuleCode())) {
                    total++;
                    Status st = context.getCourseworkController().effectiveStatus(c);
                    if (st == Status.SUBMITTED) {
                        submitted++;
                    } else {
                        remainingHours += c.getEstimatedHours();
                    }
                }
            }
            int pct = total == 0 ? 0 : (int) Math.round(submitted * 100.0 / total);
            rows.add(new SummaryRow(m.getCode(), m.getName(), total, submitted, remainingHours, pct));
        }
        model.setRows(rows);

        List<BarChartPanel.Category> hoursCats = new ArrayList<>();
        List<BarChartPanel.Category> compCats = new ArrayList<>();
        for (SummaryRow r : rows) {
            hoursCats.add(new BarChartPanel.Category(r.code, r.remainingHours, 0, "hrs"));
            compCats.add(new BarChartPanel.Category(r.code, r.total, r.submitted, "items"));
        }
        hoursChart.setSingleSeriesData("Remaining hours", Theme.PRIMARY, hoursCats);
        completionChart.setGroupedData("Total", Theme.BORDER_STRONG, "Submitted", Theme.SUCCESS, compCats);

        summaryLabel.setText("Overall completion: " + dash.completionPercent() + "%  |  "
                + "Study tasks: " + dash.studyTaskCompletionSummary() + "  |  "
                + "Upcoming exams: " + dash.upcomingExamCount());
    }

    private static final class SummaryRow {
        final String code;
        final String name;
        final int total;
        final int submitted;
        final double remainingHours;
        final int completionPct;

        SummaryRow(String code, String name, int total, int submitted, double remainingHours, int completionPct) {
            this.code = code;
            this.name = name;
            this.total = total;
            this.submitted = submitted;
            this.remainingHours = remainingHours;
            this.completionPct = completionPct;
        }
    }

    private static final class ModuleSummaryModel extends AbstractTableModel {
        private static final String[] COLS = {"Module", "Name", "Coursework", "Submitted", "Remaining Hours", "Completion"};
        private List<SummaryRow> rows = new ArrayList<>();

        void setRows(List<SummaryRow> rows) {
            this.rows = new ArrayList<>(rows);
            fireTableDataChanged();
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
            SummaryRow r = rows.get(rowIndex);
            switch (columnIndex) {
                case 0: return r.code;
                case 1: return r.name;
                case 2: return r.total;
                case 3: return r.submitted;
                case 4: return String.format("%.1f", r.remainingHours);
                case 5: return r.completionPct + "%";
                default: return "";
            }
        }
    }
}
