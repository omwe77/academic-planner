package com.academicplanner.view.charts;

import com.academicplanner.view.Theme;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Interactive 2D Swing Doughnut Chart rendered with {@link Graphics2D}.
 * Supports hover slice highlighting, tooltips, legend display, and click-to-filter.
 */
public class DoughnutChartPanel extends JPanel {

    public static final class Slice {
        public final String label;
        public final int value;
        public final Color color;

        public Slice(String label, int value, Color color) {
            this.label = label;
            this.value = value;
            this.color = color;
        }
    }

    private List<Slice> slices = new ArrayList<>();
    private String centerCaption = "Total";
    private int hoveredIndex = -1;
    private Consumer<String> onSliceClick;

    public DoughnutChartPanel() {
        setOpaque(false);
        setPreferredSize(new Dimension(340, 210));
        setToolTipText("");

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int hit = hitTest(e.getPoint());
                if (hit != hoveredIndex) {
                    hoveredIndex = hit;
                    setCursor(Cursor.getPredefinedCursor(hit >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hoveredIndex != -1) {
                    hoveredIndex = -1;
                    setCursor(Cursor.getDefaultCursor());
                    repaint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                int hit = hitTest(e.getPoint());
                if (hit >= 0 && onSliceClick != null) {
                    onSliceClick.accept(slices.get(hit).label);
                }
            }
        };
        addMouseMotionListener(mouse);
        addMouseListener(mouse);
    }

    public void setData(List<Slice> slices, String centerCaption) {
        this.slices = slices == null ? new ArrayList<>() : new ArrayList<>(slices);
        this.centerCaption = centerCaption == null ? "Total" : centerCaption;
        this.hoveredIndex = -1;
        repaint();
    }

    public void setOnSliceClick(Consumer<String> onSliceClick) {
        this.onSliceClick = onSliceClick;
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int hit = hitTest(event.getPoint());
        if (hit < 0) {
            return null;
        }
        int total = totalValue();
        Slice s = slices.get(hit);
        int pct = total == 0 ? 0 : (int) Math.round(s.value * 100.0 / total);
        return s.label + ": " + s.value + " (" + pct + "%) - click to filter";
    }

    private int totalValue() {
        int sum = 0;
        for (Slice s : slices) {
            sum += Math.max(0, s.value);
        }
        return sum;
    }

    private int hitTest(Point p) {
        int total = totalValue();
        if (total == 0) {
            return -1;
        }
        int size = Math.min(getWidth() - 150, getHeight() - 20);
        size = Math.max(110, Math.min(size, 170));
        int cx = 16 + size / 2;
        int cy = getHeight() / 2;
        double dx = p.x - cx;
        double dy = p.y - cy;
        double dist = Math.hypot(dx, dy);
        double outerR = size / 2.0;
        double innerR = outerR - 26.0;
        if (dist < innerR || dist > outerR + 6) {
            return -1;
        }
        // Angle clockwise from 12 o'clock (90 degrees in Java2D)
        double deg = Math.toDegrees(Math.atan2(-dy, dx));
        double cwFromTop = (90.0 - deg + 360.0) % 360.0;
        double cursor = 0.0;
        for (int i = 0; i < slices.size(); i++) {
            if (slices.get(i).value <= 0) {
                continue;
            }
            double sweep = slices.get(i).value * 360.0 / total;
            if (cwFromTop >= cursor && cwFromTop <= cursor + sweep) {
                return i;
            }
            cursor += sweep;
        }
        return -1;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int total = totalValue();
            int size = Math.min(getWidth() - 150, getHeight() - 20);
            size = Math.max(110, Math.min(size, 170));
            int ringX = 16;
            int ringY = (getHeight() - size) / 2;
            int strokeW = 22;
            int arcSize = size - strokeW;
            int arcX = ringX + strokeW / 2;
            int arcY = ringY + strokeW / 2;

            g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g2.setColor(Theme.SURFACE_SUBTLE);
            g2.drawOval(arcX, arcY, arcSize, arcSize);

            if (total > 0) {
                double startAngle = 90.0;
                for (int i = 0; i < slices.size(); i++) {
                    Slice s = slices.get(i);
                    if (s.value <= 0) {
                        continue;
                    }
                    double sweep = -(s.value * 360.0 / total);
                    g2.setStroke(new BasicStroke(i == hoveredIndex ? strokeW + 4 : strokeW,
                            BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                    g2.setColor(s.color);
                    g2.draw(new Arc2D.Double(arcX, arcY, arcSize, arcSize, startAngle, sweep, Arc2D.OPEN));
                    startAngle += sweep;
                }
            }

            // Center total
            int cx = ringX + size / 2;
            int cy = ringY + size / 2;
            g2.setFont(Theme.h1());
            g2.setColor(Theme.TEXT);
            String numText = String.valueOf(total);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(numText, cx - fm.stringWidth(numText) / 2, cy + 4);

            g2.setFont(Theme.caption());
            g2.setColor(Theme.MUTED);
            FontMetrics cfm = g2.getFontMetrics();
            g2.drawString(centerCaption, cx - cfm.stringWidth(centerCaption) / 2, cy + 20);

            // Right legend
            int lx = ringX + size + 24;
            int ly = Math.max(24, (getHeight() - slices.size() * 28) / 2);
            for (int i = 0; i < slices.size(); i++) {
                Slice s = slices.get(i);
                int y = ly + i * 28;
                g2.setColor(s.color);
                g2.fillRoundRect(lx, y, 10, 10, 3, 3);
                g2.setFont(i == hoveredIndex ? Theme.bodyBold() : Theme.body());
                g2.setColor(Theme.TEXT);
                int pct = total == 0 ? 0 : (int) Math.round(s.value * 100.0 / total);
                g2.drawString(s.label + " (" + s.value + " · " + pct + "%)", lx + 18, y + 10);
            }
        } finally {
            g2.dispose();
        }
    }
}
