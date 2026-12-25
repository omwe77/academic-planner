package com.academicplanner.view.charts;

import com.academicplanner.view.Theme;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Interactive 2D Horizontal Stacked Bar Chart rendered with {@link Graphics2D}.
 * Shows Submitted (teal), In Progress (blue), and Not Started (amber) coursework
 * per module/category with hover tooltips and click-to-filter support.
 */
public class StackedBarChartPanel extends JPanel {

    public static final class Row {
        public final String label;
        public final int submitted;
        public final int inProgress;
        public final int notStarted;

        public Row(String label, int submitted, int inProgress, int notStarted) {
            this.label = label;
            this.submitted = submitted;
            this.inProgress = inProgress;
            this.notStarted = notStarted;
        }

        public int total() {
            return submitted + inProgress + notStarted;
        }
    }

    private List<Row> rows = new ArrayList<>();
    private final List<Rectangle> rowBounds = new ArrayList<>();
    private int hoveredRow = -1;
    private Consumer<String> onRowClick;

    public StackedBarChartPanel() {
        setOpaque(false);
        setPreferredSize(new Dimension(420, 210));
        setToolTipText("");

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int hit = hitTest(e.getPoint());
                if (hit != hoveredRow) {
                    hoveredRow = hit;
                    setCursor(Cursor.getPredefinedCursor(hit >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hoveredRow != -1) {
                    hoveredRow = -1;
                    setCursor(Cursor.getDefaultCursor());
                    repaint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                int hit = hitTest(e.getPoint());
                if (hit >= 0 && onRowClick != null) {
                    onRowClick.accept(rows.get(hit).label);
                }
            }
        };
        addMouseMotionListener(mouse);
        addMouseListener(mouse);
    }

    public void setRows(List<Row> rows) {
        this.rows = rows == null ? new ArrayList<>() : new ArrayList<>(rows);
        this.hoveredRow = -1;
        repaint();
    }

    public void setOnRowClick(Consumer<String> onRowClick) {
        this.onRowClick = onRowClick;
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int hit = hitTest(event.getPoint());
        if (hit < 0) {
            return null;
        }
        Row r = rows.get(hit);
        return r.label + " — Submitted: " + r.submitted
                + ", In Progress: " + r.inProgress
                + ", Not Started: " + r.notStarted + " (click to view)";
    }

    private int hitTest(Point p) {
        for (int i = 0; i < rowBounds.size(); i++) {
            if (rowBounds.get(i).contains(p)) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        rowBounds.clear();
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // Legend
            drawLegendItem(g2, 8, 6, Theme.SUCCESS, "Submitted");
            drawLegendItem(g2, 92, 6, Theme.PRIMARY, "In progress");
            drawLegendItem(g2, 184, 6, Theme.WARNING, "Not started");

            if (rows.isEmpty()) {
                g2.setFont(Theme.body());
                g2.setColor(Theme.MUTED);
                g2.drawString("No modules with coursework yet.", 8, getHeight() / 2);
                return;
            }

            int labelW = 78;
            int countW = 46;
            int barX = labelW + 10;
            int barMaxW = Math.max(80, getWidth() - barX - countW - 10);
            int top = 30;
            int rowH = Math.min(34, Math.max(24, (getHeight() - top - 8) / Math.max(1, rows.size())));

            for (int i = 0; i < rows.size(); i++) {
                Row r = rows.get(i);
                int y = top + i * rowH;
                rowBounds.add(new Rectangle(4, y, getWidth() - 8, rowH - 4));

                if (i == hoveredRow) {
                    g2.setColor(Theme.SURFACE_SUBTLE);
                    g2.fillRoundRect(4, y, getWidth() - 8, rowH - 4, 4, 4);
                }

                g2.setFont(Theme.mono());
                g2.setColor(Theme.TEXT);
                g2.drawString(r.label, 8, y + rowH / 2 + 2);

                int barY = y + (rowH - 16) / 2;
                g2.setColor(Theme.SURFACE_SUBTLE);
                g2.fillRoundRect(barX, barY, barMaxW, 14, 4, 4);

                int total = r.total();
                if (total > 0) {
                    int x = barX;
                    int wSub = (int) Math.round(barMaxW * (r.submitted / (double) total));
                    int wProg = (int) Math.round(barMaxW * (r.inProgress / (double) total));
                    int wNot = Math.max(0, barMaxW - wSub - wProg);
                    if (r.notStarted == 0) {
                        wNot = 0;
                    }
                    x = drawSegment(g2, x, barY, wSub, 14, Theme.SUCCESS);
                    x = drawSegment(g2, x, barY, wProg, 14, Theme.PRIMARY);
                    drawSegment(g2, x, barY, wNot, 14, Theme.WARNING);
                }

                g2.setFont(Theme.caption());
                g2.setColor(Theme.SECONDARY);
                String summary = r.submitted + "/" + total;
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(summary, barX + barMaxW + 8, y + rowH / 2 + fm.getAscent() / 2 - 2);
            }
        } finally {
            g2.dispose();
        }
    }

    private static int drawSegment(Graphics2D g2, int x, int y, int w, int h, Color color) {
        if (w <= 0) {
            return x;
        }
        g2.setColor(color);
        g2.fillRect(x, y, w, h);
        return x + w;
    }

    private static void drawLegendItem(Graphics2D g2, int x, int y, Color color, String text) {
        g2.setColor(color);
        g2.fillRoundRect(x, y, 10, 10, 2, 2);
        g2.setFont(Theme.caption());
        g2.setColor(Theme.SECONDARY);
        g2.drawString(text, x + 14, y + 9);
    }
}
